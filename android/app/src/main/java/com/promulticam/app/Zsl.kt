package com.promulticam.app

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.view.Surface
import android.view.WindowManager
import org.webrtc.CameraVideoCapturer

/* Instant full-size photo: in Photo mode the camera keeps a second, full-sensor picture output open beside the video.
   Pressing the button takes one photo from it straight away (no camera pause, no waiting).
   Video mode closes it again, so recording runs exactly as before. */
object Zsl {
    @Volatile private var owner: Any? = null       // the camera session it was added to
    @Volatile private var reader: ImageReader? = null
    @Volatile private var bad: Any? = null         // this session could not take it: do not try again
    @Volatile private var cb: ((ByteArray?) -> Unit)? = null
    fun ready(cap: CameraVideoCapturer) = reader != null && owner != null && owner === Focus.session(cap)

    private fun setSession(s: Any, ns: CameraCaptureSession) {
        for (f in s.javaClass.declaredFields) if (CameraCaptureSession::class.java.isAssignableFrom(f.type)) { f.isAccessible = true; f.set(s, ns); return }
    }
    /* outputs: the video picture (+ the full-size photo when on) */
    private fun rebuild(cap: CameraVideoCapturer, front: Boolean, on: Boolean) {
        val s = Focus.session(cap) ?: return
        if (on && (owner === s || bad === s)) return
        if (!on && owner !== s) { owner = null; reader?.close(); reader = null; return }
        val dev = Focus.field(s, CameraDevice::class.java) ?: return
        val sf = Focus.field(s, Surface::class.java) ?: return
        val h = Focus.field(s, Handler::class.java) ?: return
        val ch = Focus.field(s, CameraCharacteristics::class.java) ?: return
        val r = if (on) {
            val map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return
            val sizes = map.getOutputSizes(ImageFormat.JPEG) ?: return
            // the biggest picture up to about 13 MP (bigger ones are slow to save and add little)
            val sz = sizes.filter { it.width.toLong() * it.height <= 13_000_000L }.maxByOrNull { it.width.toLong() * it.height } ?: sizes.minByOrNull { it.width.toLong() * it.height } ?: return
            ImageReader.newInstance(sz.width, sz.height, ImageFormat.JPEG, 2)
        } else null
        h.post {
            try {
                dev.createCaptureSession(listOfNotNull(sf, r?.surface), object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(ns: CameraCaptureSession) {
                        try { setSession(s, ns) } catch (e: Exception) {}
                        val old = reader; reader = r; owner = if (r != null) s else null; if (old !== r) try { old?.close() } catch (e: Exception) {}
                        r?.setOnImageAvailableListener({ rr -> val img = try { rr.acquireLatestImage() } catch (e: Exception) { null } ?: return@setOnImageAvailableListener
                            val b = img.planes[0].buffer.let { bb -> ByteArray(bb.remaining()).also { bb.get(it) } }; img.close()
                            val c = cb; cb = null; c?.invoke(b) }, h)
                        Focus.light(cap, front, Focus.torch, Focus.ev)   // the video picture again, with focus/brightness as set
                    }
                    override fun onConfigureFailed(ns: CameraCaptureSession) {
                        bad = s; try { r?.close() } catch (e: Exception) {}
                        if (r != null) h.post { try { dev.createCaptureSession(listOf(sf), object : CameraCaptureSession.StateCallback() {   // back to video only
                            override fun onConfigured(n2: CameraCaptureSession) { try { setSession(s, n2) } catch (e: Exception) {}; Focus.light(cap, front, Focus.torch, Focus.ev) }
                            override fun onConfigureFailed(n2: CameraCaptureSession) {} }, h) } catch (e: Exception) {} }
                    }
                }, h)
            } catch (e: Exception) { bad = s; try { r?.close() } catch (x: Exception) {} }
        }
    }
    fun on(cap: CameraVideoCapturer, front: Boolean) = rebuild(cap, front, true)
    fun off(cap: CameraVideoCapturer, front: Boolean) { if (owner != null) rebuild(cap, front, false) }

    /* one photo now; false = not ready (use another way) */
    fun shoot(ctx: Context, cap: CameraVideoCapturer, front: Boolean, done: (ByteArray?) -> Unit): Boolean {
        if (!ready(cap)) return false
        val s = Focus.session(cap) ?: return false; val r = reader ?: return false
        val dev = Focus.field(s, CameraDevice::class.java) ?: return false
        val cs = Focus.field(s, CameraCaptureSession::class.java) ?: return false
        val h = Focus.field(s, Handler::class.java) ?: return false
        val ch = Focus.field(s, CameraCharacteristics::class.java) ?: return false
        val sensor = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        @Suppress("DEPRECATION") val rot = when ((ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation) {
            Surface.ROTATION_90 -> 90; Surface.ROTATION_180 -> 180; Surface.ROTATION_270 -> 270; else -> 0 }
        val jr = if (front) (sensor + rot) % 360 else (sensor - rot + 360) % 360   // screen turned with the phone (back: sensor − screen turn)
        var fired = false
        val fin: (ByteArray?) -> Unit = { b -> if (!fired) { fired = true; done(b?.let { try { Photo.upright(it, jr, front) } catch (e: Throwable) { it } }) } }
        cb = fin
        h.post {
            try {
                val rb = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE); rb.addTarget(r.surface)
                rb.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                val af = ch.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
                if (af.contains(CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)) rb.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                val nr = ch.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES) ?: intArrayOf()
                if (nr.contains(CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY)) rb.set(CaptureRequest.NOISE_REDUCTION_MODE, CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY)
                val ed = ch.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES) ?: intArrayOf()
                if (ed.contains(CameraMetadata.EDGE_MODE_HIGH_QUALITY)) rb.set(CaptureRequest.EDGE_MODE, CameraMetadata.EDGE_MODE_HIGH_QUALITY)
                if (Focus.torch && ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) rb.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_TORCH)
                ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)?.let { rr -> val st = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f
                    rb.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, Math.round((Focus.ev - Focus.blEv) * 0.5f / maxOf(0.05f, st)).coerceIn(rr.lower, rr.upper)) }
                if (android.os.Build.VERSION.SDK_INT >= 30 && Focus.wide && Focus.wideOk) ch.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let { zr -> rb.set(CaptureRequest.CONTROL_ZOOM_RATIO, maxOf(zr.lower, 0.5f)) }
                rb.set(CaptureRequest.JPEG_ORIENTATION, 0); rb.set(CaptureRequest.JPEG_QUALITY, 95.toByte())
                cs.capture(rb.build(), null, h)
                h.postDelayed({ if (!fired) { cb = null; fin(null) } }, 3000)
            } catch (e: Exception) { cb = null; fin(null) }
        }
        return true
    }
}
