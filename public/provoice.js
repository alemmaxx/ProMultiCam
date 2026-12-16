/*!
 * ProVoiceClear.js — suara bersih gaya video pendek (web).
 * Sama dengan VoiceFx dalam ProScreenRecord:
 *   buang dengung → suara penuh & hangat → kurang tajam → penapis bising lembut
 *   → compressor → auto-level → penghad bunyi.
 * Proses berjalan di audio thread (AudioWorklet), tak ganggu 30fps video.
 *
 * Guna:
 *   const mic = await navigator.mediaDevices.getUserMedia({ audio: ProVoiceClear.micConstraints, video: false });
 *   const clean = await ProVoiceClear.create(mic);   // { stream, track, ctx, stop() }
 *   // gabung dengan video:
 *   const rec = new MediaStream([...videoStream.getVideoTracks(), clean.track]);
 *   const mr = new MediaRecorder(rec, { mimeType: 'video/webm' });
 */
(function (global) {
  'use strict';

  // ---------- DSP (dikongsi: AudioWorklet + ujian Node) ----------
  const DSP_SRC = `
  class ProVoiceDSP {
    constructor(rate) {
      this.rate = rate;
      const c = (ms) => Math.exp(-1 / (rate * ms / 1000));
      this.c = c;
      this.hp1 = this.hp(75, 0.707); this.hp2 = this.hp(75, 0.707);
      this.body = this.pk(110, 0.9, 2.0);
      this.warm = this.pk(220, 0.8, 4.0);
      this.pres = this.pk(3000, 1.0, 0.5);
      this.harsh = this.pk(6000, 1.0, -3.0);
      this.gEnv = 0; this.gGain = 0;
      this.gEA = c(1); this.gER = c(120); this.gO = c(3); this.gC = c(220);
      this.cEnv = 0; this.cA = c(6); this.cR = c(160);
      this.thr = -30; this.ratio = 4; this.makeup = 14;
      this.aEnv = 1e-4; this.aGain = 0; this.aAvg = c(300); this.aMove = c(1200); this.aTarget = -11;
      this.lim = 1; this.limR = c(80); this.ceil = 0.94;
    }
    bq(b0, b1, b2, a1, a2) { return { b0, b1, b2, a1, a2, x1: 0, x2: 0, y1: 0, y2: 0 }; }
    hp(f, q) {
      const w = 2 * Math.PI * f / this.rate, cs = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al;
      return this.bq((1 + cs) / 2 / a0, -(1 + cs) / a0, (1 + cs) / 2 / a0, -2 * cs / a0, (1 - al) / a0);
    }
    pk(f, q, db) {
      const A = Math.pow(10, db / 40), w = 2 * Math.PI * f / this.rate, cs = Math.cos(w), al = Math.sin(w) / (2 * q), a0 = 1 + al / A;
      return this.bq((1 + al * A) / a0, -2 * cs / a0, (1 - al * A) / a0, -2 * cs / a0, (1 - al / A) / a0);
    }
    run(f, x) {
      const y = f.b0 * x + f.b1 * f.x1 + f.b2 * f.x2 - f.a1 * f.y1 - f.a2 * f.y2;
      f.x2 = f.x1; f.x1 = x; f.y2 = f.y1; f.y1 = y; return y;
    }
    db(x) { return 20 * Math.log10(x + 1e-9); }
    // in: Float32Array mono (-1..1), diproses di tempat
    process(buf) {
      for (let i = 0; i < buf.length; i++) {
        let x = buf[i];
        x = this.run(this.hp2, this.run(this.hp1, x));
        x = this.run(this.harsh, this.run(this.pres, this.run(this.warm, this.run(this.body, x))));
        // penapis bising lembut
        const ax = Math.abs(x);
        this.gEnv = ax > this.gEnv ? this.gEA * this.gEnv + (1 - this.gEA) * ax : this.gER * this.gEnv + (1 - this.gER) * ax;
        const e = this.db(this.gEnv);
        const t = e < -58 ? 0.3 : e < -46 ? 0.3 + (e + 58) / 12 * 0.7 : 1;
        this.gGain = t > this.gGain ? this.gO * this.gGain + (1 - this.gO) * t : this.gC * this.gGain + (1 - this.gC) * t;
        x *= this.gGain;
        // compressor
        const cx = Math.abs(x);
        this.cEnv = cx > this.cEnv ? this.cA * this.cEnv + (1 - this.cA) * cx : this.cR * this.cEnv + (1 - this.cR) * cx;
        const over = this.db(this.cEnv) - this.thr;
        x *= Math.pow(10, ((over > 0 ? -over * (1 - 1 / this.ratio) : 0) + this.makeup) / 20);
        // auto-level semasa bercakap
        this.aEnv = this.aAvg * this.aEnv + (1 - this.aAvg) * x * x;
        if (this.gGain > 0.6) {
          const lvl = 10 * Math.log10(this.aEnv + 1e-12);
          const want = Math.min(14, Math.max(-8, this.aTarget - lvl));
          this.aGain = this.aMove * this.aGain + (1 - this.aMove) * want;
        }
        x *= Math.pow(10, this.aGain / 20);
        // penghad bunyi
        const a2 = Math.abs(x), need = a2 > this.ceil ? this.ceil / a2 : 1;
        this.lim = need < this.lim ? need : this.limR * this.lim + (1 - this.limR) * Math.min(1, need);
        buf[i] = x * this.lim;
      }
    }
  }`;

  const WORKLET_SRC = DSP_SRC + `
  class ProVoiceProcessor extends AudioWorkletProcessor {
    constructor() { super(); this.dsp = new ProVoiceDSP(sampleRate); }
    process(inputs, outputs) {
      const inp = inputs[0], out = outputs[0];
      if (!inp || inp.length === 0) { return true; }
      const n = inp[0].length, m = out[0];
      // jadikan mono (suara), proses, salin ke semua saluran keluar
      if (inp.length > 1) { for (let i = 0; i < n; i++) m[i] = (inp[0][i] + inp[1][i]) * 0.5; }
      else m.set(inp[0]);
      this.dsp.process(m);
      for (let ch = 1; ch < out.length; ch++) out[ch].set(m);
      return true;
    }
  }
  registerProcessor('provoice-clear', ProVoiceProcessor);`;

  const ProVoiceClear = {
    /** Tetapan mic: penapis bising & gema pelayar HIDUP, auto-gain pelayar MATI (kita buat sendiri). */
    micConstraints: {
      echoCancellation: true,
      noiseSuppression: true,
      autoGainControl: false,
      channelCount: 1,
      sampleRate: 48000
    },

    /**
     * @param {MediaStream} micStream  stream yang ada track audio mic
     * @returns {Promise<{stream:MediaStream, track:MediaStreamTrack, ctx:AudioContext, stop:Function}>}
     */
    async create(micStream) {
      const Ctx = global.AudioContext || global.webkitAudioContext;
      const ctx = new Ctx({ latencyHint: 'interactive' });
      if (ctx.state === 'suspended') { try { await ctx.resume(); } catch (e) {} }
      const src = ctx.createMediaStreamSource(micStream);
      const dest = ctx.createMediaStreamDestination();
      let node;
      if (ctx.audioWorklet) {
        const url = URL.createObjectURL(new Blob([WORKLET_SRC], { type: 'application/javascript' }));
        await ctx.audioWorklet.addModule(url);
        URL.revokeObjectURL(url);
        node = new AudioWorkletNode(ctx, 'provoice-clear', { outputChannelCount: [2] });
        src.connect(node).connect(dest);
      } else {
        // sandaran pelayar lama: EQ + compressor terbina
        const hp = ctx.createBiquadFilter(); hp.type = 'highpass'; hp.frequency.value = 75;
        const warm = ctx.createBiquadFilter(); warm.type = 'peaking'; warm.frequency.value = 220; warm.Q.value = 0.8; warm.gain.value = 4;
        const harsh = ctx.createBiquadFilter(); harsh.type = 'peaking'; harsh.frequency.value = 6000; harsh.gain.value = -3;
        const comp = ctx.createDynamicsCompressor();
        comp.threshold.value = -30; comp.ratio.value = 4; comp.attack.value = 0.006; comp.release.value = 0.16;
        const gain = ctx.createGain(); gain.gain.value = 3.5;
        src.connect(hp).connect(warm).connect(harsh).connect(comp).connect(gain).connect(dest);
        node = gain;
      }
      const track = dest.stream.getAudioTracks()[0];
      return {
        stream: dest.stream,
        track,
        ctx,
        stop() {
          try { src.disconnect(); node.disconnect(); } catch (e) {}
          try { track.stop(); } catch (e) {}
          try { ctx.close(); } catch (e) {}
        }
      };
    },

    /**
     * Untuk app yang dah ada AudioContext sendiri:
     *   const n = await ProVoiceClear.node(ctx);  sumber.connect(n); n.connect(seterusnya);
     */
    async node(ctx) {
      if (!ctx.audioWorklet) throw new Error('no AudioWorklet');
      if (!ctx._pvcLoaded) {
        const url = URL.createObjectURL(new Blob([WORKLET_SRC], { type: 'application/javascript' }));
        try { await ctx.audioWorklet.addModule(url); } finally { URL.revokeObjectURL(url); }
        ctx._pvcLoaded = true;
      }
      return new AudioWorkletNode(ctx, 'provoice-clear', { outputChannelCount: [2] });
    },

    _DSP_SRC: DSP_SRC
  };

  if (typeof module !== 'undefined' && module.exports) module.exports = ProVoiceClear;
  else global.ProVoiceClear = ProVoiceClear;
})(typeof window !== 'undefined' ? window : globalThis);
