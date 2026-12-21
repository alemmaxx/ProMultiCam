package com.promulticam.app

import kotlin.math.cos
import kotlin.math.sin

/* The same visual styles as the web app, turned into one colour matrix each (done on the GPU) */
object Looks {
    class Look(val id: String, val en: String, val ms: String, val f: String, val vig: Float = 0f, val bars: Boolean = false, val ev: Int = 0, val stamp: Boolean = false)   // ev: camera brightness step
    val BASIC = setOf("std", "supermassive", "warm")   // the 3 styles on the Basic plan
    val ALL = listOf(
        Look("std", "Standard", "Standard", ""),
        // bright, sharp, clear: lifts dark rooms, sharpens detail, richer colour, camera a little brighter, more data when saved
        Look("supermassive", "Supermassive", "Supermassive", "brightness(1.08) contrast(1.1) saturate(1.22) sharp(0.75) lift(0.3)", 0.12f, false, 1),
        // made for a scene; "Auto" picks one of these by itself from what the camera sees
        Look("malam", "Night Bright", "Pasar Malam", "brightness(1.12) contrast(1.06) saturate(1.14) blue(1.05) red(0.97) lift(0.55) soft(0.25)", 0.08f, false, 1),
        Look("sedap", "Food Glow", "Sedap", "brightness(1.05) contrast(1.12) saturate(1.38) sepia(0.08) red(1.05) sharp(0.6) lift(0.15)", 0.15f, false, 1),
        Look("produk", "Clean Product", "Produk Bersih", "brightness(1.1) contrast(1.08) saturate(1.05) blue(1.03) sharp(0.5) lift(0.2)", 0f, false, 1),
        Look("wajah", "Beauty", "Wajah Cantik", "brightness(1.08) contrast(0.95) saturate(1.08) sepia(0.06) red(1.03) soft(0.35) lift(0.25)", 0.1f, false, 1),
        Look("studio", "Soft Studio", "Studio Lembut", "brightness(1.05) contrast(0.92) saturate(0.98) lift(0.2) soft(0.1)"),
        Look("teal", "Teal & Orange", "Teal & Oren", "contrast(1.15) saturate(1.15) red(1.08) blue(1.06) green(0.96) hue-rotate(-6)", 0.3f),
        Look("kopi", "Moody Coffee", "Kopi Moody", "contrast(1.25) brightness(0.9) sepia(0.22) saturate(1.05)", 0.45f),
        Look("super", "Super", "Super", "contrast(1.08) saturate(1.18) brightness(1.03)", 0.22f),
        Look("fantastic", "Fantastic", "Fantastic", "sepia(0.14) saturate(1.28) contrast(1.12) hue-rotate(-5)", 0.38f),
        Look("superior", "Superior", "Superior", "contrast(1.16) saturate(1.22) brightness(0.99) sepia(0.06)", 0.3f),
        Look("cine", "Cinematic", "Sinematik", "contrast(1.15) saturate(0.82) hue-rotate(-6)", 0.6f, true),
        // film looks directors use (colour only: no effect on fps)
        Look("filem", "Film", "Filem", "contrast(1.12) saturate(1.05) red(1.07) blue(1.07) green(0.95) lift(0.12) hue-rotate(-4)", 0.45f, true),
        Look("golden", "Golden Hour", "Senja Emas", "sepia(0.18) saturate(1.2) red(1.06) brightness(1.06) contrast(1.05)", 0.25f),
        Look("bleach", "Bleach Bypass", "Aksi Pudar", "saturate(0.55) contrast(1.35) brightness(0.95)", 0.4f),
        Look("thriller", "Thriller", "Thriller", "green(1.08) red(0.94) blue(0.96) contrast(1.18) saturate(0.85)", 0.45f, true),
        Look("moon", "Moonlight", "Malam Biru", "blue(1.12) red(0.9) brightness(0.88) saturate(0.85) contrast(1.1)", 0.5f, true),
        Look("noir", "Noir", "Noir", "grayscale(1) contrast(1.5) brightness(0.88)", 0.7f, true),
        Look("pastel", "Pastel", "Pastel", "saturate(1.15) contrast(0.9) brightness(1.08) sepia(0.12) lift(0.2)"),
        Look("vintage", "Vintage Film", "Filem Lama", "contrast(0.9) saturate(0.85) sepia(0.2) lift(0.3)", 0.35f),
        Look("old", "Old School", "Old School", "sepia(0.75) contrast(1.1) brightness(0.92)", 0.6f),
        Look("warm", "Warm Kitchen", "Hangat Dapur", "sepia(0.25) saturate(1.3) brightness(1.05)"),
        Look("pop", "Food Pop", "Food Pop", "saturate(1.6) contrast(1.12)"),
        Look("bw", "Black & White", "Hitam Putih", "grayscale(1) contrast(1.25)", 0.6f),
        Look("vhs", "Retro 90s", "Retro 90an", "saturate(1.25) contrast(0.88) brightness(1.08) hue-rotate(-10)", stamp = true),
        // the small 2010-era pocket camera look: punchy colour, a little soft, cool white, orange date in the corner
        Look("digicam", "Digicam", "Digicam", "brightness(1.07) contrast(1.15) saturate(1.22) blue(1.05) red(0.98) soft(0.3)", 0.1f, stamp = true),
        Look("drama", "Dramatic", "Dramatik", "contrast(1.45) brightness(0.82) saturate(1.1)", 0.6f),
        Look("soft", "Soft", "Lembut", "brightness(1.1) contrast(0.85) saturate(0.9)"),
        // musical-film night looks: colour wash keeps the real colours (same as the web's multiply colour)
        Look("ungu", "Purple Dusk", "Senja Ungu", "contrast(1.12) saturate(1.2) brightness(1.14) red(0.79) green(0.65) blue(1.0)", 0.35f),
        Look("neon", "Neon Night", "Neon Malam", "contrast(1.25) saturate(1.45) brightness(1.1) red(0.62) green(0.89) blue(0.94)", 0.45f, true),
        Look("jeti", "Pink Twilight", "Senja Jambu", "contrast(1.05) saturate(1.1) brightness(1.1) red(1.0) green(0.76) blue(0.86)", 0.3f),
        Look("bintang", "Starry Blue", "Biru Bintang", "contrast(1.2) saturate(1.3) brightness(1.02) red(0.56) green(0.64) blue(1.0)", 0.55f, true),
        Look("siluet", "Silhouette", "Siluet", "grayscale(1) contrast(2) brightness(1.08)", 0.5f, true))
    fun byId(id: String?) = ALL.firstOrNull { it.id == id } ?: ALL[1]
    val AUTO_SET = listOf("supermassive", "malam", "sedap", "produk", "wajah")

    /* bright light behind the subject? (tiny RGBA copy, 32×32): 1 = yes, -1 = clearly not, 0 = unsure */
    fun backlit(px: ByteArray): Int {
        var n = 0; var hi = 0; var dk = 0; var cl = 0f; var cn = 0; var el = 0f; var en = 0; var sl = 0f; var sn = 0
        for (y in 0 until 32) for (x in 0 until 32) { val i = (y * 32 + x) * 4; if (i + 2 >= px.size) continue
            val l = (0.299f * (px[i].toInt() and 255) + 0.587f * (px[i + 1].toInt() and 255) + 0.114f * (px[i + 2].toInt() and 255)) / 255f
            n++; if (l > 0.92f) hi++; if (l < 0.8f) { sl += l; sn++ }; if (l < 0.15f) dk++; if (x in 8..23 && y in 8..23) { cl += l; cn++ } else { el += l; en++ } }
        if (n == 0 || cn == 0 || en == 0) return 0
        val h = hi.toFloat() / n; val c = cl / cn; val e = el / en; val k = dk.toFloat() / n
        // bright light behind, or a bright window inside a dark room (too much light and too much dark at once)
        val sm = if (sn > 0) sl / sn else 1f   // how light the rest (the person) is, wherever it sits
        return when { (h > 0.12f && c < 0.45f && e - c > 0.12f) || (h > 0.25f && c < 0.5f) || (h > 0.10f && k > 0.35f) || (h > 0.15f && sm < 0.5f) || h > 0.35f -> 1
            (h < 0.02f && k < 0.2f) || (c > 0.6f && h < 0.08f) -> -1; else -> 0 }
    }
    /* what the camera sees, from a tiny copy of the picture (RGBA bytes): dark place, food, faces, white product, or general */
    fun scene(px: ByteArray): String {
        var n = 0; var lum = 0.0; var food = 0; var skin = 0; var white = 0
        var i = 0
        while (i + 3 < px.size) {
            val r = (px[i].toInt() and 255) / 255f; val g = (px[i + 1].toInt() and 255) / 255f; val b = (px[i + 2].toInt() and 255) / 255f; i += 4
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val l = 0.299f * r + 0.587f * g + 0.114f * b; val sat = if (mx > 0f) (mx - mn) / mx else 0f
            n++; lum += l
            var hue = 0f; if (mx > mn) hue = when (mx) { r -> 60f * ((g - b) / (mx - mn)); g -> 60f * ((b - r) / (mx - mn)) + 120f; else -> 60f * ((r - g) / (mx - mn)) + 240f }; if (hue < 0) hue += 360f
            if (sat > 0.5f && l > 0.18f && (hue < 55f || hue > 330f)) food++
            else if (r > 0.37f && g > 0.16f && b > 0.08f && r > g && r > b && r - minOf(g, b) > 0.06f && r - g > 0.05f && sat in 0.15f..0.55f) skin++
            if (l > 0.75f && sat < 0.12f) white++
        }
        if (n == 0) return "supermassive"
        val L = lum / n
        return when { L < 0.25 -> "malam"; food > n * 0.18 -> "sedap"; skin > n * 0.2 -> "wajah"; white > n * 0.4 -> "produk"; else -> "supermassive" }
    }

    /* 3x3 colour part + offset, as a column-major mat4 and a vec4 for the shader */
    fun matrix(f: String): Pair<FloatArray, FloatArray> {
        var m = arrayOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, 0f, 1f))
        var o = floatArrayOf(0f, 0f, 0f)
        Regex("([a-z-]+)\\(([-0-9.]+)\\)").findAll(f).forEach { r ->
            val v = r.groupValues[2].toFloat()
            val (sm, so) = step(r.groupValues[1], v)
            // new = sm * (m*x + o) + so
            val nm = Array(3) { i -> FloatArray(3) { j -> (0..2).sumOf { k -> (sm[i][k] * m[k][j]).toDouble() }.toFloat() } }
            val no = FloatArray(3) { i -> (0..2).sumOf { k -> (sm[i][k] * o[k]).toDouble() }.toFloat() + so[i] }
            m = nm; o = no
        }
        val cm = FloatArray(16); cm[15] = 1f
        for (i in 0..2) for (j in 0..2) cm[j * 4 + i] = m[i][j]
        return Pair(cm, floatArrayOf(o[0], o[1], o[2], 0f))
    }

    private fun step(name: String, v: Float): Pair<Array<FloatArray>, FloatArray> {
        val z = floatArrayOf(0f, 0f, 0f)
        return when (name) {
            "brightness" -> Pair(diag(v), z)
            "red" -> Pair(arrayOf(floatArrayOf(v, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, 0f, 1f)), z)
            "green" -> Pair(arrayOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, v, 0f), floatArrayOf(0f, 0f, 1f)), z)
            "blue" -> Pair(arrayOf(floatArrayOf(1f, 0f, 0f), floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, 0f, v)), z)
            "contrast" -> Pair(diag(v), floatArrayOf(0.5f - 0.5f * v, 0.5f - 0.5f * v, 0.5f - 0.5f * v))
            "saturate" -> Pair(arrayOf(
                floatArrayOf(0.213f + 0.787f * v, 0.715f - 0.715f * v, 0.072f - 0.072f * v),
                floatArrayOf(0.213f - 0.213f * v, 0.715f + 0.285f * v, 0.072f - 0.072f * v),
                floatArrayOf(0.213f - 0.213f * v, 0.715f - 0.715f * v, 0.072f + 0.928f * v)), z)
            "grayscale" -> { val a = 1f - v.coerceIn(0f, 1f); Pair(arrayOf(
                floatArrayOf(0.2126f + 0.7874f * a, 0.7152f - 0.7152f * a, 0.0722f - 0.0722f * a),
                floatArrayOf(0.2126f - 0.2126f * a, 0.7152f + 0.2848f * a, 0.0722f - 0.0722f * a),
                floatArrayOf(0.2126f - 0.2126f * a, 0.7152f - 0.7152f * a, 0.0722f + 0.9278f * a)), z) }
            "sepia" -> { val a = 1f - v.coerceIn(0f, 1f); Pair(arrayOf(
                floatArrayOf(0.393f + 0.607f * a, 0.769f - 0.769f * a, 0.189f - 0.189f * a),
                floatArrayOf(0.349f - 0.349f * a, 0.686f + 0.314f * a, 0.168f - 0.168f * a),
                floatArrayOf(0.272f - 0.272f * a, 0.534f - 0.534f * a, 0.131f + 0.869f * a)), z) }
            "hue-rotate" -> { val r = Math.toRadians(v.toDouble()); val c = cos(r).toFloat(); val s = sin(r).toFloat(); Pair(arrayOf(
                floatArrayOf(0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f),
                floatArrayOf(0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f),
                floatArrayOf(0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f)), z) }
            else -> Pair(diag(1f), z)
        }
    }
    private fun diag(v: Float) = arrayOf(floatArrayOf(v, 0f, 0f), floatArrayOf(0f, v, 0f), floatArrayOf(0f, 0f, v))
}
