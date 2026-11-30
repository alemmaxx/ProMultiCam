package com.promulticam.app

import android.content.Context
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import android.os.Handler
import android.util.Range
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import org.webrtc.CameraVideoCapturer

/* Tap to focus (and set brightness) at a point of the picture, like a phone camera.
   x, y are 0..1 of the picture as it is shown (upright). auto = back to continuous focus. */
object Focus {
    /* torch and brightness stay on when focus is changed later */
    var torch = false; var ev = 0
    /* backlight fix: one stop darker, and the phone's own HDR scene mode when the phone has it */
    var hdr = false; @Volatile var hdrOk = false
    /* backlight fix: how much darker (half stops), changed one small step at a time so the picture never jumps */
    @Volatile var blEv = 0; private val ui = Handler(android.os.Looper.getMainLooper())
    fun backlight(cap: CameraVideoCapturer, front: Boolean, on: Boolean) {
        hdr = on; val to = if (on) 2 else 0
        fun step() { if (blEv == to) return; blEv += if (to > blEv) 1 else -1; light(cap, front, torch, ev); ui.postDelayed({ step() }, 400) }
        ui.removeCallbacksAndMessages(null); step()
    }
    /* hdrBlock: the phone's HDR made the video slow, so only the app's backlight fix is used
       wide: the 0.5× ultra-wide lens (when the phone has one); lock: focus, brightness and colour stay as they are now */
    var eis = true   // steady video (crops the picture a little); off in Photo mode so the screen shows the whole photo
    var hdrBlock = false; var wide = false; @Volatile var wideOk = false; var lock = false
    /* lamps flicker at the mains frequency: 60 Hz in these countries, 50 Hz elsewhere (Malaysia: 50) */
    private val HZ60 = setOf("US", "CA", "MX", "BR", "CO", "VE", "PE", "EC", "KR", "TW", "PH", "SA", "PR", "GT", "HN", "NI", "CR", "PA", "DO", "BS", "JM", "BZ", "LR", "BM", "GU", "AS")
    private fun antiBand(): Int = if (java.util.Locale.getDefault().country.uppercase() in HZ60) CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_60HZ else CameraMetadata.CONTROL_AE_ANTIBANDING_MODE_50HZ
    fun light(cap: CameraVideoCapturer, front: Boolean, torchOn: Boolean, evStep: Int): Boolean { torch = torchOn; ev = evStep; return tap(cap, 0.5f, 0.5f, front, true) }
    private fun session(cap: Any): Any? {
        var c: Class<*>? = cap.javaClass
        while (c != null && c != Any::class.java) {
            for (f in c.declaredFields) { try { f.isAccessible = true; val v = f.get(cap); if (v != null && v.javaClass.simpleName == "Camera2Session") return v } catch (e: Exception) {} }
            c = c.superclass
        }
        return null
    }
    private fun <T> field(o: Any, type: Class<T>): T? {
        for (f in o.javaClass.declaredFields) { try { f.isAccessible = true; val v = f.get(o); if (v != null && type.isInstance(v)) return type.cast(v) } catch (e: Exception) {} }
        return null
    }
    fun tap(cap: CameraVideoCapturer, x0: Float, y0: Float, front: Boolean, auto: Boolean = false): Boolean {
        val s = session(cap) ?: return false
        val dev = field(s, CameraDevice::class.java) ?: return false
        val cs = field(s, CameraCaptureSession::class.java) ?: return false
        val sf = field(s, Surface::class.java) ?: return false
        val h = field(s, Handler::class.java) ?: return false
        val ch = field(s, CameraCharacteristics::class.java) ?: return false
        h.post {
            try {
                val rb = dev.createCaptureRequest(CameraDevice.TEMPLATE_RECORD); rb.addTarget(sf)
                val fr = ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                (fr?.filter { it.upper == 30 }?.minByOrNull { it.upper - it.lower } ?: fr?.maxByOrNull { it.upper })?.let { rb.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, it as Range<Int>) }
                if (eis && ch.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)?.contains(CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON) == true)
                    rb.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON)
                else rb.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
                // optical stabiliser too (steadier picture, no crop)
                if (ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON) == true)
                    rb.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON)
                // no flicker or moving bands under lamps
                val ab = antiBand(); if (ch.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES)?.contains(ab) == true) rb.set(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE, ab)
                // 0.5× ultra-wide lens (Android 11+, phones whose camera offers zoom below 1×)
                wideOk = false
                if (android.os.Build.VERSION.SDK_INT >= 30) ch.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let { zr ->
                    wideOk = zr.lower < 0.95f; if (wide && wideOk) rb.set(CaptureRequest.CONTROL_ZOOM_RATIO, maxOf(zr.lower, 0.5f)) }
                rb.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                val scenes = ch.get(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES) ?: intArrayOf()
                hdrOk = false   // the phone's HDR scene mode is not used for video: on some phones it made the picture dark or slow (photos still use the phone's HDR)
                if (hdrOk) { rb.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_USE_SCENE_MODE); rb.set(CaptureRequest.CONTROL_SCENE_MODE, CameraMetadata.CONTROL_SCENE_MODE_HDR) }
                if (torch && ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) rb.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_TORCH)
                ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)?.let { r -> val st = ch.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f
                    // ev = -2..+2 (in half stops of light)
                    rb.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, Math.round((ev - blEv) * 0.5f / maxOf(0.05f, st)).coerceIn(r.lower, r.upper)) }
                val afModes = ch.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
                if (lock) {   // keep focus, brightness and colour as they are: a hand or a pot in front changes nothing
                    rb.set(CaptureRequest.CONTROL_AE_LOCK, true); rb.set(CaptureRequest.CONTROL_AWB_LOCK, true)
                    if (afModes.contains(CameraMetadata.CONTROL_AF_MODE_AUTO)) { rb.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO); rb.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE) }
                    cs.setRepeatingRequest(rb.build(), null, h); return@post
                }
                if (auto) {
                    if (afModes.contains(CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO)) rb.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                    cs.setRepeatingRequest(rb.build(), null, h); return@post
                }
                // shown picture → sensor: undo the mirror (front) and the turn
                var u = x0.coerceIn(0f, 1f); val v = y0.coerceIn(0f, 1f); if (front) u = 1 - u
                val rot = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
                val (sx, sy) = when (rot) { 90 -> v to 1 - u; 270 -> 1 - v to u; 180 -> 1 - u to 1 - v; else -> u to v }
                val a = ch.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: Rect(0, 0, 4000, 3000)
                val half = (minOf(a.width(), a.height()) * 0.08f).toInt()
                val cx = (a.left + sx * a.width()).toInt(); val cy = (a.top + sy * a.height()).toInt()
                val r = Rect((cx - half).coerceAtLeast(a.left), (cy - half).coerceAtLeast(a.top), (cx + half).coerceAtMost(a.right - 1), (cy + half).coerceAtMost(a.bottom - 1))
                val m = arrayOf(MeteringRectangle(r, MeteringRectangle.METERING_WEIGHT_MAX - 1))
                if ((ch.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0) > 0) rb.set(CaptureRequest.CONTROL_AE_REGIONS, m)
                val canAf = (ch.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0) > 0 && afModes.contains(CameraMetadata.CONTROL_AF_MODE_AUTO)
                if (canAf) {
                    rb.set(CaptureRequest.CONTROL_AF_REGIONS, m); rb.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO)
                    rb.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_CANCEL); cs.capture(rb.build(), null, h)
                    rb.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE); cs.setRepeatingRequest(rb.build(), null, h)
                    rb.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START); cs.capture(rb.build(), null, h)
                } else cs.setRepeatingRequest(rb.build(), null, h)
            } catch (e: Exception) {}
        }
        return true
    }

    /* the gold focus square where the finger touched */
    fun ring(parent: FrameLayout, x: Float, y: Float, locked: Boolean = false) {
        val c: Context = parent.context; val sz = Ui.px(c, 76)
        val v = View(c); v.background = Ui.round(0x00000000, Ui.dp(c, 8f), Ui.GOLD, Ui.px(c, 2))
        parent.addView(v, FrameLayout.LayoutParams(sz, sz).apply { leftMargin = (x - sz / 2).toInt(); topMargin = (y - sz / 2).toInt() })
        v.scaleX = 1.5f; v.scaleY = 1.5f; v.alpha = 0f
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).withEndAction {
            v.animate().alpha(if (locked) 0.9f else 0f).setStartDelay(900).setDuration(400).withEndAction { if (!locked) (v.parent as? ViewGroup)?.removeView(v) }.start()
        }.start()
    }
}
