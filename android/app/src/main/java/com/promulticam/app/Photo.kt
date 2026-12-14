package com.promulticam.app

import com.promulticam.app.Ui.t
import androidx.appcompat.app.AlertDialog
import android.widget.Toast
import android.widget.LinearLayout
import android.view.Gravity
import android.graphics.Color
import android.content.Intent
import android.app.Activity
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ExifInterface
import android.media.ImageReader
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import android.view.WindowManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Photos: a still from the Director's picture, or a full-size HD photo from a camera phone */
object Photo {
    /* the camera's own full-size photo: the live video pauses for about a second, then carries on */
    @SuppressLint("MissingPermission")
    fun still(ctx: Context, cam: Rtc.Cam, vw: Int, vh: Int, noExt: Boolean = false, mode: String = "hdr", done: (ByteArray?) -> Unit) {
        val th = HandlerThread("pmc-photo").apply { start() }; val h = Handler(th.looper)
        val main = Handler(ctx.mainLooper)
        var sent = false
        fun finish(b: ByteArray?) {
            if (sent) return; sent = true
            main.post { try { cam.capturer.startCapture(vw, vh, 30); cam.lock30() } catch (e: Exception) {}; done(b) }
            h.postDelayed({ th.quitSafely() }, 500)
        }
        Thread {
            try { cam.capturer.stopCapture() } catch (e: Exception) {}
            try {
                val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                val id = cm.cameraIdList.firstOrNull { (cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT) == cam.front }
                    ?: cm.cameraIdList.first()
                val ch = cm.getCameraCharacteristics(id)
                val map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
                // the phone's own HDR photo (the same processing as its camera app), when the phone offers it to apps (Android 12+)
                val ext = if (!noExt && Build.VERSION.SDK_INT >= 31) hdrExt(cm, id, mode) else null
                lastMode = if (ext != null) mode else ""
                val size = ext?.second ?: map.getOutputSizes(ImageFormat.JPEG).maxByOrNull { it.width.toLong() * it.height }!!
                val sensor = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
                @Suppress("DEPRECATION") val rot = when ((ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation) {
                    Surface.ROTATION_90 -> 90; Surface.ROTATION_180 -> 180; Surface.ROTATION_270 -> 270; else -> 0 }
                val jpegRot = if (cam.front) (sensor + rot) % 360 else (sensor - rot + 360) % 360   // screen turned with the phone (back: sensor − screen turn)   // rot = how the screen is turned (opposite of how the phone is turned)
                val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 1)
                reader.setOnImageAvailableListener({ r ->
                    val img = r.acquireLatestImage()
                    val b = img?.planes?.get(0)?.buffer?.let { bb -> ByteArray(bb.remaining()).also { bb.get(it) } }
                    img?.close(); finish(b)
                }, h)
                cm.openCamera(id, object : CameraDevice.StateCallback() {
                    override fun onOpened(dev: CameraDevice) {
                        if (ext != null && Build.VERSION.SDK_INT >= 31) { extShot(cm, id, dev, ext.first, reader, h, { b ->
                            if (b == null) { if (!sent) { sent = true; h.postDelayed({ th.quitSafely() }, 500); main.postDelayed({ still(ctx, cam, vw, vh, true, mode, done) }, 300) } }   // HDR mode failed: the normal photo
                            else finish(try { upright(b, jpegRot, cam.front) } catch (e: Throwable) { b }) }); return }
                        @Suppress("DEPRECATION")
                        dev.createCaptureSession(listOf(reader.surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(s: CameraCaptureSession) {
                                try {
                                    // a short warm-up so focus and brightness settle, then the photo
                                    val pre = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(reader.surface)
                                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) }
                                    val shot = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply { addTarget(reader.surface)
                                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                        set(CaptureRequest.JPEG_ORIENTATION, 0); set(CaptureRequest.JPEG_QUALITY, 95.toByte()) }   // some phones ignore this: we turn it ourselves below
                                    // the warm-up frames are dropped: only the last picture is kept
                                    reader.setOnImageAvailableListener({ r -> r.acquireLatestImage()?.close() }, h)
                                    s.setRepeatingRequest(pre.build(), null, h)
                                    h.postDelayed({
                                        try {
                                            s.stopRepeating()
                                            reader.setOnImageAvailableListener({ r ->
                                                val img = r.acquireLatestImage()
                                                val b = img?.planes?.get(0)?.buffer?.let { bb -> ByteArray(bb.remaining()).also { bb.get(it) } }
                                                img?.close(); try { dev.close() } catch (e: Exception) {}; reader.close()
                                                finish(b?.let { try { upright(it, jpegRot, cam.front) } catch (e: Throwable) { it } })
                                            }, h)
                                            s.capture(shot.build(), null, h)
                                        } catch (e: Exception) { dev.close(); finish(null) }
                                    }, 900)
                                } catch (e: Exception) { dev.close(); finish(null) }
                            }
                            override fun onConfigureFailed(s: CameraCaptureSession) { dev.close(); finish(null) }
                        }, h)
                    }
                    override fun onDisconnected(dev: CameraDevice) { dev.close(); finish(null) }
                    override fun onError(dev: CameraDevice, e: Int) { dev.close(); finish(null) }
                }, h)
                h.postDelayed({ finish(null) }, 8000)
            } catch (e: Exception) { finish(null) }
        }.start()
    }

    /* which of the phone's own photo modes to use: HDR first, then its automatic mode; null = none offered */
    @androidx.annotation.RequiresApi(31)
    /* the photo mode actually used for the last photo ("" = normal photo: the phone does not offer that mode) */
    @Volatile var lastMode = ""
    /* mode: hdr (default), night, bokeh (blurred background) */
    private fun hdrExt(cm: CameraManager, id: String, mode: String = "hdr"): Pair<Int, android.util.Size>? = try {
        val ec = cm.getCameraExtensionCharacteristics(id)
        when (mode) { "night" -> listOf(android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_NIGHT); "bokeh" -> listOf(android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_BOKEH)
            else -> listOf(android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_HDR, android.hardware.camera2.CameraExtensionCharacteristics.EXTENSION_AUTOMATIC) }
            .firstOrNull { e -> e in ec.supportedExtensions && ec.getExtensionSupportedSizes(e, ImageFormat.JPEG).isNotEmpty() && ec.getExtensionSupportedSizes(e, android.graphics.SurfaceTexture::class.java).isNotEmpty() }
            ?.let { e -> e to ec.getExtensionSupportedSizes(e, ImageFormat.JPEG).maxByOrNull { it.width.toLong() * it.height }!! }
    } catch (e: Throwable) { null }
    /* photo through the phone's HDR mode: a short preview so focus and light settle, then one picture */
    @androidx.annotation.RequiresApi(31)
    private fun extShot(cm: CameraManager, id: String, dev: CameraDevice, ext: Int, reader: ImageReader, h: Handler, fin: (ByteArray?) -> Unit) {
        val exe = java.util.concurrent.Executor { r -> h.post(r) }
        val ps = cm.getCameraExtensionCharacteristics(id).getExtensionSupportedSizes(ext, android.graphics.SurfaceTexture::class.java).minByOrNull { kotlin.math.abs(it.width - 1280) }!!
        val st = android.graphics.SurfaceTexture(false).apply { setDefaultBufferSize(ps.width, ps.height) }; val pv = android.view.Surface(st)
        fun end(b: ByteArray?) { try { dev.close() } catch (e: Exception) {}; try { reader.close() } catch (e: Exception) {}; h.postDelayed({ try { pv.release(); st.release() } catch (e: Exception) {} }, 300); fin(b) }
        reader.setOnImageAvailableListener({ r -> val img = r.acquireLatestImage()
            val b = img?.planes?.get(0)?.buffer?.let { bb -> ByteArray(bb.remaining()).also { bb.get(it) } }; img?.close(); end(b) }, h)
        val cfg = android.hardware.camera2.params.ExtensionSessionConfiguration(ext,
            listOf(android.hardware.camera2.params.OutputConfiguration(pv), android.hardware.camera2.params.OutputConfiguration(reader.surface)), exe,
            object : android.hardware.camera2.CameraExtensionSession.StateCallback() {
                override fun onConfigured(s: android.hardware.camera2.CameraExtensionSession) {
                    try {
                        val cb = object : android.hardware.camera2.CameraExtensionSession.ExtensionCaptureCallback() {}
                        s.setRepeatingRequest(dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(pv) }.build(), exe, cb)
                        h.postDelayed({ try {
                            s.capture(dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply { addTarget(reader.surface)
                                set(CaptureRequest.JPEG_ORIENTATION, 0); set(CaptureRequest.JPEG_QUALITY, 95.toByte()) }.build(), exe,
                                object : android.hardware.camera2.CameraExtensionSession.ExtensionCaptureCallback() {
                                    override fun onCaptureFailed(session: android.hardware.camera2.CameraExtensionSession, request: CaptureRequest) { end(null) } })
                        } catch (e: Exception) { end(null) } }, 900)
                    } catch (e: Exception) { end(null) }
                }
                override fun onConfigureFailed(s: android.hardware.camera2.CameraExtensionSession) { end(null) }
            })
        try { dev.createExtensionSession(cfg) } catch (e: Exception) { end(null) }
    }

    /* the sensor picture turned the way the phone is held (we asked the camera for the plain sensor picture) */
    fun upright(jpeg: ByteArray, deg: Int, front: Boolean): ByteArray {
        if (deg % 360 == 0) return jpeg
        val b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return jpeg
        val r = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(deg.toFloat()) }, true); b.recycle()
        return ByteArrayOutputStream().also { r.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray()
    }

    /* a JPEG turned upright, with the look's colours and (optional) the brand on top */
    fun styled(jpeg: ByteArray, lookF: String, ov: Bitmap?, progW: Int, progH: Int, zoom: Float = 1f, px: Float = 0f, py: Float = 0f, ref: Bitmap? = null, turn: Int = 0): ByteArray {
        var b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return jpeg
        val o = try { ExifInterface(ByteArrayInputStream(jpeg)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) } catch (e: Exception) { 1 }
        val deg = when (o) { ExifInterface.ORIENTATION_ROTATE_90 -> 90; ExifInterface.ORIENTATION_ROTATE_180 -> 180; ExifInterface.ORIENTATION_ROTATE_270 -> 270; else -> 0 }
        val all = (deg + turn) % 360
        if (all != 0) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(all.toFloat()) }, true)
        // with the brand on, the photo is cut to the same shape as the video so the brand sits right
        var w = b.width; var hh = b.height
        if (ov != null && progW > 0 && progH > 0) {
            val want = progW.toFloat() / progH
            if (w.toFloat() / hh > want) w = (hh * want).toInt() else hh = (w / want).toInt()
        }
        val out = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888); val c = Canvas(out)
        val p = Paint(Paint.FILTER_BITMAP_FLAG); p.colorFilter = ColorMatrixColorFilter(colour(lookF))
        // the same zoom and framing as the screen showed, so the photo holds what was seen
        val z = zoom.coerceIn(1f, 8f); val cw = (w / z).toInt(); val ch = (hh / z).toInt(); val lim = 0.5f - 0.5f / z
        val cx = b.width / 2f + px.coerceIn(-lim, lim) * w; val cy = b.height / 2f + py.coerceIn(-lim, lim) * hh
        var src = Rect((cx - cw / 2f).toInt().coerceIn(0, b.width - cw), (cy - ch / 2f).toInt().coerceIn(0, b.height - ch), 0, 0).apply { right = left + cw; bottom = top + ch }
        // best of all: find on the photo exactly the part the screen showed (phones' video and photo views differ a little)
        if (ref != null) try { matchCrop(b, ref, w, hh)?.let { src = it } } catch (e: Throwable) {}
        c.drawBitmap(b, src, Rect(0, 0, w, hh), p)
        ov?.let { c.drawBitmap(it, null, Rect(0, 0, w, hh), Paint(Paint.FILTER_BITMAP_FLAG)) }
        return jpg(out)
    }

    private fun grey(b: Bitmap, w: Int, h: Int): FloatArray { val sm = Bitmap.createScaledBitmap(b, w, h, true); val px = IntArray(w * h); sm.getPixels(px, 0, w, 0, 0, w, h)
        return FloatArray(w * h) { val c = px[it]; ((c shr 16 and 255) * 0.3f + (c shr 8 and 255) * 0.59f + (c and 255) * 0.11f) } }
    /* where on the photo is the picture the screen showed? tries sizes and positions on small grey copies; null when unsure */
    private fun matchCrop(b: Bitmap, ref: Bitmap, w: Int, hh: Int): Rect? {
        val rw = 48; val rh = maxOf(16, Math.round(rw * ref.height.toFloat() / ref.width)); val R = grey(ref, rw, rh)
        val sw = 320; val sh = Math.round(sw * b.height.toFloat() / b.width); val S = grey(b, sw, sh); val k = sw.toFloat() / b.width
        val idx = ArrayList<Int>(); for (y in (rh * 0.2f).toInt() until (rh * 0.9f).toInt()) for (x in (rw * 0.08f).toInt() until (rw * 0.92f).toInt()) idx.add(y * rw + x)
        var rm = 0f; for (i in idx) rm += R[i]; rm /= idx.size
        var rs = 0f; for (i in idx) rs += (R[i] - rm) * (R[i] - rm); rs = Math.sqrt((rs / idx.size).toDouble()).toFloat().coerceAtLeast(4f)
        if (rs < 6f) return null   // a flat picture (wall, dark): nothing to match on
        val cand = FloatArray(idx.size)
        fun cost(z: Float, dx: Float, dy: Float, flip: Boolean): Float {
            val cw = w / z * k; val ch = hh / z * k; val l = sw / 2f + dx * sw - cw / 2; val t = sh / 2f + dy * sh - ch / 2
            if (l < 0 || t < 0 || l + cw > sw || t + ch > sh) return Float.MAX_VALUE
            var m = 0f
            for ((j, i) in idx.withIndex()) { var x = (i % rw + 0.5f) / rw; if (flip) x = 1 - x; val y = (i / rw + 0.5f) / rh
                val v = S[(t + y * ch).toInt().coerceIn(0, sh - 1) * sw + (l + x * cw).toInt().coerceIn(0, sw - 1)]; cand[j] = v; m += v }
            m /= idx.size; var sd = 0f; for (j in idx.indices) sd += (cand[j] - m) * (cand[j] - m); sd = Math.sqrt((sd / idx.size).toDouble()).toFloat().coerceAtLeast(4f)
            var e = 0f; for ((j, i) in idx.withIndex()) e += Math.abs((cand[j] - m) / sd - (R[i] - rm) / rs); return e / idx.size }
        var best = Float.MAX_VALUE; var bz = 1f; var bx = 0f; var by = 0f; var bf = false
        // wide range: on a widescreen (16:9) picture the video view can be much tighter than the photo
        for (flip in listOf(false, true)) { var z = 0.8f; while (z <= 2.6f) { var dx = -0.3f; while (dx <= 0.301f) { var dy = -0.3f; while (dy <= 0.301f) {
            val e = cost(z, dx, dy, flip); if (e < best) { best = e; bz = z; bx = dx; by = dy; bf = flip }; dy += 0.03f }; dx += 0.03f }; z += 0.06f } }
        var step = 0.015f; repeat(4) { val z0 = bz; val x0 = bx; val y0 = by
            for (a in -2..2) for (c in -2..2) for (d in -2..2) { val e = cost(z0 + a * step * 2, x0 + c * step, y0 + d * step, bf); if (e < best) { best = e; bz = z0 + a * step * 2; bx = x0 + c * step; by = y0 + d * step } }
            step /= 2 }
        if (best > 0.55f) return null   // not a clear match: keep the usual cut
        val cw = (w / bz).toInt(); val ch = (hh / bz).toInt(); val l = (b.width / 2f + bx * b.width - cw / 2f).toInt().coerceIn(0, b.width - cw); val t = (b.height / 2f + by * b.height - ch / 2f).toInt().coerceIn(0, b.height - ch)
        return Rect(l, t, l + cw, t + ch)
    }
    fun colour(lookF: String): ColorMatrix {
        val (m, o) = Looks.matrix(lookF)   // column-major 4x4 + offset (0..1)
        val a = FloatArray(20)
        for (i in 0..2) { for (j in 0..2) a[i * 5 + j] = m[j * 4 + i]; a[i * 5 + 4] = o[i] * 255f }
        a[18] = 1f
        return ColorMatrix(a)
    }

    /* a video frame made crisper for a photo: gentle unsharp mask (soft areas stay soft, edges a little sharper) */
    fun crisp(src: Bitmap, amt: Float = 0.45f): Bitmap {
        val w = src.width; val h = src.height; if (w < 3 || h < 3) return src
        val a = IntArray(w * h); src.getPixels(a, 0, w, 0, 0, w, h); val o = a.copyOf()
        val k = (amt * 256).toInt()
        for (y in 1 until h - 1) { val r0 = (y - 1) * w; val r1 = y * w; val r2 = (y + 1) * w
            for (x in 1 until w - 1) {
                val c = a[r1 + x]; var sr = 0; var sg = 0; var sb = 0
                for (q in intArrayOf(a[r0 + x], a[r2 + x], a[r1 + x - 1], a[r1 + x + 1])) { sr += (q shr 16) and 255; sg += (q shr 8) and 255; sb += q and 255 }
                val cr = (c shr 16) and 255; val cg = (c shr 8) and 255; val cb = c and 255
                fun f(v: Int, s4: Int): Int { val d = v * 4 - s4; val dd = if (d > 12 || d < -12) d else 0; return (v + ((dd * k) shr 10)).coerceIn(0, 255) }
                o[r1 + x] = (c and -0x1000000) or (f(cr, sr) shl 16) or (f(cg, sg) shl 8) or f(cb, sb) } }
        return Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888)
    }
    fun jpg(b: Bitmap, q: Int = 94): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, q, it) }.toByteArray()

    /* RGBA rows read from the GPU (bottom row first) into an upright picture */
    fun fromGl(px: java.nio.ByteBuffer, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); px.rewind(); b.copyPixelsFromBuffer(px)
        return Bitmap.createBitmap(b, 0, 0, w, h, Matrix().apply { postScale(1f, -1f) }, false)
    }

    /* photos are kept inside the app first (preview, then save / share / delete) */
    fun dir(ctx: Context): File = File(ctx.filesDir, "photos").apply { mkdirs() }
    fun keep(ctx: Context, jpeg: ByteArray, title: String): File? = try {
        val t = title.trim().replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(32).ifEmpty { "Photo" }
        File(dir(ctx), String.format(Locale.US, "%s_%s.jpg", t, SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date()))).also { it.writeBytes(jpeg) }
    } catch (e: Exception) { null }
    fun list(ctx: Context): List<File> = (dir(ctx).listFiles { f -> f.name.endsWith(".jpg") } ?: emptyArray()).sortedByDescending { it.lastModified() }
    fun thumb(f: File, side: Int): Bitmap? = try {
        val o = BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= side) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    } catch (e: Exception) { null }

    /* save into the phone's gallery: Pictures/ProMultiCam */
    fun save(ctx: Context, jpeg: ByteArray, title: String): Boolean = try {
        val t = title.trim().replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(32).ifEmpty { "Photo" }
        val name = if (title.endsWith(".jpg")) title else String.format(Locale.US, "%s_%s.jpg", t, SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date()))
        if (Build.VERSION.SDK_INT >= 29) {
            val cv = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ProMultiCam"); put(MediaStore.Images.Media.IS_PENDING, 1) }
            val u = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)!!
            ctx.contentResolver.openOutputStream(u)!!.use { it.write(jpeg) }
            ctx.contentResolver.update(u, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null); true
        } else {
            @Suppress("DEPRECATION") val d = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "ProMultiCam"); d.mkdirs()
            val f = File(d, name); f.writeBytes(jpeg); MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), arrayOf("image/jpeg"), null); true
        }
    } catch (e: Exception) { false }
}

/* full-screen photo viewer (zoom, swipe, save, share, delete), used by the Director and Saved Recordings */
object PhotoView {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
        fun show(a: Activity, start: Int, onChange: () -> Unit) {
            var files = Photo.list(a); if (files.isEmpty()) return
            var i = start.coerceIn(0, files.size - 1)
            val dlg = android.app.Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            val col = LinearLayout(a); col.orientation = LinearLayout.VERTICAL; col.setBackgroundColor(Color.BLACK)
            val top = LinearLayout(a); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL; val d = Ui.px(a, 12); top.setPadding(d, d, d, 0)
            val cnt = Ui.label(a, "", 15f, Color.WHITE, true); top.addView(cnt, LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(Ui.btn(a, "✕") { dlg.dismiss() }, LinearLayout.LayoutParams(Ui.px(a, 52), Ui.px(a, 52)))
            col.addView(top)
            val iv = ZoomImage(a)
            col.addView(iv, LinearLayout.LayoutParams(-1, 0, 1f))
            fun draw() { files = Photo.list(a); if (files.isEmpty()) { dlg.dismiss(); onChange(); return }
                i = i.coerceIn(0, files.size - 1); cnt.text = "${i + 1} / ${files.size}"; val f = files[i]
                Thread { val b = Photo.thumb(f, 2400); main.post { iv.show(b) } }.start() }
            // two fingers or double-tap to zoom; swipe left / right (when not zoomed) for the other photos
            iv.onSwipe = { d -> if (d < 0 && i < files.size - 1) { i++; draw() } else if (d > 0 && i > 0) { i--; draw() } }
            val row = LinearLayout(a); row.orientation = LinearLayout.HORIZONTAL; row.setPadding(d, d, d, d)
            row.addView(Ui.btn(a, t("Save to Phone", "Simpan ke telefon"), true) { val f = files[i]
                Thread { val ok = Photo.save(a, f.readBytes(), f.name); main.post { Toast.makeText(a, if (ok) t("Saved to the gallery", "Disimpan ke galeri") else t("Could not save the photo", "Gambar tak dapat disimpan"), Toast.LENGTH_SHORT).show() } }.start() },
                LinearLayout.LayoutParams(0, Ui.px(a, 52), 1.4f))
            row.addView(Ui.btn(a, t("Share", "Kongsi")) { val f = files[i]
                try { a.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, Store.uri(a, f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), t("Share", "Kongsi"))) } catch (e: Exception) {} },
                LinearLayout.LayoutParams(0, Ui.px(a, 52), 1f).apply { leftMargin = d / 2 })
            row.addView(Ui.btn(a, t("Delete", "Padam")) { val f = files[i]
                AlertDialog.Builder(a).setMessage(t("Delete this photo?", "Padam gambar ini?")).setPositiveButton(t("Delete", "Padam")) { _, _ -> f.delete(); draw(); onChange() }
                    .setNegativeButton(t("Cancel", "Batal"), null).show() },
                LinearLayout.LayoutParams(0, Ui.px(a, 52), 1f).apply { leftMargin = d / 2 })
            col.addView(row)
            dlg.setContentView(col); draw(); dlg.show()
        }
}
