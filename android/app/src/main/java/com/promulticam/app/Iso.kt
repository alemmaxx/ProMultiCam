package com.promulticam.app

import android.content.Context
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import org.webrtc.EglBase
import org.webrtc.GlRectDrawer
import org.webrtc.VideoFrame
import org.webrtc.VideoFrameDrawer
import java.io.File

/* Full-quality recording on each phone: what this phone's camera sees is saved on the phone itself
   (full 1080p, never squeezed for Wi-Fi). After recording, the files go to the Director, which builds
   a sharper copy of the video in the Editor, cut exactly where the Director switched angles. */
object Iso {
    @Volatile var rec: IsoRec? = null
    fun onFrame(f: VideoFrame) { rec?.frame(f) }
    /* the mic sound WebRTC already records on this phone (a camera phone's own sound for the HD copy) */
    fun onPcm(s: org.webrtc.audio.JavaAudioDeviceModule.AudioSamples) { val r = rec ?: return; val p = r.pcm ?: return
        if (s.audioFormat != android.media.AudioFormat.ENCODING_PCM_16BIT) return
        p.sr = s.sampleRate; p.ch = s.channelCount; p.q.offer(s.data) }
    fun dir(c: Context) = File(c.filesDir, "iso").apply { mkdirs() }
    /* files older than a day that no unfinished edit uses */
    fun clean(c: Context) { try { val used = Drafts.used(c); dir(c).listFiles()?.forEach { f -> if (System.currentTimeMillis() - f.lastModified() > 86_400_000L && f.absolutePath !in used) f.delete() } } catch (e: Exception) {} }
}

class IsoRec(val file: File, withSound: Boolean = false) {
    val pcm: PcmQueue? = if (withSound) PcmQueue() else null
    private val th = HandlerThread("pmc-iso").apply { start() }; private val h = Handler(th.looper)
    private var egl: EglBase? = null; private var enc: Encoder? = null; private var pfd: ParcelFileDescriptor? = null
    private val fd = VideoFrameDrawer(); private val gl = GlRectDrawer()
    @Volatile private var busy = false; @Volatile private var stopped = false; @Volatile private var paused = false
    @Volatile var startWall = 0L; private set   // this phone's clock when the first picture was recorded
    private var w = 0; private var hh = 0
    fun frame(f: VideoFrame) {
        if (stopped || busy || paused) return
        busy = true; f.retain()
        h.post { try { draw(f) } catch (e: Throwable) {} finally { f.release(); busy = false } }
    }
    private fun draw(f: VideoFrame) {
        if (stopped) return
        if (enc == null) {
            w = f.rotatedWidth and 1.inv(); hh = f.rotatedHeight and 1.inv(); if (w < 16 || hh < 16) return
            val p = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_TRUNCATE); pfd = p
            val e = Encoder(w, hh, p.fileDescriptor, pcm != null, 2, pcm); e.start(); enc = e
            egl = EglBase.create(Rtc.egl.eglBaseContext, EglBase.CONFIG_RECORDABLE).also { it.createSurface(e.surface); it.makeCurrent() }
            startWall = System.currentTimeMillis()
        }
        val e = enc ?: return; val g = egl ?: return
        if (e.paused) return
        g.makeCurrent(); GLES20.glViewport(0, 0, w, hh)
        fd.drawFrame(f, gl, null, 0, 0, w, hh)
        g.swapBuffers(e.nowUs() * 1000)
    }
    fun pause() { paused = true; h.post { enc?.pause() } }
    fun resume() { h.post { enc?.resume(); paused = false } }
    fun stop(done: (Boolean) -> Unit) {
        stopped = true
        h.post {
            val e = enc
            if (e == null) { end(); done(false); return@post }
            if (e.paused) e.resume()
            e.stop { ok -> h.post { end(); done(ok && file.length() > 0) } }
        }
    }
    private fun end() {
        try { egl?.release() } catch (x: Exception) {}; egl = null
        try { fd.release() } catch (x: Exception) {}; try { gl.release() } catch (x: Exception) {}
        try { pfd?.close() } catch (x: Exception) {}; pfd = null
        h.postDelayed({ th.quitSafely() }, 200)
    }
}
