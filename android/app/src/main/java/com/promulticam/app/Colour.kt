package com.promulticam.app

import org.webrtc.VideoFrame

/* Colour match between cameras: each phone sees white and grey a bit differently (yellowish, bluish, darker).
   We look only at the near-grey parts of each picture (walls, plates, steel), so the food's own colours do not count,
   and give each camera small red/green/blue gains so its grey matches the reference camera's grey. */
object Colour {
    /* (average colour of the near-grey pixels, how many there were, average brightness) from a tiny 32×32 picture */
    fun measure(i: VideoFrame.I420Buffer): Triple<FloatArray, Int, Float>? {
        val w = i.width; val h = i.height; if (w < 4 || h < 4) return null
        val y = i.dataY; val u = i.dataU; val v = i.dataV; val sy = i.strideY; val su = i.strideU; val sv = i.strideV
        var r0 = 0f; var g0 = 0f; var b0 = 0f; var n = 0; var lt = 0f; var all = 0
        for (yy in 0 until h) for (xx in 0 until w) {
            val Y = (y.get(yy * sy + xx).toInt() and 255) / 255f
            val U = ((u.get((yy / 2) * su + xx / 2).toInt() and 255) - 128) / 255f; val V = ((v.get((yy / 2) * sv + xx / 2).toInt() and 255) - 128) / 255f
            val r = (Y + 1.403f * V).coerceIn(0f, 1f); val g = (Y - 0.344f * U - 0.714f * V).coerceIn(0f, 1f); val b = (Y + 1.77f * U).coerceIn(0f, 1f)
            lt += Y; all++
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
            if (Y in 0.25f..0.92f && mx > 0f && (mx - mn) / mx < 0.2f) { r0 += r; g0 += g; b0 += b; n++ }
        }
        if (all == 0) return null
        return Triple(if (n > 0) floatArrayOf(r0 / n, g0 / n, b0 / n) else floatArrayOf(0f, 0f, 0f), n, lt / all)
    }
    /* gains that make this camera's grey look like the reference camera's grey (and nearly as bright), kept small */
    fun gains(refNeu: FloatArray, refLum: Float, neu: FloatArray, lum: Float): FloatArray {
        fun lumOf(c: FloatArray) = 0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]
        val rl = lumOf(refNeu); val sl = lumOf(neu); if (rl <= 0.01f || sl <= 0.01f) return floatArrayOf(1f, 1f, 1f)
        val g = FloatArray(3) { k -> (refNeu[k] / rl) / maxOf(0.01f, neu[k] / sl) }
        val gl = lumOf(g); for (k in 0..2) g[k] /= maxOf(0.01f, gl)            // colour only, same brightness
        val br = if (lum > 0.02f && refLum > 0.02f) Math.sqrt((refLum / lum).toDouble()).toFloat().coerceIn(0.88f, 1.12f) else 1f
        return FloatArray(3) { k -> (g[k] * br).coerceIn(0.78f, 1.28f) }
    }
}
