package com.promulticam.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/* The brand designs of the web app, drawn the same way: 10 styles x 4 colours x 10 fonts, logo position */
object Overlay {
    val STYLES = listOf("card", "band", "promo", "menu", "flash", "minimal", "polaroid", "gold", "panel", "speaker", "stall", "shop", "deliver", "free")
    val STYLE_NAMES = mapOf(
        "card" to Pair("Standard", "Standard"), "band" to Pair("Lower band", "Jalur bawah"), "promo" to Pair("Promo sticker", "Pelekat promo"),
        "menu" to Pair("Menu board", "Papan menu"), "flash" to Pair("Flash sale", "Jualan kilat"), "minimal" to Pair("Minimal", "Minimal"),
        "polaroid" to Pair("Polaroid frame", "Bingkai polaroid"), "gold" to Pair("Premium frame", "Bingkai premium"), "panel" to Pair("Product panel", "Panel produk"),
        "speaker" to Pair("Name by angle", "Nama ikut sudut"), "stall" to Pair("Roadside stall", "Gerai tepi jalan"), "shop" to Pair("Shop sign", "Papan kedai"), "deliver" to Pair("Delivery", "Penghantaran"), "free" to Pair("Free text", "Teks bebas"))
    val STYLE_DESC = mapOf(
        "card" to Pair("Title, price, contact", "Tajuk, harga, nombor"), "band" to Pair("News-style strip", "Gaya berita"), "promo" to Pair("Big round price", "Harga bulat besar"),
        "menu" to Pair("2 to 4 items with prices", "2 hingga 4 item berharga"), "flash" to Pair("Banner and order button", "Sepanduk dan butang tempah"),
        "minimal" to Pair("Small logo only", "Logo kecil sahaja"), "polaroid" to Pair("White frame, name below", "Bingkai putih, nama di bawah"),
        "gold" to Pair("Colour border, shop name on top", "Garis warna, nama kedai atas"), "panel" to Pair("Video plus info panel", "Video dan panel maklumat"),
        "speaker" to Pair("Podcasts and talks", "Podcast dan ceramah"), "stall" to Pair("📍 Place, hours, price", "📍 Lokasi, waktu, harga"), "shop" to Pair("Shop name, 📍 🕒 📞", "Nama kedai, 📍 🕒 📞"), "deliver" to Pair("Badges and order", "Lencana dan tempah"), "free" to Pair("6 lines + box, drag anywhere", "6 baris + kotak, tarik ke mana-mana"))
    class Col(val c: Int, val ink: Int)
    val COLORS = linkedMapOf("gold" to Col(0xFFD9B44A.toInt(), 0xFF1B1503.toInt()), "red" to Col(0xFFD6453A.toInt(), Color.WHITE),
        "green" to Col(0xFF2F9E5B.toInt(), Color.WHITE), "white" to Col(Color.WHITE, 0xFF111111.toInt()))
    class Font(val file: String, val w: Int, val caps: Boolean = false, val script: Boolean = false, val en: String, val ms: String)
    val FONTS = linkedMapOf(
        "bricolage" to Font("bricolage.ttf", 800, en = "Bricolage — modern", ms = "Bricolage — moden"),
        "poppins" to Font("poppins.ttf", 700, en = "Poppins — clean", ms = "Poppins — bersih"),
        "montserrat" to Font("montserrat.ttf", 800, en = "Montserrat — bold", ms = "Montserrat — tegas"),
        "bebas" to Font("bebas.ttf", 400, caps = true, en = "Bebas — cinematic", ms = "Bebas — sinematik"),
        "anton" to Font("anton.ttf", 400, en = "Anton — promo", ms = "Anton — promo"),
        "playfair" to Font("playfair.ttf", 700, en = "Playfair — elegant", ms = "Playfair — elegan"),
        "lobster" to Font("lobster.ttf", 400, script = true, en = "Lobster — casual", ms = "Lobster — santai"),
        "pacifico" to Font("pacifico.ttf", 400, script = true, en = "Pacifico — cute", ms = "Pacifico — comel"),
        "dancing" to Font("dancing.ttf", 700, script = true, en = "Dancing Script — handwritten", ms = "Dancing Script — tulisan tangan"),
        "marker" to Font("marker.ttf", 400, script = true, en = "Marker — chalkboard", ms = "Marker — papan tulis"))
    val DEF_FONT = mapOf("free" to "anton", "card" to "bricolage", "band" to "poppins", "promo" to "anton", "menu" to "montserrat", "flash" to "anton", "minimal" to "poppins",
        "polaroid" to "pacifico", "gold" to "playfair", "panel" to "poppins", "speaker" to "montserrat", "stall" to "anton", "shop" to "bebas", "deliver" to "montserrat")
    val POS = listOf("tr" to Pair("Top right", "Atas kanan"), "tl" to Pair("Top left", "Atas kiri"), "br" to Pair("Bottom right", "Bawah kanan"), "bl" to Pair("Bottom left", "Bawah kiri"))

    private val faces = HashMap<String, Typeface>()
    fun face(c: Context, key: String, weight: Int? = null): Typeface {
        val f = FONTS[key] ?: FONTS["bricolage"]!!; val w = weight ?: f.w; val k = "$key/$w"
        return faces.getOrPut(k) {
            try { Typeface.Builder(c.assets, "fonts/" + f.file).setFontVariationSettings("'wght' $w").setWeight(w).build() ?: Typeface.DEFAULT_BOLD }
            catch (e: Exception) { if (w >= 600) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
        }
    }

    /* everything the drawing needs */
    class In(val ctx: Context, val W: Int, val H: Int, val pro: Boolean, val bars: Boolean, val style: String, val col: String, val font: String, val logoPos: String,
             val title: String, val price: String, val phone: String, val shop: String, val desc: String, val menu: String, val speaker: String, val logo: Bitmap?,
             val loc: String = "", val hrs: String = "", val tags: String = "", val gps: String = "")

    /* the part of the picture the video uses (polaroid and panel make it smaller); top-left based */
    fun videoRect(st: String, W: Int, H: Int): FloatArray? {
        val P = H > W
        return when (st) {
            "polaroid" -> if (P) floatArrayOf(W * .07f, H * .045f, W * .86f, H * .74f, 1f) else floatArrayOf(W * .04f, H * .06f, W * .92f, H * .72f, 1f)
            "panel" -> if (P) floatArrayOf(0f, 0f, W.toFloat(), H * .68f, 2f) else floatArrayOf(0f, 0f, W * .64f, H.toFloat(), 2f)
            else -> null
        }
    }
    fun bgColor(kind: Float) = if (kind == 1f) 0xFFF4EFE6.toInt() else 0xFF0E0E0F.toInt()

    private lateinit var g: Canvas
    private lateinit var i: In
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun ft(px: Float) { val f = FONTS[i.font]!!; p.typeface = face(i.ctx, i.font); p.textSize = px }
    private fun fi(px: Float, w: Int? = null) { val f = FONTS[i.font]!!; val key = if (f.script) "poppins" else i.font; p.typeface = face(i.ctx, key, w ?: FONTS[key]!!.w); p.textSize = px }
    private fun cap(x: String) = if (FONTS[i.font]?.caps == true) x.uppercase() else x
    /* long words: the letters get smaller until the whole line fits (only cut with … if it is extremely long) */
    private fun fit(t0: String, maxW: Float): String {
        val t = t0.replace(Regex("\\s*\n\\s*"), "  ·  "); if (p.measureText(t) <= maxW) return t
        val sz = p.textSize; var z = sz; while (z > sz * 0.45f && p.measureText(t) > maxW) { z *= 0.94f; p.textSize = z }
        if (p.measureText(t) <= maxW) return t
        var r = t; while (r.length > 1 && p.measureText("$r…") > maxW) r = r.dropLast(1); return "$r…" }
    private var Wg = 0f; private var Hg = 0f; private var barG = 0f; private var Sg = 0f
    /* the logo where the person chose (top/bottom, left/right), inside an area of the picture */
    private fun placeLogo(box: Float, alpha: Float = 1f, ax: Float = 0f, ay: Float = barG, aw: Float = Wg, ah: Float = Hg - 2 * barG) {
        if (!logoOk()) return; val pos = i.logoPos; val mm = Sg * 0.04f
        val x = if (pos.getOrNull(1) == 'l') ax + mm else ax + aw - mm - box
        val y = if (pos.getOrNull(0) == 't') ay + mm else ay + ah - mm - box
        logoAt(x, y, box, alpha)
    }
    private fun wrap(txt0: String, maxW: Float, max: Int): List<String> {
        // lines typed by the person (Enter) are kept; each is wrapped if too long
        val paras = txt0.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (paras.size > 1) { val all = ArrayList<String>(); for (pa in paras) all.addAll(wrap(pa, maxW, max)); return all.take(max) }
        val txt = paras.firstOrNull() ?: ""
        val words = txt.split(Regex("\\s+")).filter { it.isNotEmpty() }; val out = ArrayList<String>(); var cur = ""
        var idx = 0
        while (idx < words.size) { val w = words[idx]; val test = if (cur.isEmpty()) w else "$cur $w"
            if (p.measureText(test) <= maxW || cur.isEmpty()) { cur = test; idx++; continue }
            out.add(cur); cur = w; if (out.size == max - 1) { cur = words.drop(idx).joinToString(" "); break }; idx++ }
        if (cur.isNotEmpty()) out.add(cur)
        return out.mapIndexed { k, l -> if (k == out.size - 1) fit(l, maxW) else l }.take(max)
    }
    private fun text(t: String, x: Float, y: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) { p.color = color; p.textAlign = align; g.drawText(t, x, y, p) }
    private fun shadow(S: Float, on: Boolean) { if (on) p.setShadowLayer(S * 0.018f, 0f, S * 0.003f, 0xBF000000.toInt()) else p.clearShadowLayer() }
    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int, stroke: Float = 0f) {
        fill.color = color; fill.style = if (stroke > 0) Paint.Style.STROKE else Paint.Style.FILL; fill.strokeWidth = stroke
        g.drawRoundRect(RectF(x, y, x + w, y + h), r, r, fill)
    }
    private fun rect(x: Float, y: Float, w: Float, h: Float, color: Int) { fill.style = Paint.Style.FILL; fill.color = color; g.drawRect(x, y, x + w, y + h, fill) }
    private fun logoOk() = i.pro && i.logo != null
    private fun logoAt(x: Float, y: Float, box: Float, alpha: Float = 1f): Float {
        val l = i.logo ?: return 0f; if (!i.pro) return 0f
        val ar = l.width.toFloat() / l.height; var lw = box; var lh = box / ar; if (lh > box) { lh = box; lw = box * ar }
        val pa = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG); pa.alpha = (alpha * 255).toInt()
        // shrink the logo in small steps to its exact size, then place it on whole pixels: thin letters stay sharp
        val tw = Math.round(lw).coerceAtLeast(1); val th = Math.round(lh).coerceAtLeast(1)
        lgX = x + (box - lw) / 2; lgY = y + (box - lh) / 2; lgW = lw; lgH = lh
        g.drawBitmap(sharp(l, tw, th), Math.round(x + (box - lw) / 2).toFloat(), Math.round(y + (box - lh) / 2).toFloat(), pa); return box
    }
    private var sk: Bitmap? = null; private var sw = 0; private var sh = 0; private var sb: Bitmap? = null
    @Synchronized fun sharp(l: Bitmap, w: Int, h: Int): Bitmap {
        if (sk === l && sw == w && sh == h) sb?.let { return it }
        var b = l
        while (b.width >= w * 2 && b.height >= h * 2) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
        if (b.width != w || b.height != h) b = Bitmap.createScaledBitmap(b, w, h, true)
        sk = l; sw = w; sh = h; sb = b; return b
    }
    fun phoneLine(ph: String): String { val s = ph.trim(); return if (Regex("^[+\\d][\\d\\s\\-()+.]{5,}$").matches(s) && s.count { it.isDigit() } >= 7) Ui.t("Order: $s", "Tempah: $s") else s }
    private fun menuItems(): List<Pair<String, String>> = i.menu.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(4).map { l ->
        val m = Regex("^(.*?)\\s*[-–:|]\\s*((?:RM)?\\s*[\\d.,]+.*)$", RegexOption.IGNORE_CASE).find(l); if (m != null) Pair(m.groupValues[1], m.groupValues[2]) else Pair(l, "") }

    /* where the logo landed (for the 📍 place tag: under a top logo, over a bottom logo, same side) */
    private var lgX = 0f; private var lgY = 0f; private var lgW = 0f; private var lgH = 0f
    fun draw(c: Canvas, inp: In) { lgW = 0f; draw0(c, inp); gpsTag() }
    private fun gpsTag() {
        val txt = i.gps.trim(); if (txt.isEmpty()) return
        val W = i.W.toFloat(); val H = i.H.toFloat(); val S = minOf(W, H); val m = Math.round(S * 0.045f).toFloat(); val barH = if (i.bars) Math.round(H * 0.08f).toFloat() else 0f
        val fs = Math.round(S / 30).toFloat(); p.typeface = face(i.ctx, "bricolage", 700); p.textSize = fs; p.clearShadowLayer()
        val label = "📍 $txt"; val tw = minOf(p.measureText(label), W * 0.6f); val pd = fs * 0.55f; val bw = tw + pd * 2; val bh = fs * 1.6f
        val pos = i.logoPos; val right = pos.getOrNull(1) != 'l'; val top = pos.getOrNull(0) != 'b'
        val x = if (lgW > 0f) (if (right) lgX + lgW - bw else lgX) else (if (right) W - m - bw else m)
        val y = if (lgW > 0f) (if (top) lgY + lgH + fs * 0.4f else lgY - fs * 0.4f - bh) else (if (top) m + barH else H - barH - m - bh)
        rr(x, y, bw, bh, bh / 2, 0x99090909.toInt()); text(fit(label, tw), x + pd, y + bh * 0.7f, Color.WHITE)
    }
    private fun draw0(c: Canvas, inp: In) {
        g = c; i = inp
        val W = i.W.toFloat(); val H = i.H.toFloat(); val S = minOf(W, H); val m = Math.round(S * 0.045f).toFloat(); val barH = if (i.bars) Math.round(H * 0.08f).toFloat() else 0f
        val P = H > W; val PRO = i.pro; Wg = W; Hg = H; barG = barH; Sg = S
        val title = i.title.trim(); val price = if (PRO) i.price.trim() else ""; val phone = if (PRO) i.phone.trim() else ""
        val shop = if (PRO) i.shop.trim() else ""; val desc = if (PRO) i.desc.trim() else ""
        val st = if (PRO && i.style in STYLES) i.style else "card"; val C = COLORS[if (PRO) i.col else "gold"] ?: COLORS["gold"]!!
        val info = listOf(price, if (phone.isNotEmpty()) phoneLine(phone) else "").filter { it.isNotEmpty() }.joinToString("  ·  ")
        p.clearShadowLayer()
        if (!PRO) watermark(W, H, S, m, barH)
        val low = H - barH - m
        when (st) {
            "band" -> {
                val bh = Math.round(S * 0.17f).toFloat(); val y = low - bh
                fill.shader = android.graphics.LinearGradient(0f, y, 0f, y + bh, 0xF2141210.toInt(), 0xE6070707.toInt(), android.graphics.Shader.TileMode.CLAMP); fill.style = Paint.Style.FILL; g.drawRect(0f, y, W, y + bh, fill); fill.shader = null
                rect(0f, y, W, maxOf(3f, S * 0.008f), C.c)
                placeLogo(Math.round(S * 0.15f).toFloat(), 1f, 0f, barH, W, y - barH)
                val x = m
                val mw = W - x - m; ft(bh * 0.32f); text(fit(cap(title.ifEmpty { shop }), mw), x, y + bh * 0.48f, Color.WHITE)
                fi(bh * 0.22f); text(fit(info, mw), x, y + bh * 0.8f, C.c)
            }
            "promo" -> {
                placeLogo(Math.round(S * 0.18f).toFloat(), 1f, 0f, barH, W, low - S * 0.16f - barH)
                if (price.isNotEmpty()) { val r = Math.round(S * 0.14f).toFloat(); val cx = W - m - r; val cy = m + barH + r
                    g.save(); g.translate(cx, cy); g.rotate(Math.toDegrees(-0.17).toFloat()); fill.style = Paint.Style.FILL; fill.color = C.c; g.drawCircle(0f, 0f, r, fill)
                    fi(r * 0.26f, 800); text(Ui.t("PROMO", "PROMO"), 0f, -r * 0.28f, C.ink, Paint.Align.CENTER); ft(r * 0.5f); text(fit(cap(price), r * 1.7f), 0f, r * 0.32f, C.ink, Paint.Align.CENTER); g.restore() }
                shadow(S, true); ft(S / 12); text(fit(cap(title), W - m * 2), m, low - (if (phone.isNotEmpty()) S * 0.08f else 0f), Color.WHITE)
                if (phone.isNotEmpty()) { fi(S / 24); text(fit(phoneLine(phone), W - m * 2), m, low, Color.WHITE) }; shadow(S, false)
            }
            "menu" -> {
                var items = menuItems(); if (items.isEmpty() && (title.isNotEmpty() || price.isNotEmpty())) items = listOf(Pair(title, price))
                val fs = Math.round(S / 24).toFloat(); val pad = Math.round(fs * 0.8f).toFloat(); val rowH = fs * 1.55f; val w = W - m * 2
                val h = pad * 2 + fs * 1.4f + items.size * rowH + (if (phone.isNotEmpty()) fs * 1.4f else 0f); val y = low - h
                placeLogo(Math.round(S * 0.18f).toFloat(), 1f, 0f, barH, W, y - barH)
                rr(m, y, w, h, fs * 0.6f, 0xE00E0E0F.toInt()); rr(m, y, w, h, fs * 0.6f, C.c, maxOf(2f, S * 0.004f))
                var cy = y + pad + fs; ft(fs * 1.05f); text(fit(cap(shop.ifEmpty { Ui.t("TODAY'S MENU", "MENU HARI INI") }), w - pad * 2), m + pad, cy, C.c); cy += fs * 1.4f
                for ((n, pr) in items) { fi(fs, 600); text(fit(n, w * 0.62f), m + pad, cy, Color.WHITE); fi(fs, 800); text(pr, m + w - pad, cy, C.c, Paint.Align.RIGHT); cy += rowH }
                if (phone.isNotEmpty()) { fi(fs * 0.85f, 600); text(fit(phoneLine(phone), w - pad * 2), m + pad, cy, 0xFFC8C4BB.toInt()) }
            }
            "flash" -> {
                val bh = Math.round(S * 0.11f).toFloat(); rect(0f, barH, W, bh, C.c); ft(bh * 0.5f)
                text(fit(cap(Ui.t("TODAY'S SALE", "JUALAN HARI INI") + if (price.isNotEmpty()) "  ·  $price" else ""), W - m * 2), W / 2, barH + bh * 0.68f, C.ink, Paint.Align.CENTER)
                fi(S / 30, 700); val tg = Ui.t("Limited stock", "Stok terhad"); val tw = p.measureText(tg) + S * 0.04f
                rr(W - m - tw, barH + bh + m * 0.5f, tw, S * 0.06f, S * 0.015f, 0xD90E0E0F.toInt()); text(tg, W - m - tw / 2, barH + bh + m * 0.5f + S * 0.042f, if (C.c == Color.WHITE) Ui.GOLD else C.c, Paint.Align.CENTER)
                val ch = Math.round(S * 0.12f).toFloat(); val cy = low - ch
                placeLogo(Math.round(S * 0.15f).toFloat(), 1f, 0f, barH + bh + S * 0.08f, W, cy - S * 0.12f - (barH + bh + S * 0.08f))
                rr(m, cy, W - m * 2, ch, ch * 0.25f, C.c)
                fi(ch * 0.36f, 800); text(fit(if (phone.isNotEmpty()) phoneLine(phone) else title, W - m * 4), W / 2, cy + ch * 0.63f, C.ink, Paint.Align.CENTER)
                if (title.isNotEmpty() && phone.isNotEmpty()) { shadow(S, true); ft(S / 13); text(fit(cap(title), W - m * 2), W / 2, cy - S * 0.04f, Color.WHITE, Paint.Align.CENTER); shadow(S, false) }
            }
            "stall" -> {
                val loc = i.loc.trim(); val hrs = i.hrs.trim()
                placeLogo(Math.round(S * 0.16f).toFloat(), 1f, 0f, barH, W, low - S * 0.34f - barH)
                if (price.isNotEmpty()) { val r = Math.round(S * 0.12f).toFloat(); val cx = W - m - r; val cy = m + barH + r
                    fill.style = Paint.Style.FILL; fill.color = C.c; g.drawCircle(cx, cy, r, fill); fill.color = C.ink; fill.style = Paint.Style.STROKE; fill.strokeWidth = maxOf(2f, S * 0.004f); g.drawCircle(cx, cy, r * 0.86f, fill)
                    ft(r * 0.46f); text(fit(cap(price), r * 1.6f), cx, cy + r * 0.16f, C.ink, Paint.Align.CENTER) }
                var y = low
                val pill = { t: String, col: Int, ink: Int -> fi(S / 26, 700); val tw = minOf(p.measureText(t), W - m * 2 - S * 0.05f); val ph = S * 0.065f
                    rr(m, y - ph, tw + S * 0.05f, ph, ph / 2, col); text(fit(t, W - m * 2 - S * 0.05f), m + S * 0.025f, y - ph * 0.3f, ink); y -= ph + S * 0.018f }
                if (phone.isNotEmpty()) pill("📞 " + phone, 0xE60E0E0F.toInt(), Color.WHITE)
                if (hrs.isNotEmpty()) pill("🕒 " + hrs, 0xE60E0E0F.toInt(), Color.WHITE)
                if (loc.isNotEmpty()) pill("📍 " + loc, C.c, C.ink)
                val t0 = title.ifEmpty { shop }; if (t0.isNotEmpty()) { shadow(S, true); ft(S / 11); text(fit(cap(t0), W - m * 2), m, y - S * 0.01f, Color.WHITE); shadow(S, false) }
            }
            "shop" -> {
                val loc = i.loc.trim(); val hrs = i.hrs.trim()
                val sh = Math.round(S * 0.14f).toFloat(); val sy = barH + m * 0.6f; val sw = W - m * 2
                rr(m, sy, sw, sh, sh * 0.18f, C.c); rr(m + S * 0.012f, sy + S * 0.012f, sw - S * 0.024f, sh - S * 0.024f, sh * 0.14f, C.ink, maxOf(2f, S * 0.004f))
                val lb = if (logoOk()) sh * 0.7f else 0f; if (lb > 0) logoAt(m + sh * 0.15f, sy + sh * 0.15f, lb)
                ft(sh * 0.46f); text(fit(cap(shop.ifEmpty { title }), sw - lb - sh * 0.5f), m + lb + (sw - lb) / 2, sy + sh * 0.64f, C.ink, Paint.Align.CENTER)
                fi(S / 30, 800); val bt = Ui.t("OPEN", "BUKA"); val bw = p.measureText(bt) + S * 0.05f
                rr(W - m - bw, sy + sh + S * 0.02f, bw, S * 0.06f, S * 0.03f, 0xFF2F9E5B.toInt()); text(bt, W - m - bw / 2, sy + sh + S * 0.063f, Color.WHITE, Paint.Align.CENTER)
                val parts = listOf(if (loc.isNotEmpty()) "📍 $loc" else "", if (hrs.isNotEmpty()) "🕒 $hrs" else "", if (phone.isNotEmpty()) "📞 $phone" else "").filter { it.isNotEmpty() }
                val bh = Math.round(S * (if (parts.isNotEmpty()) 0.17f else 0.1f)).toFloat(); val y = low - bh + m
                rect(0f, y, W, bh + (H - barH - y - bh).coerceAtLeast(0f), 0xE60E0E0F.toInt()); rect(0f, y, W, maxOf(3f, S * 0.008f), C.c)
                val t1 = if (shop.isNotEmpty()) title else ""; var ty = y + bh * (if (parts.isNotEmpty()) 0.4f else 0.62f)
                if (t1.isNotEmpty() || price.isNotEmpty()) { ft(S / 20); text(fit(cap(listOf(t1, price).filter { it.isNotEmpty() }.joinToString("  ·  ")), W - m * 2), m, ty, Color.WHITE) } else ty = y + bh * 0.2f
                if (parts.isNotEmpty()) { fi(S / 32, 600); text(fit(parts.joinToString("   "), W - m * 2), m, ty + S * 0.065f, C.c.let { if (it == Color.WHITE) Ui.GOLD else it }) }
            }
            "deliver" -> {
                val tags = i.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
                placeLogo(Math.round(S * 0.16f).toFloat(), 1f, 0f, barH, W, low - S * 0.4f - barH)
                val ch = Math.round(S * 0.12f).toFloat(); val cy = low - ch
                rr(m, cy, W - m * 2, ch, ch * 0.25f, C.c); fi(ch * 0.34f, 800)
                text(fit(if (phone.isNotEmpty()) phoneLine(phone) else Ui.t("Order now", "Tempah sekarang"), W - m * 4), W / 2, cy + ch * 0.62f, C.ink, Paint.Align.CENTER)
                var ry = cy - S * 0.03f
                if (tags.isNotEmpty()) { fi(S / 30, 700); val ph = S * 0.06f; var x = m; var row = ry - ph
                    for (tg in tags) { val tw = p.measureText(tg) + S * 0.05f; if (x + tw > W - m && x > m) { x = m; row -= ph + S * 0.015f }
                        rr(x, row, tw, ph, ph / 2, 0xE60E0E0F.toInt()); rr(x, row, tw, ph, ph / 2, C.c.let { if (it == Color.WHITE) Ui.GOLD else it }, maxOf(2f, S * 0.003f)); text(tg, x + tw / 2, row + ph * 0.68f, Color.WHITE, Paint.Align.CENTER); x += tw + S * 0.015f }
                    ry = row - S * 0.03f }
                shadow(S, true)
                if (i.loc.isNotBlank()) { fi(S / 28, 600); text(fit("📍 " + i.loc.trim(), W - m * 2), m, ry, Color.WHITE); ry -= S * 0.07f }
                val t0 = listOf(title.ifEmpty { shop }, price).filter { it.isNotEmpty() }.joinToString("  ·  "); if (t0.isNotEmpty()) { ft(S / 15); text(fit(cap(t0), W - m * 2), m, ry, Color.WHITE) }
                shadow(S, false)
            }
            "minimal" -> {
                val lb = Math.round(S * 0.11f).toFloat(); placeLogo(lb, 0.85f)
                val t0 = shop.ifEmpty { title }; if (t0.isNotEmpty()) { shadow(S, true); fi(S / 28, 600); p.alpha = 217; text(fit(t0, W * 0.6f), m, low - S * 0.02f, Color.WHITE); p.alpha = 255; shadow(S, false) }
            }
            "polaroid" -> {
                val R = videoRect(st, i.W, i.H)!!; val by = R[1] + R[3]; val rest = H - by
                ft(minOf(rest * 0.3f, S / 10)); text(fit(cap(title.ifEmpty { shop }), W * 0.9f), W / 2, by + rest * 0.42f, 0xFF2B1D12.toInt(), Paint.Align.CENTER)
                fi(minOf(rest * 0.15f, S / 24), 600); text(fit(info, W * 0.9f), W / 2, by + rest * 0.7f, 0xFF7A5A32.toInt(), Paint.Align.CENTER)
                placeLogo(Math.round(S * 0.13f).toFloat(), 1f, R[0], R[1], R[2], R[3])
            }
            "gold" -> {
                val ins = Math.round(S * 0.02f).toFloat(); rr(ins, ins + barH, W - ins * 2, H - ins * 2 - barH * 2, S * 0.03f, C.c, maxOf(3f, S * 0.008f))
                if (shop.isNotEmpty() || logoOk()) { ft(S / 24); val tx = cap(shop); val tw = maxOf(p.measureText(tx), if (shop.isNotEmpty()) 0f else S * 0.1f) + S * 0.08f; val th = S * 0.075f
                    rr(W / 2 - tw / 2, barH, tw, th, S * 0.02f, C.c)
                    if (shop.isNotEmpty()) text(tx, W / 2, barH + th * 0.7f, C.ink, Paint.Align.CENTER) else logoAt(W / 2 - th * 0.45f, barH + th * 0.05f, th * 0.9f) }
                if (shop.isNotEmpty() && logoOk()) placeLogo(Math.round(S * 0.15f).toFloat(), 1f, 0f, barH + S * 0.09f, W, low - S * 0.2f - (barH + S * 0.09f))
                shadow(S, true); ft(S / 11); text(fit(cap(title), W - m * 3), W / 2, low - S * 0.07f, Color.WHITE, Paint.Align.CENTER)
                fi(S / 24); text(fit(info, W - m * 3), W / 2, low, C.c, Paint.Align.CENTER); shadow(S, false)
            }
            "panel" -> {
                val R = videoRect(st, i.W, i.H)!!; val px = if (P) 0f else R[2]; val py = if (P) R[3] else 0f; val pw = if (P) W else W - R[2]; val ph = if (P) H - R[3] else H; val pad = Math.round(S * 0.05f).toFloat()
                if (P) rect(0f, py, W, maxOf(3f, S * 0.008f), C.c) else rect(px, 0f, maxOf(3f, S * 0.008f), H, C.c)
                placeLogo(Math.round(S * 0.13f).toFloat(), 1f, R[0], R[1], R[2], R[3])
                val x = px + pad; var y = py + pad; val lb = 0f
                val tx = if (lb > 0) x + lb + pad * 0.5f else x; val tw = px + pw - pad - tx
                ft(if (P) S / 16 else minOf(S / 16, pw / 10)); text(fit(cap(title.ifEmpty { shop }), tw), tx, y + (if (lb > 0) lb * 0.62f else S / 16), Color.WHITE)
                y += maxOf(lb, S / 16) + pad * 0.6f
                if (desc.isNotEmpty()) { fi(S / 30, 500); text(fit(desc, pw - pad * 2), x, y + S / 30, 0xFF9B978E.toInt()); y += S / 30 * 1.8f }
                val by = py + ph - pad - S * 0.075f
                if (price.isNotEmpty()) { fi(S / 16, 800); text(fit(price, pw * 0.45f), x, by + S * 0.058f, C.c) }
                if (phone.isNotEmpty()) { fi(S / 30, 800); val bt = Ui.t("Order now", "Tempah"); val bw = p.measureText(bt) + S * 0.06f
                    rr(px + pw - pad - bw, by, bw, S * 0.075f, S * 0.018f, C.c); text(bt, px + pw - pad - bw / 2, by + S * 0.05f, C.ink, Paint.Align.CENTER)
                    fi(S / 34, 600); text(fit(phone, pw - pad * 2), x, by - S * 0.02f, 0xFFC8C4BB.toInt()) }
            }
            "speaker" -> {
                placeLogo(Math.round(S * 0.16f).toFloat(), 1f, 0f, barH, W, low - S * 0.16f - barH)
                val who = i.speaker; if (who.isEmpty() && title.isEmpty()) return
                val fs = Math.round(S / 20).toFloat(); val pad = fs * 0.6f; val y = low - fs * 1.7f
                ft(fs); val nw = minOf(W - m * 2, p.measureText(cap(who)) + pad * 2); rect(m, y, nw, fs * 1.7f, 0xEB0E0E0F.toInt()); text(fit(cap(who), nw - pad * 2), m + pad, y + fs * 1.2f, Color.WHITE)
                if (title.isNotEmpty()) { fi(fs * 0.6f, 800); val tw = p.measureText(title) + pad * 2; rect(m, y - fs * 0.95f, minOf(tw, W - m * 2), fs * 0.95f, C.c); text(fit(title, W - m * 2 - pad * 2), m + pad, y - fs * 0.25f, C.ink) }
            }
            "free" -> { placeLogo(Math.round(S * 0.18f).toFloat()); FreeText.draw(g, i.ctx, i.W, i.H, i.font, !FreeText.hideLines, !FreeText.hideBox) }
            else -> card(W, H, S, m, barH, title, price, phone, C)
        }
        p.clearShadowLayer()
    }

    /* style 1: the recipe card (also what Basic uses) */
    private fun card(W: Float, H: Float, S: Float, m: Float, barH: Float, title: String, price: String, phone: String, C: Col) {
        val pl = price.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(3)
        val phl = phone.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.take(2)
        val hasCard = pl.isNotEmpty() || phl.isNotEmpty()
        var cardY = 0f; var cardH = 0f; val fs = Math.round(S / 17).toFloat(); val fs2 = Math.round(S / 24).toFloat(); val pad = Math.round(fs * 0.7f).toFloat()
        val cardW = W - m * 2; var tl = listOf<String>()
        if (hasCard) {
            if (title.isNotEmpty()) { ft(fs); tl = wrap(cap(title), cardW - pad * 2, 3) }
            cardH = pad * 2 + (if (tl.isNotEmpty()) fs * 1.3f + (tl.size - 1) * fs * 1.12f else 0f) + pl.size * fs * 1.55f + phl.size * fs2 * 1.5f
            cardY = H - barH - m - cardH
        }
        val l = i.logo
        if (logoOk() && l != null) {
            val pos = i.logoPos; val big = Math.round(S * 0.2f).toFloat()
            val ar = l.width.toFloat() / l.height; var lw = big; var lh = Math.round(big / ar).toFloat(); if (lh > big * 1.2f) { lh = Math.round(big * 1.2f).toFloat(); lw = Math.round(lh * ar).toFloat() }
            val x = if (pos.getOrNull(1) == 'l') m else W - m - lw
            val y = if (pos.getOrNull(0) == 't') m + barH + (if (title.isNotEmpty() && !hasCard) Math.round(S * 0.13f).toFloat() else 0f)
                    else { val yy = H - barH - m - lh; if (hasCard) cardY = yy - Math.round(S * 0.025f) - cardH; yy }
            lgX = x; lgY = y; lgW = lw; lgH = lh
            g.drawBitmap(sharp(l, lw.toInt().coerceAtLeast(1), lh.toInt().coerceAtLeast(1)), Math.round(x).toFloat(), Math.round(y).toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        if (hasCard) {
            // glass card: soft dark panel, thin colour edge and an accent line
            rr(m, cardY, cardW, cardH, fs * 0.45f, 0x99090909.toInt()); rr(m, cardY, cardW, cardH, fs * 0.45f, (C.c and 0x00FFFFFF) or 0x66000000, maxOf(1.5f, S * 0.0025f))
            rr(m + pad * 0.45f, cardY + pad, maxOf(3f, S * 0.007f), cardH - pad * 2, S * 0.004f, C.c)
            shadow(S, true)
            var cy = cardY + pad; val lx = m + pad * 1.1f; val maxW = cardW - pad * 2.2f
            if (tl.isNotEmpty()) { ft(fs); tl.forEachIndexed { k, ln -> ft(fs); text(fit(ln, maxW), lx, cy + fs * 0.95f + k * fs * 1.12f, Color.WHITE) }; cy += fs * 1.3f + (tl.size - 1) * fs * 1.12f }
            for (pr in pl) { val pf = Math.round(fs * 0.9f).toFloat(); fi(pf, 800); val pt = fit(pr, maxW - pad); val pw = p.measureText(pt) + pad * 1.2f
                rr(lx, cy + fs * 0.05f, pw, pf * 1.35f, pf * 0.3f, C.c); shadow(S, false); text(pt, lx + pad * 0.6f, cy + fs * 0.05f + pf * 0.98f, C.ink); shadow(S, true); cy += fs * 1.55f }
            phl.forEachIndexed { k, ln -> fi(fs2, 800); text(fit(if (k == 0) phoneLine(ln) else ln, maxW), lx, cy + fs2 * 1.05f, Color.WHITE); cy += fs2 * 1.5f }
            shadow(S, false)
        } else if (title.isNotEmpty()) {
            val f = Math.round(S / 15).toFloat(); ft(f)
            val lines = wrap(cap(title), W - m * 4, 3); val pd = f * 0.5f; val ty = Math.round(H * (if (i.bars) 0.1f else 0.06f)).toFloat()
            var tw = 0f; lines.forEach { tw = maxOf(tw, p.measureText(it)) }; tw = minOf(tw, W - m * 4)
            rr(W / 2 - tw / 2 - pd, ty, tw + pd * 2, f * 0.5f + lines.size * f * 1.15f, f * 0.35f, (C.c and 0x00FFFFFF) or 0xF2000000.toInt())
            lines.forEachIndexed { k, ln -> ft(f); text(fit(ln, W - m * 4), W / 2, ty + f * 1.15f + k * f * 1.15f, C.ink, Paint.Align.CENTER) }
        }
    }

    private fun watermark(W: Float, H: Float, S: Float, m: Float, barH: Float) {
        // the logo + name, half see-through, medium size; its place changes every 4 s (top, middle, bottom, left, right)
        val fs = Math.round(S / 22).toFloat(); p.typeface = face(i.ctx, "bricolage", 800); p.textSize = fs
        val txt = "ProMultiCam"; val tw = p.measureText(txt); val lw = fs * 1.9f; val bw = lw + fs * 0.4f + tw; val bh = fs * 1.6f
        val slot = ((android.os.SystemClock.elapsedRealtime() / 4000) % 5).toInt()
        val (bx, by) = when (slot) { 0 -> (W - bw) / 2 to H * 0.16f; 1 -> (W - bw) / 2 to H * 0.5f; 2 -> (W - bw) / 2 to H * 0.8f - barH; 3 -> m to H * 0.33f; else -> W - m - bw to H * 0.66f }
        fill.style = Paint.Style.STROKE; fill.strokeWidth = fs * 0.12f
        val k = fs / 34f
        fun frame(x: Float, y: Float, c: Int, solid: Boolean) { fill.color = c; fill.style = if (solid) Paint.Style.FILL else Paint.Style.STROKE; g.drawRoundRect(bx + x * k, by - bh / 2 + y * k, bx + (x + 30) * k, by - bh / 2 + (y + 23) * k, 6 * k, 6 * k, fill) }
        frame(0f, 0f, 0x8C9FB3D9.toInt(), false); frame(9f, 7f, 0x8CD8D2C8.toInt(), false); frame(18f, 14f, 0x8CE5383B.toInt(), true)
        fill.style = Paint.Style.FILL
        text(txt, bx + lw + fs * 0.4f, by + fs * 0.35f, 0x8CFFFFFF.toInt(), Paint.Align.LEFT)
    }
}
