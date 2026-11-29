package com.promulticam.app

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import java.io.File

/* Follow an object in a video: the user taps it once, then each next picture is searched around the last place
   for the part that looks most like it. Small grey pictures, so it is quick. Returns (time µs inside the file, x, y as 0..1). */
object Track {
    private const val GW = 192
    private fun grey(b: Bitmap, w: Int, h: Int): IntArray { val s = Bitmap.createScaledBitmap(b, w, h, true); val px = IntArray(w * h); s.getPixels(px, 0, w, 0, 0, w, h); if (s !== b) s.recycle()
        return IntArray(w * h) { i -> val c = px[i]; ((c shr 16 and 255) * 77 + (c shr 8 and 255) * 150 + (c and 255) * 29) shr 8 } }
    fun run(file: File, fromUs: Long, toUs: Long, stepUs: Long, x0: Float, y0: Float, progress: (Int) -> Unit): List<Triple<Long, Float, Float>> {
        val r = MediaMetadataRetriever(); r.setDataSource(file.absolutePath)
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        var vw = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 1080; var vh = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 1920
        if (rot == 90 || rot == 270) { val t = vw; vw = vh; vh = t }
        val gh = maxOf(16, GW * vh / vw)
        fun frame(us: Long): IntArray? { var b = r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
            if ((b.width > b.height) != (vw > vh) && rot != 0) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
            return grey(b, GW, gh) }
        val out = ArrayList<Triple<Long, Float, Float>>()
        try {
            val R = 9; val S = 12; var px = (x0 * GW).toInt().coerceIn(R, GW - R - 1); var py = (y0 * gh).toInt().coerceIn(R, gh - R - 1)
            val f0 = frame(fromUs) ?: return out
            val tpl = FloatArray((2 * R + 1) * (2 * R + 1)); var k = 0
            for (dy in -R..R) for (dx in -R..R) tpl[k++] = f0[(py + dy) * GW + px + dx].toFloat()
            out.add(Triple(fromUs, x0, y0))
            var t = fromUs + stepUs; val n = ((toUs - fromUs) / stepUs).coerceAtLeast(1)
            while (t <= toUs) {
                val f = frame(t) ?: break
                var best = Long.MAX_VALUE; var bx = px; var by = py
                for (sy in -S..S) for (sx in -S..S) { val cx = px + sx; val cy = py + sy; if (cx < R || cy < R || cx >= GW - R || cy >= gh - R) continue
                    var d = 0L; var q = 0
                    for (dy in -R..R) { val row = (cy + dy) * GW + cx; for (dx in -R..R) { d += kotlin.math.abs(f[row + dx] - tpl[q].toInt()); q++ } ; if (d >= best) break }
                    if (d < best) { best = d; bx = cx; by = cy } }
                px = bx; py = by
                // the look of the object changes a little: keep the pattern up to date
                q@ run { var q = 0; for (dy in -R..R) for (dx in -R..R) { tpl[q] = tpl[q] * 0.8f + f[(py + dy) * GW + px + dx] * 0.2f; q++ } }
                out.add(Triple(t, px.toFloat() / GW, py.toFloat() / gh))
                progress(((t - fromUs) * 100 / maxOf(1, toUs - fromUs)).toInt())
                t += stepUs
            }
            if (n < 0) return out
        } catch (e: Exception) {} finally { r.release() }
        return out
    }
}
