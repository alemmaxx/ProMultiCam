package com.promulticam.app

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.promulticam.app.Ui.t
import org.json.JSONObject
import java.util.Locale

/* Record with a template:
   pick a template (by group, ▶ to watch first) → look at it (parts, change words) → record each part → the editor makes the video */
class TemplatePickActivity : AppCompatActivity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var list: LinearLayout; private lateinit var chips: Flow
    private var cat = "all"
    private var built: List<Templates.Item> = emptyList(); private var mine: List<Templates.Item> = emptyList(); private var server: List<Templates.Item> = emptyList()
    private val px = { n: Int -> Ui.px(this, n) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); Ui.init(this); Auth.init(this)
        val o = TplRec.load(this); val n = o?.let { TplRec.parts(it) } ?: 0; val done = o?.let { TplRec.files(it).size } ?: 0
        build()
        if (o != null && n > 0 && done in 1 until n)
            AlertDialog.Builder(this).setTitle(t("Unfinished template", "Template belum siap"))
                .setMessage(o.optString("name") + " · $done / $n")
                .setPositiveButton(t("Continue", "Sambung")) { _, _ -> record(); finish() }
                .setNegativeButton(t("New template", "Template baru")) { _, _ -> TplRec.clear(this) }.show()
    }

    private fun build() {
        val root = FrameLayout(this); root.background = Tabs.PageBg(this)
        val sv = ScrollView(this); val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL; col.setPadding(px(16), px(20), px(16), px(40)); sv.addView(col)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))
        col.addView(Ui.label(this, "‹  Studio", 14f, 0xFF8A8A8A.toInt(), true).apply { setOnClickListener { finish() } })
        col.addView(Ui.label(this, t("Pick a template", "Pilih template"), 28f, Ui.TEXT, true), Ui.lp(this, 6))
        col.addView(Ui.label(this, t("Tap ▶ to watch first. Pick one, then record each part.", "Tekan ▶ untuk tengok dulu. Pilih, kemudian rakam setiap bahagian."), 13f, 0xFF9A9A9A.toInt()))
        chips = Flow(this, px(6)); col.addView(chips, Ui.lp(this, 12))
        list = LinearLayout(this); list.orientation = LinearLayout.VERTICAL; col.addView(list)
        setContentView(root)
        built = Templates.builtin(); mine = Templates.mine(this)
        paint()
        Thread { val s = try { Templates.server(this) } catch (e: Exception) { emptyList() }; main.post { if (!isFinishing) { server = s; paint() } } }.start()
    }

    private val CATS = listOf("all", "food", "sale", "life", "greet", "music", "super", "mine", "admin")
    private fun catLabel(k: String) = when (k) { "mine" -> t("My templates", "Template saya"); "admin" -> t("From admin", "Dari admin"); "life" -> t("Daily", "Harian"); else -> Templates.catName(k) }
    private fun catCol(k: String) = when (k) { "food" -> 0xFFE5383B; "sale" -> 0xFFE6C27A; "life" -> 0xFF6FD4A8; "greet" -> 0xFFC58CF0; "music" -> 0xFF5FA8FF; "super" -> 0xFFFF9F43; "mine" -> 0xFF9FB3D9; else -> 0xFFD8D2C8 }.toInt()

    private fun paint() {
        chips.removeAllViews()
        for (k in CATS) { val on = k == cat
            val b = Ui.label(this, catLabel(k), 12f, if (on) 0xFF111111.toInt() else Ui.TEXT, true); b.gravity = Gravity.CENTER
            b.background = if (on) Ui.round(0xFFE6C27A.toInt(), Ui.dp(this, 16f)) else Ui.round(0xFF151515.toInt(), Ui.dp(this, 16f), 0xFF2A2722.toInt(), px(1))
            b.setPadding(px(12), 0, px(12), 0); b.minHeight = px(32); b.setOnClickListener { cat = k; paint() }
            chips.addView(b) }
        list.removeAllViews()
        val groups = ArrayList<Pair<String, List<Templates.Item>>>()
        for (k in listOf("food", "sale", "life", "greet", "music", "super")) if (cat == "all" || cat == k) built.filter { it.cat == k }.takeIf { it.isNotEmpty() }?.let { groups.add(k to it) }
        if (cat == "all" || cat == "mine") mine.takeIf { it.isNotEmpty() }?.let { groups.add("mine" to it) }
        if (cat == "all" || cat == "admin") server.takeIf { it.isNotEmpty() }?.let { groups.add("admin" to it) }
        if (groups.isEmpty()) list.addView(Ui.label(this, t("No templates here yet.", "Belum ada template di sini."), 14f, Ui.SUB), Ui.lp(this, 18))
        for ((k, items) in groups) {
            val hd = LinearLayout(this); hd.gravity = Gravity.CENTER_VERTICAL
            hd.addView(View(this).apply { background = Ui.round(catCol(k), Ui.dp(this@TemplatePickActivity, 4f)) }, LinearLayout.LayoutParams(px(8), px(8)))
            hd.addView(Ui.label(this, catLabel(k), 14f, Ui.TEXT, true).apply { setPadding(px(8), 0, px(8), 0) })
            hd.addView(Ui.label(this, "${items.size}", 12f, 0xFF8A8A8A.toInt()))
            list.addView(hd, Ui.lp(this, 18))
            var row: LinearLayout? = null
            items.forEachIndexed { i, it ->
                if (i % 2 == 0) { row = LinearLayout(this); list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(8) }) }
                row!!.addView(card(it, catCol(k)), LinearLayout.LayoutParams(0, -2, 1f).apply { if (i % 2 == 0) rightMargin = px(4) else leftMargin = px(4) }) }
            if (items.size % 2 == 1) row?.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { leftMargin = px(4) })
        }
    }

    private fun card(it: Templates.Item, col: Int): View {
        val fr = FrameLayout(this); fr.background = Ui.round(0xFF151515.toInt(), Ui.dp(this, 14f), 0xFF242424.toInt(), px(1)); fr.clipToOutline = true
        fr.addView(View(this).apply { setBackgroundColor(col) }, FrameLayout.LayoutParams(px(3), -1))
        val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL; r.setPadding(px(12), px(10), px(10), px(10)); r.minimumHeight = px(60)
        val tc = LinearLayout(this); tc.orientation = LinearLayout.VERTICAL
        tc.addView(Ui.label(this, it.name, 13f, Ui.TEXT, true).apply { maxLines = 2 })
        tc.addView(Ui.label(this, "${it.slots} " + t("parts", "bahagian"), 11f, 0xFF9A9A9A.toInt()))
        r.addView(tc, LinearLayout.LayoutParams(0, -2, 1f))
        val pl = Ui.label(this, "▶", 12f, 0xFFE6C27A.toInt(), true); pl.gravity = Gravity.CENTER; pl.background = Ui.round(0x26E6C27A, Ui.dp(this, 15f))
        r.addView(pl, LinearLayout.LayoutParams(px(30), px(30)).apply { leftMargin = px(6) })
        fr.addView(r, FrameLayout.LayoutParams(-1, -2))
        fr.setOnClickListener { _ -> show(it) }
        return fr
    }

    /* ---------- C12: watch a template, its parts, change words, use it ---------- */
    private var mp: MediaPlayer? = null
    private fun stopMusic() { try { mp?.release() } catch (e: Exception) {}; mp = null }
    override fun onPause() { super.onPause(); stopMusic() }

    private fun show(item: Templates.Item) {
        val j = JSONObject(item.j.toString())
        val dlg = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val root = FrameLayout(this)
        val pv = PreviewView(j, catCol(item.cat)); root.addView(pv, FrameLayout.LayoutParams(-1, -1))
        // top: ✕ and the time
        val x = Ui.label(this, "✕", 18f, Color.WHITE, true); x.gravity = Gravity.CENTER; x.background = Ui.round(0x8C0C0C0C.toInt(), Ui.dp(this, 22f)); x.setOnClickListener { dlg.dismiss() }
        root.addView(x, FrameLayout.LayoutParams(px(44), px(44), Gravity.TOP or Gravity.START).apply { leftMargin = px(16); topMargin = px(16) })
        val tm = Ui.label(this, "", 13f, Color.WHITE, true); tm.background = Ui.round(0x8C0C0C0C.toInt(), Ui.dp(this, 16f)); tm.setPadding(px(14), px(8), px(14), px(8))
        root.addView(tm, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { rightMargin = px(16); topMargin = px(20) })
        pv.onTime = { a, b -> tm.text = t("Sample", "Contoh") + " · " + mmss(a) + " / " + mmss(b) }
        // the panel
        val sheetH = (resources.displayMetrics.heightPixels * 0.5f).toInt()
        val pan = LinearLayout(this); pan.orientation = LinearLayout.VERTICAL; pan.setPadding(px(20), px(20), px(20), px(16))
        pan.background = android.graphics.drawable.GradientDrawable().apply { setColor(0xFF121110.toInt()); val r = Ui.dp(this@TemplatePickActivity, 28f); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        root.addView(pan, FrameLayout.LayoutParams(-1, sheetH, Gravity.BOTTOM))
        pv.bottomPad = sheetH
        val nm = Ui.label(this, item.name, 22f, Ui.TEXT, true); pan.addView(nm)
        val n = j.optJSONArray("slots")?.length() ?: 0
        val song = MusicLib.ALL.firstOrNull { s -> s.id == item.music }
        pan.addView(Ui.label(this, catLabel(item.cat) + " · $n " + t("parts", "bahagian") + " · ~" + String.format(Locale.US, "%.0f", item.secs) + t(" s", " saat") + (if (song != null) " · " + t("music: ", "muzik: ") + t(song.en, song.ms) else ""), 13f, 0xFF9A9A9A.toInt()), Ui.lp(this, 4))
        val parts = LinearLayout(this); parts.orientation = LinearLayout.VERTICAL
        val psv = ScrollView(this); psv.addView(parts); pan.addView(psv, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = px(8) })
        fun paintParts() { parts.removeAllViews(); val o = JSONObject().put("j", j)
            for (k in 0 until n) { val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL; r.setPadding(0, px(8), 0, px(8))
                val no = Ui.label(this, "${k + 1}", 12f, 0xFFE6C27A.toInt(), true); no.gravity = Gravity.CENTER; no.background = Ui.round(0xFF222222.toInt(), Ui.dp(this, 13f))
                r.addView(no, LinearLayout.LayoutParams(px(26), px(26)))
                r.addView(Ui.label(this, TplRec.partText(o, k).ifEmpty { t("Part", "Bahagian") + " ${k + 1}" }, 14f, Ui.TEXT, true).apply { setPadding(px(10), 0, px(6), 0); maxLines = 1 }, LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(Ui.label(this, String.format(Locale.US, "%.1f s", TplRec.partSecs(o, k)), 12f, 0xFF8A8A8A.toInt()))
                parts.addView(r); parts.addView(View(this).apply { setBackgroundColor(0xFF222222.toInt()) }, LinearLayout.LayoutParams(-1, px(1))) } }
        paintParts()
        val br = LinearLayout(this)
        val ed = Ui.label(this, "✏️ " + t("Change words", "Ubah teks"), 15f, 0xFFE6C27A.toInt(), true); ed.gravity = Gravity.CENTER
        ed.background = Ui.round(0x00000000, Ui.dp(this, 18f), 0xFFE6C27A.toInt(), px(1))
        val use = Ui.label(this, t("Use this template", "Guna template ini"), 16f, 0xFF111111.toInt(), true); use.gravity = Gravity.CENTER; use.background = Ui.round(0xFFE6C27A.toInt(), Ui.dp(this, 18f))
        br.addView(ed, LinearLayout.LayoutParams(0, px(54), 1f).apply { rightMargin = px(8) }); br.addView(use, LinearLayout.LayoutParams(0, px(54), 1.4f))
        pan.addView(br, Ui.lp(this, 12))
        val go = { TplRec.start(this, item.id, item.name, j); dlg.dismiss(); record(); finish() }
        use.setOnClickListener { go() }
        ed.setOnClickListener { words(j, { pv.restart(); paintParts(); playMusic(item) }, go) }
        dlg.setContentView(root)
        dlg.setOnDismissListener { stopMusic(); pv.alive = false }
        dlg.show(); playMusic(item)
    }
    private fun playMusic(item: Templates.Item) {
        stopMusic(); val id = item.music.takeIf { it.isNotEmpty() } ?: return
        Thread { val f = try { MusicLib.file(this, id) } catch (e: Exception) { null } ?: return@Thread
            main.post { try { mp = MediaPlayer().apply { setDataSource(f.absolutePath); isLooping = true; prepare(); start() } } catch (e: Exception) {} } }.start()
    }

    /* C13: change only the words; order, effects, timing and music stay */
    private fun words(j: JSONObject, again: () -> Unit, go: () -> Unit) {
        val ls = j.optJSONArray("layers") ?: org.json.JSONArray()
        val s = Ui.sheet(this, t("Change words", "Ubah teks"))
        s.body.addView(Ui.hint(this, t("Order, effects, timing & music stay the same. Only the words change.", "Susunan, kesan, masa & muzik kekal sama. Cuma teks berubah.")))
        val eds = ArrayList<Pair<Int, EditText>>()
        for (i in 0 until ls.length()) { val l = ls.optJSONObject(i) ?: continue; if (l.optString("kind") != "text") continue
            val e = Ui.input(this, "", l.optString("text")); eds.add(i to e); s.body.addView(e, Ui.lp(this, 8)) }
        if (eds.isEmpty()) s.body.addView(Ui.hint(this, t("This template has no words.", "Template ini tiada teks.")))
        fun keep() = eds.forEach { (i, e) -> ls.optJSONObject(i)?.put("text", e.text.toString()) }
        val r = LinearLayout(this)
        r.addView(Ui.btn(this, t("Watch again ▶", "Tengok semula ▶")) { keep(); s.dialog.dismiss(); again() }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = px(6) })
        r.addView(Ui.btn(this, t("Save & record", "Simpan & rakam"), true) { keep(); s.dialog.dismiss(); go() }, LinearLayout.LayoutParams(0, -2, 1f))
        s.body.addView(r, Ui.lp(this, 14))
        s.dialog.show()
    }

    private fun mmss(us: Long) = (us / 1_000_000).let { "${it / 60}:" + String.format(Locale.US, "%02d", it % 60) }
    private fun record() = startActivity(Intent(this, DirectorActivity::class.java).putExtra("mode", "vid").putExtra("tplRec", true).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))

    /* a moving sample of the template: a coloured scene per part (with its zoom / pan), and the template's words at their times */
    private inner class PreviewView(val j: JSONObject, val col: Int) : View(this@TemplatePickActivity) {
        var alive = true; var bottomPad = 0; var onTime: ((Long, Long) -> Unit)? = null
        private val a = j.optJSONArray("slots") ?: org.json.JSONArray(); private val n = maxOf(1, a.length())
        private val durs = LongArray(n) { k -> ((a.optJSONObject(k)?.optDouble("dur", 2.0) ?: 2.0) * 1e6).toLong() }
        private val total = durs.sum().coerceAtLeast(1L)
        private var start = SystemClock.uptimeMillis(); private var lastSec = -1L
        private val pa = Paint(Paint.ANTI_ALIAS_FLAG); private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        fun restart() { start = SystemClock.uptimeMillis(); invalidate() }
        private fun colOf(c: String) = when (c) { "yellow" -> 0xFFFFD84A; "gold" -> 0xFFE6C27A; "red" -> 0xFFE5383B; "green" -> 0xFF6FD4A8; "blue" -> 0xFF5FA8FF; "pink" -> 0xFFFF7AB6; "black" -> 0xFF111111; else -> 0xFFFFFFFF }.toInt()
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = (height - bottomPad).toFloat().coerceAtLeast(1f)
            val tUs = ((SystemClock.uptimeMillis() - start) * 1000L) % total
            var k = 0; var acc = 0L; while (k < n - 1 && tUs >= acc + durs[k]) { acc += durs[k]; k++ }
            val p = ((tUs - acc).toFloat() / durs[k]).coerceIn(0f, 1f)
            cv.drawColor(0xFF0B0B0C.toInt())
            // the scene of this part: warm shades that differ per part, moved by its effect
            val fx = a.optJSONObject(k)?.optString("fx", "zoomin") ?: "zoomin"
            val z = when (fx) { "zoomout" -> 1.2f - 0.2f * p; "pulse" -> 1f + 0.05f * kotlin.math.abs(kotlin.math.sin(p * 6.28f)); "none" -> 1f; else -> 1f + 0.2f * p }
            val dx = when (fx) { "panl" -> -0.08f * w * p; "panr" -> 0.08f * w * p; else -> 0f }
            val shade = listOf(0xFF2A2219, 0xFF22303A, 0xFF33242A, 0xFF24331F, 0xFF3A2E22, 0xFF2A2440)[k % 6].toInt()
            cv.save(); cv.clipRect(0f, 0f, w, h); cv.translate(w / 2 + dx, h / 2); cv.scale(z, z)
            pa.shader = LinearGradient(0f, -h / 2, 0f, h / 2, shade, 0xFF0B0B0C.toInt(), Shader.TileMode.CLAMP); cv.drawRect(-w, -h, w, h, pa); pa.shader = null
            pa.color = (col and 0x00FFFFFF) or 0x33000000; cv.drawCircle(-w * 0.15f, h * 0.05f, w * 0.32f, pa)
            pa.color = 0x22FFFFFF; cv.drawRoundRect(-w * 0.3f, h * 0.12f, w * 0.3f, h * 0.2f, 20f, 20f, pa)
            cv.restore()
            // the words that show at this time
            val ls = j.optJSONArray("layers")
            if (ls != null) for (i in 0 until ls.length()) { val l = ls.optJSONObject(i) ?: continue; if (l.optString("kind") != "text") continue
                if (tUs < l.optLong("s") || tUs > l.optLong("e")) continue
                val txt = l.optString("text"); if (txt.isEmpty()) continue
                val st = l.optString("style"); val c = colOf(l.optString("col", "white")); val sc = l.optDouble("scale", 1.0).toFloat().coerceIn(0.7f, 2.2f)
                tp.textSize = Ui.dp(this@TemplatePickActivity, 20f) * sc; val tw = tp.measureText(txt).coerceAtMost(w - Ui.dp(this@TemplatePickActivity, 40f))
                val cx = w * l.optDouble("x", 0.5).toFloat(); val cy = h * l.optDouble("y", 0.8).toFloat(); val pd = Ui.dp(this@TemplatePickActivity, 12f)
                val box = RectF(cx - tw / 2 - pd, cy - tp.textSize * 0.8f - pd / 2, cx + tw / 2 + pd, cy + tp.textSize * 0.3f + pd / 2)
                when (st) {
                    "boxword", "highlight", "bubble", "d3" -> { pa.color = c; cv.drawRoundRect(box, 18f, 18f, pa); tp.color = if (c == 0xFFFFFFFF.toInt() || c == 0xFFFFD84A.toInt() || c == 0xFFE6C27A.toInt()) 0xFF111111.toInt() else Color.WHITE; tp.clearShadowLayer() }
                    "darkbox" -> { pa.color = 0xBF0C0C0C.toInt(); cv.drawRoundRect(box, 18f, 18f, pa); tp.color = c; tp.clearShadowLayer() }
                    else -> { tp.color = c; tp.setShadowLayer(8f, 0f, 2f, Color.BLACK) }
                }
                cv.drawText(txt, cx, cy, tp) }
            // progress
            val m = Ui.dp(this@TemplatePickActivity, 16f); val y = h - Ui.dp(this@TemplatePickActivity, 18f)
            pa.color = 0x40FFFFFF; cv.drawRoundRect(m, y, w - m, y + 8f, 4f, 4f, pa)
            pa.color = 0xFFE6C27A.toInt(); cv.drawRoundRect(m, y, m + (w - 2 * m) * tUs / total, y + 8f, 4f, 4f, pa)
            val sec = tUs / 1_000_000; if (sec != lastSec) { lastSec = sec; onTime?.invoke(tUs, total) }
            if (alive) postInvalidateOnAnimation()
        }
    }
    @Suppress("unused") private val keep = ImageView::class
    @Suppress("unused") private val keep2 = TextView::class
}
