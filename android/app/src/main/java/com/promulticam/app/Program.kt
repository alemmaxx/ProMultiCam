package com.promulticam.app

import android.graphics.Bitmap
import android.graphics.Matrix
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Surface
import org.webrtc.EglBase
import org.webrtc.GlRectDrawer
import org.webrtc.VideoFrame
import org.webrtc.VideoFrameDrawer
import org.webrtc.VideoSink
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/* The program picture, made on the GPU: chosen angle(s) + colour style + switch effect + brand.
   The same picture goes to the screen and (while recording) to the hardware encoder. */
class Program(@Volatile var W: Int, @Volatile var H: Int) {
    private val th = HandlerThread("pmc-program").apply { start() }
    private val h = Handler(th.looper)
    private var egl0: EglBase? = null
    private var pv: EglBase? = null; private var pvW = 0; private var pvH = 0; @Volatile private var pvSurf: Surface? = null
    private var encEgl: EglBase? = null; private var enc: Encoder? = null
    private val look = LookDrawer()
    private val fade = LookDrawer()
    private val plain = GlRectDrawer()
    /* zebra: moving stripes over parts that are too bright (white, no detail) — on the screen only, never in the recording */
    /* colour match: gains for the main and the second camera (set by the Director) */
    /* auto framing: the main picture zooms in a little and slowly follows where things move (x, y: -0.5..0.5 from the middle) */
    @Volatile var afZoom = 1f; @Volatile var panX = 0f; @Volatile var panY = 0f
    @Volatile var cgMain = floatArrayOf(1f, 1f, 1f); @Volatile var cgSec = floatArrayOf(1f, 1f, 1f)
    @Volatile var zebra = false; private val zeb = Zebra()
    /* focus peaking: sharp edges turn red on the screen (where the picture is in focus) — screen only */
    @Volatile var peak = false; private val pk = Zebra(true)
    private val fd1 = VideoFrameDrawer(); private val fd2 = VideoFrameDrawer()
    private val mat = Matrix()
    private val fbo = IntArray(2); private val tex = IntArray(2); private var cur = 0; private var fbW = 0; private var fbH = 0
    private var hasFrozen = false
    private var ovTex = 0
    @Volatile private var ovPending: Bitmap? = null
    @Volatile var layout = "full"
    @Volatile var trans = "fade"          // same list as the editor (Fx.TRANS); "none"/"cut" = straight cut
    @Volatile var vRect: FloatArray? = null     // polaroid / panel: the video uses only part of the picture (x, y, w, h from the top, kind)
    @Volatile var zoomMain = 1f; @Volatile var zoomSec = 1f   // digital zoom per view (works for any camera)
    private var transAt = 0L; private var transLen = 450f
    private var second: VideoFrame? = null
    private var lastTs = -1L; private var outNs = 0L
    private val inFlight = AtomicInteger(0)
    @Volatile var fps = 0; private var fpsN = 0; private var fpsT = 0L

    val mainSink = VideoSink { f -> onMain(f) }
    val secSink = VideoSink { f -> f.retain(); h.post { second?.release(); second = f } }
    /* up to 4 more cameras for the 3-, 4- and 6-camera layouts */
    private val xf = arrayOfNulls<VideoFrame>(4); private val fdx = Array(4) { VideoFrameDrawer() }
    val xSinks = Array(4) { k -> VideoSink { f -> f.retain(); h.post { xf[k]?.release(); xf[k] = f } } }
    @Volatile var cgX = Array(4) { floatArrayOf(1f, 1f, 1f) }
    fun clearExtra(k: Int) { h.post { xf[k]?.release(); xf[k] = null } }
    /* cells (x, y from the top, w, h) of the many-camera layouts; null = not one of them */
    fun cells(l: String): List<IntArray>? { val land = W > H
        fun grid(cols: Int, rows: Int) = List(cols * rows) { i -> val c = i % cols; val r = i / cols; intArrayOf(W * c / cols, H * r / rows, W * (c + 1) / cols - W * c / cols, H * (r + 1) / rows - H * r / rows) }
        return when (l) {
            "g3" -> if (land) grid(3, 1) else grid(1, 3)
            "g4" -> grid(2, 2)
            "g6" -> if (land) grid(3, 2) else grid(2, 3)
            "b13" -> if (land) { val bw = W * 2 / 3; listOf(intArrayOf(0, 0, bw, H)) + List(3) { r -> intArrayOf(bw, H * r / 3, W - bw, H * (r + 1) / 3 - H * r / 3) } }
                else { val bh = H * 2 / 3; listOf(intArrayOf(0, 0, W, bh)) + List(3) { c -> intArrayOf(W * c / 3, bh, W * (c + 1) / 3 - W * c / 3, H - bh) } }
            else -> null } }

    init {
        h.post {
            egl0 = EglBase.create(Rtc.egl.eglBaseContext, EglBase.CONFIG_PIXEL_BUFFER).also { it.createDummyPbufferSurface(); it.makeCurrent() }
            makeFbos()
        }
    }

    /* backlight fix: lifts dark parts and keeps bright parts soft; changes slowly (about 1 s) */
    @Volatile private var blTo = 0f
    fun setBacklight(on: Boolean) { blTo = if (on) 1f else 0f }
    fun setLook(f: String) { h.post { lookTo = null; lookF = f; look.setLook(f) } }
    /* change the style slowly (about 1.5 s) instead of in one jump */
    fun setLookSmooth(f: String) { h.post { if (f == lookF) return@post; lookFrom = lookF; lookTo = f; lookAt = SystemClock.uptimeMillis() } }
    private var lookF = ""; private var lookFrom = ""; private var lookTo: String? = null; private var lookAt = 0L
    /* a tiny copy of the camera picture (before any style) for Auto to judge the scene */
    @Volatile private var statCb: ((ByteArray) -> Unit)? = null
    fun sample(cb: (ByteArray) -> Unit) { statCb = cb }
    private var stFbo = 0; private var stTex = 0
    private fun stat(f: VideoFrame) {
        val cb = statCb ?: return; statCb = null
        if (stFbo == 0) { val a = IntArray(1); GLES20.glGenTextures(1, a, 0); stTex = a[0]; GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, stTex)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 32, 32, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glGenFramebuffers(1, a, 0); stFbo = a[0]; GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, stFbo)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, stTex, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0) }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, stFbo)
        try { fd2Stat.drawFrame(f, plain, null, 0, 0, 32, 32) } catch (e: Exception) {}
        val bb = java.nio.ByteBuffer.allocateDirect(32 * 32 * 4).order(java.nio.ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, 32, 32, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bb)
        val out = ByteArray(32 * 32 * 4); bb.rewind(); bb.get(out); Thread { cb(out) }.start()
    }
    private val fd2Stat = VideoFrameDrawer()
    fun setOverlay(b: Bitmap?) { ovShown = b; ovPending = b ?: Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888) }
    @Volatile var ovShown: Bitmap? = null
    /* the next finished picture (look applied, no brand) as a bitmap, upright */
    @Volatile private var snapCb: ((Bitmap?) -> Unit)? = null
    fun snap(cb: (Bitmap?) -> Unit) { snapCb = cb }
    /* the main camera's own picture at its full size (sharper than the screen), with the look: an instant photo */
    @Volatile private var rawCb: ((Bitmap?) -> Unit)? = null
    fun snapRaw(cb: (Bitmap?) -> Unit) { rawCb = cb }
    private fun rawShot(f: VideoFrame, cb: (Bitmap?) -> Unit) {
        val rw = f.rotatedWidth; val rh = f.rotatedHeight
        if (rw <= 0 || rh <= 0) { cb(null); return }
        val t = IntArray(1); val fb = IntArray(1)
        GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0])
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, rw, rh, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glGenFramebuffers(1, fb, 0); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, t[0], 0)
        GLES20.glViewport(0, 0, rw, rh); GLES20.glClearColor(0f, 0f, 0f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        mat.reset(); look.cg = cgMain; look.alpha = 1f
        try { fd1.drawFrame(f, look, mat, 0, 0, rw, rh) } catch (e: Exception) {}
        look.cg = ONE
        val bb = java.nio.ByteBuffer.allocateDirect(rw * rh * 4).order(java.nio.ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, rw, rh, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bb)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0); GLES20.glDeleteFramebuffers(1, fb, 0); GLES20.glDeleteTextures(1, t, 0)
        Thread { cb(try { Photo.fromGl(bb, rw, rh) } catch (e: Throwable) { null }) }.start()
    }
    fun clearSecond() { h.post { second?.release(); second = null } }
    fun resize(w: Int, h0: Int) { W = w; H = h0; h.post { makeFbos() } }

    /* a switch happened: keep the last picture to fade from */
    /* the effect for this switch: "auto" picks a different one each time */
    private var eff = "fade"; private val AUTO = listOf("fade", "black", "white", "flash", "slide", "slideup", "zoom", "whip", "wipe", "circle", "doors", "leak", "bands", "reveal", "tilt")
    private fun pickEff() { val l = when (trans) { "auto" -> JoinFx.STD; "autos" -> JoinFx.STY; "custom" -> AUTO; else -> null }; eff = l?.filter { it != eff }?.random() ?: trans }
    fun switched() { h.post { if (fbW > 0) { cur = 1 - cur; hasFrozen = true; oldCol = 0; transLen = 450f; transAt = SystemClock.uptimeMillis(); pickEff(); if (JoinFx.has(eff)) transLen = JoinFx.ms(eff) } } }

    /* continue / resume: keep the last recorded picture, then play the switch effect from it into the new part */
    fun holdLast() { h.post { if (fbW > 0) { cur = 1 - cur; hasFrozen = false } } }
    /* continuing a video: hold the last picture of the earlier part a moment (so the recording catches it), then play the switch effect */
    private var joinHold = -1L
    /* the earlier part ended faded to black: the effect starts from black (no still picture in between) */
    private var oldCol = 0   // 0 the earlier picture, 1 black, 2 white
    /* fx: this effect (Custom list); white: the earlier part ended faded to white */
    fun fadeIn(holdMs: Long = 0, len: Float = 450f, soft: Boolean = false, wait: Boolean = soft, black: Boolean = false, fx: String? = null, white: Boolean = false) { h.post { if (fbW > 0) { hasFrozen = true; oldCol = if (white) 2 else if (black) 1 else 0; transLen = len; if (fx != null) eff = fx else if (soft) eff = "fade" else pickEff(); if (JoinFx.has(eff)) transLen = maxOf(len, JoinFx.ms(eff))
        // a joined part: keep the earlier picture until the file really receives pictures, then play the effect (else it is lost)
        if (wait) { joinHold = holdMs; transAt = SystemClock.uptimeMillis() + 3_600_000L } else transAt = SystemClock.uptimeMillis() + holdMs } } }
    fun fromStill(b: Bitmap) {
        h.post {
            val e = egl0 ?: return@post; e.makeCurrent(); if (fbW != W || fbH != H) makeFbos()
            val a = IntArray(1); GLES20.glGenTextures(1, a, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, a[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            cur = 1 - cur
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[1 - cur]); GLES20.glViewport(0, 0, W, H)
            plain.drawRgb(a[0], FLIP, W, H, 0, 0, W, H)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0); GLES20.glDeleteTextures(1, a, 0)
            hasFrozen = false
        }
    }

    fun setPreview(s: Surface?, w: Int, hh: Int) {
        // same screen surface, only a new size (e.g. the phone turned): keep it, no pause in the recording
        if (s != null && s === pvSurf && pv != null) { h.post { pvW = w; pvH = hh }; return }
        pvSurf = s
        val l = CountDownLatch(1)
        h.post {
            pv?.release(); pv = null
            if (s != null) try { pv = EglBase.create(egl0!!.eglBaseContext, EglBase.CONFIG_PLAIN).also { it.createSurface(s)
                // do not wait for the screen refresh when showing the picture: the recording must never wait for the screen
                try { it.makeCurrent(); android.opengl.EGL14.eglSwapInterval(android.opengl.EGL14.eglGetCurrentDisplay(), 0); egl0?.makeCurrent() } catch (e: Exception) {} }; pvW = w; pvH = hh } catch (e: Exception) { pv = null }
            l.countDown()
        }
        l.await(1500, TimeUnit.MILLISECONDS)
    }

    @Volatile var lapseMs = 0L; private var lapseAt = 0L; private var lapseN = 0L
    fun lapseReset() { h.post { lapseAt = 0L; lapseN = 0L } }
    fun attachEncoder(e: Encoder) { h.post { lastTs = -1; outNs = 0; try { encEgl = EglBase.create(egl0!!.eglBaseContext, EglBase.CONFIG_RECORDABLE).also { it.createSurface(e.surface) }; enc = e } catch (x: Exception) { enc = null } } }
    fun detachEncoder(done: () -> Unit) { h.post { encEgl?.release(); encEgl = null; enc = null; done() } }

    fun release() {
        h.post {
            second?.release(); second = null
            pv?.release(); encEgl?.release()
            egl0?.makeCurrent()
            look.release(); fade.release(); plain.release(); fd1.release(); fd2.release()
            GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, tex, 0)
            if (ovTex != 0) GLES20.glDeleteTextures(1, intArrayOf(ovTex), 0)
            egl0?.release(); egl0 = null
            th.quitSafely()
        }
    }

    private fun onMain(f: VideoFrame) {
        if (inFlight.get() > 1) return          // GPU busy: skip this picture rather than fall behind
        f.retain(); inFlight.incrementAndGet()
        h.post { try { render(f) } catch (e: Exception) {}; f.release(); inFlight.decrementAndGet() }
    }

    private fun makeFbos() {
        val e = egl0 ?: return; e.makeCurrent()
        if (fbW > 0) { GLES20.glDeleteFramebuffers(2, fbo, 0); GLES20.glDeleteTextures(2, tex, 0) }
        GLES20.glGenTextures(2, tex, 0); GLES20.glGenFramebuffers(2, fbo, 0)
        for (i in 0..1) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[i])
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, W, H, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            for (p in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, p, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[i])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[i], 0)
            GLES20.glClearColor(0f, 0f, 0f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        fbW = W; fbH = H; hasFrozen = false
    }

    /* draw a camera picture filling (and cropping to) a box */
    private val ONE = floatArrayOf(1f, 1f, 1f)
    private fun fill(fd: VideoFrameDrawer, f: VideoFrame, x: Int, y: Int, w: Int, hh: Int, z: Float = 1f) {
        val fa = f.rotatedWidth.toFloat() / f.rotatedHeight; val oa = w.toFloat() / hh
        val zz = if (fd === fd1) z * afZoom else z
        mat.reset(); mat.preTranslate(0.5f, 0.5f)
        if (fd === fd1 && zz > 1.001f) { val lim = 0.5f - 0.5f / zz; mat.preTranslate(panX.coerceIn(-lim, lim), -panY.coerceIn(-lim, lim)) }
        if (zz > 1.001f) mat.preScale(1f / zz, 1f / zz)
        if (fa > oa) mat.preScale(oa / fa, 1f) else mat.preScale(1f, fa / oa)
        mat.preTranslate(-0.5f, -0.5f)
        look.cg = if (fd === fd2) cgSec else fdx.indexOf(fd).let { i -> if (i >= 0) cgX[i] else cgMain }
        fd.drawFrame(f, look, mat, x, y, w, hh)
        look.cg = ONE
    }
    private fun box(x: Int, y: Int, w: Int, hh: Int, r: Float, g: Float, b: Float) {
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST); GLES20.glScissor(x, y, w, hh)
        GLES20.glClearColor(r, g, b, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
    }

    private fun render(f: VideoFrame) {
        val e = egl0 ?: return
        e.makeCurrent()
        if (fbW != W || fbH != H) makeFbos()
        ovPending?.let { b -> uploadOverlay(b); ovPending = null }
        if (statCb != null) stat(f)
        rawCb?.let { cb -> rawCb = null; rawShot(f, cb) }
        lookTo?.let { to -> val p = ((SystemClock.uptimeMillis() - lookAt) / 1500f).coerceIn(0f, 1f); look.blend(lookFrom, to, p * p * (3 - 2 * p)); if (p >= 1f) { lookF = to; lookTo = null } }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[cur])
        GLES20.glViewport(0, 0, W, H); GLES20.glClearColor(0f, 0f, 0f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        look.bl += (blTo - look.bl) * 0.06f; if (kotlin.math.abs(blTo - look.bl) < 0.01f) look.bl = blTo
        look.alpha = 1f
        val s = second
        val G = floatArrayOf(0.784f, 0.643f, 0.361f)
        val cl = cells(layout)
        when {
            cl != null -> {   // 3 to 6 cameras at once: main, second, then the others; thin gold lines between
                val frames = listOf<VideoFrame?>(f, s) + xf.toList()
                cl.forEachIndexed { k, c -> val fr = frames.getOrNull(k); val gy = H - c[1] - c[3]
                    if (fr == null) box(c[0], gy, c[2], c[3], 0.07f, 0.07f, 0.07f)
                    else when (k) { 0 -> fill(fd1, fr, c[0], gy, c[2], c[3], zoomMain); 1 -> fill(fd2, fr, c[0], gy, c[2], c[3], zoomSec); else -> fill(fdx[k - 2], fr, c[0], gy, c[2], c[3]) } }
                cl.forEach { c -> val gy = H - c[1] - c[3]; if (c[0] > 0) box(c[0] - 2, gy, 4, c[3], G[0], G[1], G[2]); if (c[1] > 0) box(c[0], H - c[1] - 2, c[2], 4, G[0], G[1], G[2]) }
            }
            layout == "split" && s != null -> {
                fill(fd1, f, 0, H / 2, W, H - H / 2, zoomMain); fill(fd2, s, 0, 0, W, H / 2, zoomSec)
                box(0, H / 2 - 2, W, 4, G[0], G[1], G[2])
            }
            layout == "side" && s != null -> {   // left & right
                fill(fd1, f, 0, 0, W / 2, H, zoomMain); fill(fd2, s, W / 2, 0, W - W / 2, H, zoomSec); box(W / 2 - 2, 0, 4, H, G[0], G[1], G[2])
            }
            layout == "big" && s != null -> {    // main 2/3 on top, second 1/3 below
                val b3 = H / 3; fill(fd1, f, 0, b3, W, H - b3, zoomMain); fill(fd2, s, 0, 0, W, b3, zoomSec); box(0, b3 - 2, W, 4, G[0], G[1], G[2])
            }
            (layout == "corner" || layout == "react") && s != null -> {   // big box bottom-right, or small box top-left
                fill(fd1, f, 0, 0, W, H, zoomMain)
                val c = layout == "corner"; val pw = (minOf(W, H) * (if (c) 0.42f else 0.34f)).toInt(); val ph = (pw * (if (c) 1.33f else 1.15f)).toInt()
                val px = if (c) W - pw - (W * 0.04f).toInt() else (W * 0.04f).toInt(); val py = if (c) (H * 0.1f).toInt() else H - ph - (H * 0.12f).toInt()
                box(px - 4, py - 4, pw + 8, ph + 8, G[0], G[1], G[2]); fill(fd2, s, px, py, pw, ph, zoomSec)
            }
            layout == "pip" && s != null -> {
                fill(fd1, f, 0, 0, W, H, zoomMain)
                val pw = (minOf(W, H) * 0.36f).toInt(); val ph = pw * 4 / 3; val px = W - pw - (W * 0.04f).toInt(); val py = (H * 0.12f).toInt()
                box(px - 4, py - 4, pw + 8, ph + 8, G[0], G[1], G[2]); fill(fd2, s, px, py, pw, ph, zoomSec)
            }
            else -> { val r = vRect
                if (r == null) fill(fd1, f, 0, 0, W, H, zoomMain)
                else { val bg = Overlay.bgColor(r[4]); box(0, 0, W, H, android.graphics.Color.red(bg) / 255f, android.graphics.Color.green(bg) / 255f, android.graphics.Color.blue(bg) / 255f)
                    fill(fd1, f, r[0].toInt(), (H - r[1] - r[3]).toInt(), r[2].toInt(), r[3].toInt(), zoomMain) } }
        }
        // switch effect: fade (or dip to black) from the last picture of the previous angle
        if (joinHold >= 0) { val e0 = enc; if (e0 == null || e0.written) { transAt = SystemClock.uptimeMillis() + joinHold; joinHold = -1 } }
        val p = (SystemClock.uptimeMillis() - transAt) / transLen
        if (hasFrozen && p < 1f && trans != "cut" && trans != "none") {
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            transDraw(p.coerceAtLeast(0f))
            GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glViewport(0, 0, W, H)
        } else if (p >= 1f) { hasFrozen = false; oldCol = 0 }
        snapCb?.let { cb -> snapCb = null
            val bb = java.nio.ByteBuffer.allocateDirect(W * H * 4).order(java.nio.ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, W, H, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bb)
            val w = W; val hh = H; Thread { cb(try { Photo.fromGl(bb, w, hh) } catch (e: Throwable) { null }) }.start() }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glFlush()

        pv?.let { v ->
            try {
                v.makeCurrent()
                val r = pvRot; val turned = r == 90 || r == 270; val aw = if (turned) H else W; val ah = if (turned) W else H
                var w = pvW; var hh = w * ah / aw; if (hh > pvH) { hh = pvH; w = hh * aw / ah }
                GLES20.glViewport(0, 0, pvW, pvH); GLES20.glClearColor(0f, 0f, 0f, 1f); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                if (r != 0) { show((pvW - w) / 2, (pvH - hh) / 2, w, hh, rotM(r)); v.swapBuffers(); return@let }
                show((pvW - w) / 2, (pvH - hh) / 2, w, hh)
                if (peak) pk.draw(tex[cur], (pvW - w) / 2, (pvH - hh) / 2, w, hh, 0L, 1f / W, 1f / H)
                if (zebra) zeb.draw(tex[cur], (pvW - w) / 2, (pvH - hh) / 2, w, hh, SystemClock.uptimeMillis())
                v.swapBuffers()
            } catch (x: Exception) {}
        }
        val en = enc; val ee = encEgl
        if (en != null && ee != null && !en.paused && lapseMs > 0) {
            // ⏱ timelapse: one picture every lapseMs, played back at 30 per second
            val nw = SystemClock.uptimeMillis(); if (lapseAt == 0L || nw - lapseAt >= lapseMs) { lapseAt = nw
                try { ee.makeCurrent(); GLES20.glViewport(0, 0, W, H); show(0, 0, W, H); ee.swapBuffers(lapseN * 33_333_333L); lapseN++ } catch (x: Exception) {} }
        } else if (en != null && ee != null && !en.paused) {
            // timing from the camera's own clock (steady), kept in line with the sound clock
            val target = en.nowUs() * 1000; val ts = f.timestampNs; val d = ts - lastTs
            outNs = if (lastTs < 0 || d < 5_000_000 || d > 250_000_000) target else outNs + d
            if (Math.abs(outNs - target) > 120_000_000) outNs = target
            lastTs = ts
            try { ee.makeCurrent(); GLES20.glViewport(0, 0, W, H); show(0, 0, W, H); ee.swapBuffers(outNs) } catch (x: Exception) {}
        } else lastTs = -1
        fpsN++; val now = SystemClock.uptimeMillis(); if (now - fpsT >= 1000) { fps = fpsN; fpsN = 0; fpsT = now }
    }

    /* the same switch effects as the editor, drawn from the last picture of the previous angle (old) over the new one */
    private fun old(x: Int, y: Int, w: Int, hh: Int, a: Float = 1f) {
        if (oldCol > 0) { val wv = if (oldCol == 2) 1f else 0f; fade.cm = ZERO; fade.co = floatArrayOf(wv, wv, wv, 0f); fade.alpha = a; fade.drawRgb(tex[cur], LookDrawer.ID, W, H, x, y, w, hh); fade.cm = LookDrawer.ID.copyOf(); fade.co = floatArrayOf(0f, 0f, 0f, 0f); return }
        fade.alpha = a; fade.drawRgb(tex[1 - cur], LookDrawer.ID, W, H, x, y, w, hh) }
    private fun solid(white: Boolean, a: Float) { if (a <= 0.003f) return; fade.cm = ZERO; fade.co = if (white) floatArrayOf(1f, 1f, 1f, 0f) else floatArrayOf(0f, 0f, 0f, 0f)
        fade.alpha = a.coerceAtMost(1f); fade.drawRgb(tex[cur], LookDrawer.ID, W, H, 0, 0, W, H); fade.cm = LookDrawer.ID.copyOf(); fade.co = floatArrayOf(0f, 0f, 0f, 0f) }
    private fun tint(r: Float, g: Float, b: Float, a: Float) { if (a <= 0.003f) return; GLES20.glDisable(GLES20.GL_SCISSOR_TEST); fade.cm = ZERO; fade.co = floatArrayOf(r, g, b, 0f)
        fade.alpha = a.coerceAtMost(1f); fade.drawRgb(tex[cur], LookDrawer.ID, W, H, 0, 0, W, H); fade.cm = LookDrawer.ID.copyOf(); fade.co = floatArrayOf(0f, 0f, 0f, 0f) }
    private fun clip(x: Int, y: Int, w: Int, hh: Int) { GLES20.glEnable(GLES20.GL_SCISSOR_TEST); GLES20.glScissor(x, y, maxOf(0, w), maxOf(0, hh)) }
    private val GRAY = floatArrayOf(0.3f, 0.3f, 0.3f, 0f, 0.59f, 0.59f, 0.59f, 0f, 0.11f, 0.11f, 0.11f, 0f, 0f, 0f, 0f, 1f)
    /* the extra effects (JoinFx) drawn with the same old picture over the new one, top-left coordinates */
    private val jg = object : JoinFx.G {
        override val W: Float get() = this@Program.W.toFloat()
        override val H: Float get() = this@Program.H.toFloat()
        override fun old(x: Float, y: Float, w: Float, h: Float, a: Float, gray: Boolean) {
            if (a <= 0.003f || w < 1f || h < 1f) return
            // frame effects show the real last picture even when the part ended faded (the fade is only on the output, not in this picture)
            val oc = oldCol; if (eff in JoinFx.STY) oldCol = 0
            if (gray && oldCol == 0) fade.cm = GRAY
            this@Program.old(x.toInt(), (this@Program.H - y - h).toInt(), w.toInt(), h.toInt(), a)
            fade.cm = LookDrawer.ID.copyOf(); oldCol = oc }
        override fun clip(x: Float, y: Float, w: Float, h: Float) { val x0 = maxOf(0, x.toInt()); val y0 = maxOf(0, (this@Program.H - y - h).toInt())
            this@Program.clip(x0, y0, maxOf(0, kotlin.math.ceil(x + w).toInt() - x0), maxOf(0, kotlin.math.ceil(this@Program.H - y).toInt() - y0)) }
        override fun unclip() { GLES20.glDisable(GLES20.GL_SCISSOR_TEST) }
        override fun box(color: Int, a: Float, x: Float, y: Float, w: Float, h: Float) {
            if (a <= 0.003f || w < 1f || h < 1f) return
            fade.cm = ZERO; fade.co = floatArrayOf(android.graphics.Color.red(color) / 255f, android.graphics.Color.green(color) / 255f, android.graphics.Color.blue(color) / 255f, 0f)
            fade.alpha = a.coerceAtMost(1f); fade.drawRgb(tex[1 - cur], LookDrawer.ID, this@Program.W, this@Program.H, x.toInt(), (this@Program.H - y - h).toInt(), w.toInt(), h.toInt())
            fade.cm = LookDrawer.ID.copyOf(); fade.co = floatArrayOf(0f, 0f, 0f, 0f) }
    }
    private fun transDraw(p: Float) {
        if (JoinFx.draw(eff, p, jg)) return
        val e = p * p * (3 - 2 * p)   // smooth start and end
        when (eff) {
            "black", "white" -> { if (p < 0.5f) old(0, 0, W, H); solid(eff == "white", if (p < 0.5f) p * 2 else (1 - p) * 2) }
            "flash" -> { if (p < 0.15f) old(0, 0, W, H); solid(true, if (p < 0.15f) p / 0.15f else (1 - p) / 0.85f) }
            "slide" -> old((-e * W).toInt(), 0, W, H)
            "slideup" -> old(0, (e * H).toInt(), W, H)
            "zoom" -> { val s = 1f + e * 0.6f; val w = (W * s).toInt(); val hh = (H * s).toInt(); old((W - w) / 2, (H - hh) / 2, w, hh, 1f - e) }
            "whip" -> { val q = e * e; old((-q * W * 1.2f).toInt(), 0, W, H, 1f - q * 0.5f) }
            "wipe" -> { clip((e * W).toInt(), 0, W, H); old(0, 0, W, H) }
            "circle" -> {   // the new angle opens from the middle
                val rw = (e * W).toInt(); val rh = (e * H).toInt(); val x0 = (W - rw) / 2; val y0 = (H - rh) / 2
                clip(0, 0, x0, H); old(0, 0, W, H); clip(x0 + rw, 0, W - x0 - rw, H); old(0, 0, W, H)
                clip(x0, 0, rw, y0); old(0, 0, W, H); clip(x0, y0 + rh, rw, H - y0 - rh); old(0, 0, W, H)
            }
            "doors" -> { val d = (e * W / 2).toInt()
                clip(0, 0, W / 2 - d, H); old(-d, 0, W, H); clip(W / 2 + d, 0, W - W / 2 - d, H); old(d, 0, W, H) }
            "leak" -> { old(0, 0, W, H, 1f - e); tint(1f, 0.62f, 0.25f, (1f - kotlin.math.abs(2f * p - 1f)) * 0.75f) }   // warm light washes over
            "bands" -> { val bh = H / 3; for (i in 0..2) { val q = ((e * 1.6f) - i * 0.3f).coerceIn(0f, 1f); val y = H - (i + 1) * bh
                val off = ((if (i % 2 == 0) -1 else 1) * q * W).toInt(); clip(0, y, W, bh); old(off, 0, W, H) } }
            "reveal" -> { val hh = ((1f - e) * H / 2).toInt(); clip(0, H - hh, W, hh); old(0, 0, W, H); clip(0, 0, W, hh); old(0, 0, W, H) }
            "tilt" -> { val s = 1f + e * 0.35f; val w = (W * s).toInt(); val hh = (H * s).toInt(); old((W - w) / 2 - (e * W * 0.25f).toInt(), (H - hh) / 2 + (e * H * 0.12f).toInt(), w, hh, 1f - e) }
            else -> old(0, 0, W, H, 1f - e)   // fade (smooth start and end)
        }
    }
    /* the screen picture turned (phone held sideways while the screen stays upright), so it looks upright to the person */
    @Volatile var pvRot = 0
    private fun rotM(deg: Int): FloatArray { val m = FloatArray(16); android.opengl.Matrix.setIdentityM(m, 0)
        android.opengl.Matrix.translateM(m, 0, 0.5f, 0.5f, 0f); android.opengl.Matrix.rotateM(m, 0, deg.toFloat(), 0f, 0f, 1f); android.opengl.Matrix.translateM(m, 0, -0.5f, -0.5f, 0f); return m }
    private fun show(x: Int, y: Int, w: Int, hh: Int, rm: FloatArray? = null) {
        plain.drawRgb(tex[cur], rm ?: LookDrawer.ID, W, H, x, y, w, hh)
        if (ovTex != 0) {
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val om = if (rm == null) FLIP else FloatArray(16).also { android.opengl.Matrix.multiplyMM(it, 0, FLIP, 0, rm, 0) }
            plain.drawRgb(ovTex, om, W, H, x, y, w, hh)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        val dm = dim
        if (dm > 0.002f) {   // fade of the whole picture to black (start / end of a recording)
            GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val wv = if (dimWhite) 1f else 0f; fade.cm = ZERO; fade.co = floatArrayOf(wv, wv, wv, 0f); fade.alpha = dm.coerceAtMost(1f); fade.drawRgb(tex[cur], LookDrawer.ID, W, H, x, y, w, hh); fade.cm = LookDrawer.ID.copyOf(); fade.co = floatArrayOf(0f, 0f, 0f, 0f)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
    }
    @Volatile var dim = 0f; @Volatile var dimWhite = false   // fade to white instead of black

    private fun uploadOverlay(b: Bitmap) {
        if (ovTex == 0) { val a = IntArray(1); GLES20.glGenTextures(1, a, 0); ovTex = a[0] }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ovTex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    companion object {
        val FLIP = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f)
        val ZERO = FloatArray(16).also { it[15] = 1f }
    }
}

/* stripes where the picture is almost white (too bright to keep detail) */
class Zebra(private val peaking: Boolean = false) {
    private var prog = 0; private var aPos = 0; private var uTex = 0; private var uT = 0; private var uPx = 0
    private val quad = java.nio.ByteBuffer.allocateDirect(8 * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
    private fun sh(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
    fun draw(tex: Int, x: Int, y: Int, w: Int, h: Int, ms: Long, pxW: Float = 0f, pxH: Float = 0f) {
        if (prog == 0) {
            prog = GLES20.glCreateProgram()
            GLES20.glAttachShader(prog, sh(GLES20.GL_VERTEX_SHADER, "attribute vec2 p; varying vec2 tc; void main(){ gl_Position = vec4(p, 0.0, 1.0); tc = p * 0.5 + 0.5; }"))
            GLES20.glAttachShader(prog, sh(GLES20.GL_FRAGMENT_SHADER, if (peaking) "precision mediump float; varying vec2 tc; uniform sampler2D tex; uniform float t; uniform vec2 px;" +
                "float L(vec2 o){ return dot(texture2D(tex, tc + o).rgb, vec3(0.299, 0.587, 0.114)); }" +
                "void main(){ float gx = L(vec2(px.x, 0.0)) - L(vec2(-px.x, 0.0)); float gy = L(vec2(0.0, px.y)) - L(vec2(0.0, -px.y)); float g = sqrt(gx * gx + gy * gy);" +
                " if (g < 0.22) discard; gl_FragColor = vec4(1.0, 0.15, 0.15, 0.9); }" else "precision mediump float; varying vec2 tc; uniform sampler2D tex; uniform float t;" +
                "void main(){ vec3 c = texture2D(tex, tc).rgb; float l = dot(c, vec3(0.299, 0.587, 0.114)); if (l < 0.96) discard;" +
                " float s = step(0.5, fract((gl_FragCoord.x + gl_FragCoord.y + t) / 18.0)); gl_FragColor = vec4(vec3(s), 0.85); }"))
            GLES20.glLinkProgram(prog); aPos = GLES20.glGetAttribLocation(prog, "p"); uTex = GLES20.glGetUniformLocation(prog, "tex"); uT = GLES20.glGetUniformLocation(prog, "t"); uPx = GLES20.glGetUniformLocation(prog, "px")
        }
        GLES20.glViewport(x, y, w, h); GLES20.glUseProgram(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex); GLES20.glUniform1i(uTex, 0); GLES20.glUniform1f(uT, (ms / 40 % 18).toFloat()); if (uPx >= 0) GLES20.glUniform2f(uPx, pxW * 1.5f, pxH * 1.5f)
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glEnableVertexAttribArray(aPos); GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); GLES20.glDisableVertexAttribArray(aPos); GLES20.glDisable(GLES20.GL_BLEND)
    }
}
