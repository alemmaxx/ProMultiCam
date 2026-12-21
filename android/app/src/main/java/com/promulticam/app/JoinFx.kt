package com.promulticam.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/* Extra switch effects for joined (continued) video parts — same as the web (joinfx.js).
   The new picture is already drawn full; the last picture of the earlier part (old) moves over it.
   Top-left coordinates. Only drawn for ~0.5 s at a switch, so the 30fps recording is not affected. */
object JoinFx {
    interface G {
        val W: Float; val H: Float
        fun old(x: Float, y: Float, w: Float, h: Float, a: Float = 1f, gray: Boolean = false)
        fun clip(x: Float, y: Float, w: Float, h: Float)
        fun unclip()
        fun box(color: Int, a: Float, x: Float, y: Float, w: Float, h: Float)
    }

    val STD = listOf("fade", "black", "white", "flash", "slide", "slideup", "zoom", "zoomout", "wipe", "diag", "circle")
    val STY = listOf("whip", "doors", "leak", "bands", "reveal", "tilt", "card", "strips", "grid", "frame", "line", "pip", "curl", "mono", "blur", "shake",
        "mosaic", "glitch", "sweep", "shatter", "curtain", "polaroid", "flip", "mirror", "film", "hbands", "punch", "cube")
    val ALL = STD + STY
    private val MS = mapOf("zoomout" to 420, "diag" to 440, "card" to 620, "strips" to 520, "grid" to 620, "frame" to 560, "line" to 560, "pip" to 600, "curl" to 520,
        "mono" to 640, "blur" to 420, "shake" to 460, "mosaic" to 560, "glitch" to 440, "sweep" to 560, "shatter" to 620, "curtain" to 700, "polaroid" to 680,
        "flip" to 440, "mirror" to 480, "film" to 640, "hbands" to 520, "punch" to 320, "cube" to 500)
    fun has(k: String) = MS.containsKey(k)
    fun ms(k: String): Float = (MS[k] ?: 450).toFloat()

    fun name(k: String): String? = when (k) {
        "zoomout" -> Ui.t("Zoom out", "Zum keluar"); "diag" -> Ui.t("Diagonal", "Serong"); "card" -> Ui.t("Card", "Kad kecil"); "strips" -> Ui.t("4 strips", "4 jalur")
        "grid" -> Ui.t("Collage", "Kolaj"); "frame" -> Ui.t("White frame", "Bingkai putih"); "line" -> Ui.t("Line open", "Garis buka"); "pip" -> Ui.t("Pop corner", "Kotak sudut")
        "curl" -> Ui.t("Page turn", "Selak halaman"); "mono" -> Ui.t("B&W", "Hitam putih"); "blur" -> Ui.t("Zoom blur", "Zum kabur"); "shake" -> Ui.t("Shake", "Gegar")
        "mosaic" -> Ui.t("Mosaic", "Mozek"); "glitch" -> "Glitch"; "sweep" -> Ui.t("Light sweep", "Cahaya lintas"); "shatter" -> Ui.t("Shatter", "Pecah")
        "curtain" -> Ui.t("Curtain", "Tirai"); "polaroid" -> "Polaroid"; "flip" -> Ui.t("Flip", "Terbalik"); "mirror" -> Ui.t("Split", "Belah"); "film" -> Ui.t("Old film", "Filem lama")
        "hbands" -> Ui.t("6 strips", "6 jalur"); "punch" -> Ui.t("Punch", "Zum lompat"); "cube" -> Ui.t("Squeeze", "Himpit"); else -> null }

    private fun q(d: Float) = d.coerceIn(0f, 1f)
    private fun sm(t: Float) = t * t * (3 - 2 * t)
    private fun rnd(i: Int): Float { val x = sin(i * 127.1 + 311.7) * 43758.5453; return (x - floor(x)).toFloat() }
    private const val WHITE = 0xFFFFFFFF.toInt(); private const val BLACK = 0xFF000000.toInt()

    /* returns false when k is not one of these */
    fun draw(k: String, p: Float, g: G): Boolean {
        if (!has(k)) return false
        val W = g.W; val H = g.H; val e = sm(p); val bw = maxOf(3f, minOf(W, H) * 0.018f)
        // the whole earlier picture scaled by s around (px,py), shown only inside rect r
        fun part(rx: Float, ry: Float, rw: Float, rh: Float, px: Float, py: Float, s: Float, dx: Float, dy: Float, a: Float) {
            g.clip(rx * s + px * (1 - s) + dx, ry * s + py * (1 - s) + dy, rw * s, rh * s); g.old(px * (1 - s) + dx, py * (1 - s) + dy, W * s, H * s, a); g.unclip() }
        fun strip(x: Float, y: Float, w: Float, h: Float, ox: Float, oy: Float, a: Float = 1f) { g.clip(x, y, w, h); g.old(ox, oy, W, H, a); g.unclip() }
        when (k) {
            "zoomout" -> { val s = 1 - 0.55f * e; g.old(W * (1 - s) / 2, H * (1 - s) / 2, W * s, H * s, 1 - e) }
            "diag" -> { val n = 40; val rh = H / n; val sk = H * 0.6f; for (i in 0 until n) { val xb = e * (W + sk) - (1 - i.toFloat() / n) * sk; if (xb < W) strip(maxOf(0f, xb), i * rh, W, rh + 1, 0f, 0f) } }
            "card" -> { val a = sm(q(p / 0.55f)); val s = 1 - 0.45f * a; val fy = q((p - 0.55f) / 0.45f).let { it * it } * H * 1.1f
                val w = W * s; val h = H * s; val x = (W - w) / 2; val y = (H - h) / 2 - fy; g.box(WHITE, 1f, x - bw, y - bw, w + bw * 2, h + bw * 2); g.old(x, y, w, h) }
            "strips" -> { val sw = W / 4; for (i in 0..3) { val t = sm(q(p * 1.6f - i * 0.2f)); strip(i * sw, 0f, sw + 1, H, 0f, (if (i % 2 == 1) 1 else -1) * t * H) } }
            "grid" -> { val hw = W / 2; val hh = H / 2; for (j in 0..3) { val cx = (j % 2) * hw; val cy = (j / 2) * hh; val t = sm(q(p * 1.5f - j * 0.12f)); val s = 1 - t
                if (s <= 0.01f) continue; val px = cx + hw / 2; val py = cy + hh / 2; val gp = bw * (1 - s) * 2
                g.box(WHITE, 1f, px + (cx - px) * s - gp, py + (cy - py) * s - gp, hw * s + gp * 2, hh * s + gp * 2); part(cx, cy, hw, hh, px, py, s, 0f, 0f, 1f) } }
            "frame" -> { g.old(0f, 0f, W, H, 1 - e); val s = 0.15f + 1.1f * e; val w = W * s; val h = H * s; val x = (W - w) / 2; val y = (H - h) / 2; val a = 1 - q((p - 0.75f) / 0.25f)
                g.box(WHITE, a, x, y, w, bw); g.box(WHITE, a, x, y + h - bw, w, bw); g.box(WHITE, a, x, y, bw, h); g.box(WHITE, a, x + w - bw, y, bw, h) }
            "line" -> { val lw = W * sm(q(p / 0.35f)); val o = sm(q((p - 0.35f) / 0.65f)) * H / 2
                strip(0f, 0f, W, H / 2 - o, 0f, 0f); strip(0f, H / 2 + o, W, H / 2 - o + 1, 0f, 0f); val a = 1 - q((p - 0.85f) / 0.15f)
                g.box(WHITE, a, (W - lw) / 2, H / 2 - o - bw / 2, lw, bw); if (o > 0) g.box(WHITE, a, (W - lw) / 2, H / 2 + o - bw / 2, lw, bw) }
            "pip" -> { val a = sm(q(p / 0.6f)); val s = 1 - 0.68f * a; val tx = W * 0.95f - W * 0.32f; val ty = H * 0.06f; val w = W * s; val h = H * s
                val z = 1 - sm(q((p - 0.7f) / 0.3f)); val w2 = w * z; val h2 = h * z; val x = tx * a + (w - w2) / 2; val y = ty * a + (h - h2) / 2
                if (z > 0.02f) { g.box(WHITE, 1f, x - bw, y - bw, w2 + bw * 2, h2 + bw * 2); g.old(x, y, w2, h2) } }
            "curl" -> { val w = W * (1 - e); val pg = minOf(W * e * 0.35f, W * 0.18f); g.old(0f, 0f, w, H); g.box(BLACK, 0.25f * e, 0f, 0f, w, H)
                g.box(0xFFE9E4DA.toInt(), 1 - q((p - 0.85f) / 0.15f), w, 0f, pg, H); g.box(BLACK, 0.18f, w, 0f, bw, H) }
            "mono" -> { val fa = if (p < 0.55f) 1f else 1 - sm(q((p - 0.55f) / 0.45f)); g.old(0f, 0f, W, H, fa, gray = true); g.old(0f, 0f, W, H, 1 - q(p / 0.4f)) }
            "blur" -> for (i in 3 downTo 0) { val s = 1 + e * 0.12f * i * 2.2f; g.old(W * (1 - s) / 2, H * (1 - s) / 2, W * s, H * s, (1 - e) * (if (i > 0) 0.33f else 1f)) }
            "shake" -> { val a = (1 - p) * W * 0.045f; val dx = sin(p * 46f) * a; val dy = cos(p * 37f) * a * 0.6f; val s = 1 + 0.2f * e
                g.old(W * (1 - s) / 2 + dx, H * (1 - s) / 2 + dy, W * s, H * s, 1 - sm(q((p - 0.4f) / 0.6f))) }
            "mosaic" -> { val cx = 6; val cy = 10; val tw = W / cx; val th = H / cy; for (j in 0 until cx * cy) { if (rnd(j) < e) continue; strip((j % cx) * tw, (j / cx) * th, tw + 1, th + 1, 0f, 0f) } }
            "glitch" -> { val n = 8; val bh = H / n; val f = floor(p * 14).toInt(); val amp = (1 - p) * W * 0.09f; val fa = 1 - sm(q((p - 0.55f) / 0.45f))
                for (i in 0 until n) { val dx = (rnd(f * 13 + i) - 0.5f) * 2 * amp; strip(0f, i * bh, W, bh + 1, dx, 0f, fa) }
                if (f % 2 == 0) g.box(if (f % 4 != 0) 0xFFFF2D55.toInt() else 0xFF00E5FF.toInt(), 0.22f * fa, 0f, 0f, W, H) }
            "sweep" -> { g.old(0f, 0f, W, H, 1 - e); val bx = -W * 0.5f + p * W * 1.6f; val a = 1 - abs(2 * p - 1)
                g.box(0xFFFFF1D6.toInt(), 0.55f * a, bx, 0f, W * 0.32f, H); g.box(0xFFFFD28A.toInt(), 0.35f * a, bx - W * 0.12f, 0f, W * 0.12f, H); g.box(0xFFFFD28A.toInt(), 0.35f * a, bx + W * 0.32f, 0f, W * 0.12f, H) }
            "shatter" -> { val tw = W / 3; val th = H / 3; for (j in 0..8) { val ix = j % 3; val iy = j / 3; val t = sm(q(p * 1.4f - rnd(j) * 0.4f)); if (t >= 1f) continue
                val s = 1 - t * 0.8f; val cx = ix * tw + tw / 2; val cy = iy * th + th / 2; val dx = (cx - W / 2) * t * 1.6f; val dy = (cy - H / 2) * t * 1.6f + t * t * H * 0.3f
                g.box(WHITE, 1 - t, cx - tw * s / 2 + dx - bw / 2, cy - th * s / 2 + dy - bw / 2, tw * s + bw, th * s + bw); part(ix * tw, iy * th, tw, th, cx, cy, s, dx, dy, 1 - t * t) } }
            "curtain" -> { val c = 0xFF111111.toInt(); if (p < 0.5f) { g.old(0f, 0f, W, H); val d = sm(p * 2) * W / 2; g.box(c, 1f, 0f, 0f, d, H); g.box(c, 1f, W - d, 0f, d, H) }
                else { val d = sm((1 - p) * 2) * W / 2; g.box(c, 1f, 0f, 0f, d, H); g.box(c, 1f, W - d, 0f, d, H) } }
            "polaroid" -> { val a = sm(q(p / 0.45f)); val s = 1 - 0.4f * a; val fy = q((p - 0.45f) / 0.55f).let { it * it } * H * 1.2f; val w = W * s; val h = H * s
                val x = (W - w) / 2; val y = (H - h) / 2 - h * 0.05f * a + fy; val m = bw * 2 * a; g.box(0xFFFBFAF6.toInt(), 1f, x - m, y - m, w + m * 2, h + m * (if (a > 0) 5 else 2)); g.old(x, y, w, h) }
            "flip" -> { val w = W * (1 - e); g.old((W - w) / 2, 0f, w, H); g.box(BLACK, 0.5f * e, (W - w) / 2, 0f, w, H) }
            "mirror" -> { val o = e * H / 2; strip(0f, 0f, W, H / 2 - o, 0f, -o); strip(0f, H / 2 + o, W, H / 2 - o + 1, 0f, o) }
            "film" -> { val f = floor(p * 20).toInt(); val fa = 1 - sm(q((p - 0.45f) / 0.55f)); val fl = rnd(f) * 0.25f
                g.old(0f, 0f, W, H, fa, gray = true); g.box(0xFFC8A070.toInt(), 0.25f * fa, 0f, 0f, W, H); g.box(WHITE, fl * fa, 0f, 0f, W, H)
                val bb = H * 0.08f * sin(PI.toFloat() * p); g.box(BLACK, 1f, 0f, 0f, W, bb); g.box(BLACK, 1f, 0f, H - bb, W, bb)
                for (i in 0..2) g.box(BLACK, 0.35f * fa, rnd(f * 7 + i) * W, 0f, 2f, H) }
            "hbands" -> { val bh = H / 6; for (i in 0..5) { val t = sm(q(p * 1.7f - i * 0.12f)); strip(0f, i * bh, W, bh + 1, (if (i % 2 == 1) 1 else -1) * t * W, 0f) } }
            "punch" -> { val s = 1 + 1.4f * p * p; g.old(W * (1 - s) / 2, H * (1 - s) / 2, W * s, H * s, if (p < 0.7f) 1f else 1 - (p - 0.7f) / 0.3f) }
            "cube" -> { val w = W * (1 - e); g.old(0f, 0f, w, H); g.box(BLACK, 0.55f * e, 0f, 0f, w, H) }
        }
        g.unclip(); return true
    }
}
