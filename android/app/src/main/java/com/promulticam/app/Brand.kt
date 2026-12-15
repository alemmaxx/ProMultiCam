package com.promulticam.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File

/* The brand drawn into the video: logo top-right, title / price / contact bottom-left (like the web Standard style) */
class Brand(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("pmc", Context.MODE_PRIVATE)
    var on: Boolean get() = sp.getBoolean("brand", true); set(v) { sp.edit().putBoolean("brand", v).apply() }
    // 1080p by default for Pro (sharper logo and picture)
    var hd: Boolean get() = sp.getBoolean("hd", Auth.isPro); set(v) { sp.edit().putBoolean("hd", v).apply() }
    var title: String get() = sp.getString("title", "") ?: ""; set(v) { sp.edit().putString("title", v).apply() }
    var price: String get() = sp.getString("price", "") ?: ""; set(v) { sp.edit().putString("price", v).apply() }
    var phone: String get() = sp.getString("phone", "") ?: ""; set(v) { sp.edit().putString("phone", v).apply() }

    val logoFile: File get() = File(ctx.filesDir, "logo.png")
    private val origFile: File get() = File(ctx.filesDir, "logo_orig.png")
    var removeBg: Boolean get() = sp.getBoolean("logoBg", true); set(v) { sp.edit().putBoolean("logoBg", v).apply(); process() }

    /* a new logo: keep the original, then (if chosen) make its plain background see-through */
    fun useLogo(src: Bitmap) {
        val k = minOf(1f, 600f / maxOf(src.width, src.height))
        val b = if (k < 1f) Bitmap.createScaledBitmap(src, (src.width * k).toInt(), (src.height * k).toInt(), true) else src
        origFile.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        process()
    }
    fun clearLogo() { logoFile.delete(); origFile.delete(); refresh() }
    private fun process() {
        val o = (if (origFile.exists()) BitmapFactory.decodeFile(origFile.absolutePath) else null) ?: run { refresh(); return }
        val b = if (removeBg) cutBg(o) else o
        logoFile.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        refresh()
    }
    /* flood-fill from the edges: pixels close to the corner colour become transparent */
    private fun cutBg(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height; val px = IntArray(w * h); src.copy(Bitmap.Config.ARGB_8888, false).getPixels(px, 0, w, 0, 0, w, h)
        val corners = intArrayOf(px[0], px[w - 1], px[(h - 1) * w], px[h * w - 1])
        if (corners.all { Color.alpha(it) < 20 }) return src            // already transparent
        val bg = corners[0]
        fun near(c: Int) = Color.alpha(c) < 20 || (Math.abs(Color.red(c) - Color.red(bg)) + Math.abs(Color.green(c) - Color.green(bg)) + Math.abs(Color.blue(c) - Color.blue(bg))) < 90
        val seen = BooleanArray(w * h); val q = IntArray(w * h); var head = 0; var tail = 0
        fun push(i: Int) { if (!seen[i] && near(px[i])) { seen[i] = true; q[tail++] = i } }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (head < tail) { val i = q[head++]; val x = i % w; val y = i / w
            if (x > 0) push(i - 1); if (x < w - 1) push(i + 1); if (y > 0) push(i - w); if (y < h - 1) push(i + w) }
        for (i in 0 until w * h) if (seen[i]) px[i] = 0
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
    @Volatile var logo: Bitmap? = null
    fun loadLogo() { logo = if (logoFile.exists()) BitmapFactory.decodeFile(logoFile.absolutePath) else null }

    private val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; setShadowLayer(6f, 0f, 2f, 0xAA000000.toInt()) }
    private val pPrice = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A1405.toInt(); typeface = Typeface.DEFAULT_BOLD }
    private val pPill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Ui.GOLD }
    private val pPhone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; setShadowLayer(5f, 0f, 2f, 0xAA000000.toInt()) }
    private val pBmp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    // cached copies so each frame only draws, never reads settings
    @Volatile var cTitle = ""; @Volatile var cPrice = ""; @Volatile var cPhone = ""
    fun refresh() { refreshText(); loadLogo() }
    fun refreshText() { cTitle = title; cPrice = price; cPhone = phone }

    /* the brand as a picture (transparent around it) */
    fun render(W: Int, H: Int, look: Looks.Look? = null): Bitmap? {
        val vig = look?.vig ?: 0f; val bars = look?.bars == true
        val stamp = look?.stamp == true
        if (!on && vig <= 0f && !bars && !stamp && Auth.isPro) return null
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        if (vig > 0f) {
            val p = Paint(); p.shader = android.graphics.RadialGradient(W / 2f, H / 2f, maxOf(W, H) * 0.7f,
                intArrayOf(0, 0, android.graphics.Color.argb((vig * 255).toInt(), 0, 0, 0)), floatArrayOf(0f, 0.5f, 1f), android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        }
        this.bars = bars
        if (bars) { val p = Paint(); p.color = android.graphics.Color.BLACK; val bh = H * 0.08f; c.drawRect(0f, 0f, W.toFloat(), bh, p); c.drawRect(0f, H - bh, W.toFloat(), H.toFloat(), p) }
        if (on || !Auth.isPro) draw(c, W, H)
        if (stamp) {   // orange date, like an old pocket camera
            val d = java.util.Calendar.getInstance(); fun p2(n: Int) = String.format(java.util.Locale.US, "%02d", n)
            val fs = Math.round(minOf(W, H) / 20f).toFloat()
            val p = Paint(Paint.ANTI_ALIAS_FLAG); p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            p.textSize = fs; p.textAlign = Paint.Align.RIGHT; p.color = 0xFFFFB347.toInt(); p.setShadowLayer(fs * 0.12f, 0f, 0f, 0x88000000.toInt())
            c.drawText("${p2(d.get(java.util.Calendar.DAY_OF_MONTH))} ${p2(d.get(java.util.Calendar.MONTH) + 1)} '${p2(d.get(java.util.Calendar.YEAR) % 100)}", W - fs, H - fs * 1.4f - (if (bars) H * 0.08f else 0f), p)
        }
        return b
    }

    /* title card / closing card: dark background, logo, big title, price and contact */
    fun card(W: Int, H: Int, closing: Boolean, closingText: String): Bitmap {
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(0xF00E0E0F.toInt())
        val m = minOf(W, H).toFloat()
        logo?.let { l -> val s = m * 0.34f; val k = s / maxOf(l.width, l.height); val w = l.width * k; val h = l.height * k
            c.drawBitmap(l, null, RectF((W - w) / 2, H * 0.28f - h / 2, (W + w) / 2, H * 0.28f + h / 2), pBmp) }
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; textSize = m * 0.08f }
        val ps = Paint(pt).apply { color = Ui.GOLD; textSize = m * 0.05f }
        val big = if (closing) closingText.ifEmpty { cTitle } else cTitle
        if (big.isNotEmpty()) c.drawText(big, W / 2f, H * 0.5f, pt)
        if (!closing && closingText.isNotEmpty()) c.drawText(closingText, W / 2f, H * 0.56f, Paint(ps).apply { color = Color.WHITE; textSize = m * 0.045f })
        if (cPrice.isNotEmpty()) c.drawText(cPrice, W / 2f, H * (if (!closing && closingText.isNotEmpty()) 0.63f else 0.58f), ps)
        if (closing && cPhone.isNotEmpty()) c.drawText(cPhone, W / 2f, H * 0.65f, Paint(pt).apply { textSize = m * 0.05f })
        return b
    }

    var style: String get() = sp.getString("ovStyle", "card") ?: "card"; set(v) { sp.edit().putString("ovStyle", v).apply() }
    var col: String get() = sp.getString("ovColor", "gold") ?: "gold"; set(v) { sp.edit().putString("ovColor", v).apply() }
    var font: String get() = sp.getString("ovFont", "") ?: ""; set(v) { sp.edit().putString("ovFont", v).apply() }
    var logoPos: String get() = sp.getString("logoPos", "tr") ?: "tr"; set(v) { sp.edit().putString("logoPos", v).apply() }
    var shop: String get() = sp.getString("shop", "") ?: ""; set(v) { sp.edit().putString("shop", v).apply() }
    var desc: String get() = sp.getString("desc", "") ?: ""; set(v) { sp.edit().putString("desc", v).apply() }
    var menu: String get() = sp.getString("menu", "") ?: ""; set(v) { sp.edit().putString("menu", v).apply() }
    var loc: String get() = sp.getString("loc", "") ?: ""; set(v) { sp.edit().putString("loc", v).apply() }
    var hrs: String get() = sp.getString("hrs", "") ?: ""; set(v) { sp.edit().putString("hrs", v).apply() }
    var tags: String get() = sp.getString("tags", "") ?: ""; set(v) { sp.edit().putString("tags", v).apply() }
    @Volatile var speaker = ""; @Volatile var gps = ""   // 📍 area, town (location sharing on)
    /* parts hidden right now (off, or outside their time) */
    @Volatile var hidden: Set<String> = emptySet()
    @Volatile var bars = false

    /* draw upright into a W x H area: the same designs as the web */
    fun draw(c: Canvas, W: Int, H: Int) {
        val f = font.ifEmpty { Overlay.DEF_FONT[style] ?: "bricolage" }
        val h = hidden; FreeText.hideLines = "title" in h; FreeText.hideBox = "price" in h
        Overlay.draw(c, Overlay.In(ctx, W, H, Auth.isPro, bars, style, col, f, logoPos, if ("title" in h) "" else cTitle, if ("price" in h) "" else cPrice, if ("phone" in h) "" else cPhone, shop, desc, menu, speaker, if ("logo" in h) null else logo, loc, hrs, tags, gps))
    }
}
