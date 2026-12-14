package com.promulticam.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.promulticam.app.Ui.t
import java.io.File
import java.util.Locale

/* Saved Recordings, like the web: kept in the app; Preview, Save to Phone, Share, Continue, Edit, Delete; Import, Join */
class VideosActivity : AppCompatActivity() {
    private lateinit var list: LinearLayout
    private val picked = LinkedHashSet<File>()
    private val main = Handler(Looper.getMainLooper())
    private val importer = registerForActivityResult(PickMedia()) { l -> if (l.isNotEmpty()) importVideos(l) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.init(this)
        val d = Ui.px(this, 12)
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.background = Tabs.PageBg(this); root.setPadding(d, d * 2, d, d)
        val top = LinearLayout(this); top.orientation = LinearLayout.HORIZONTAL; top.gravity = Gravity.CENTER_VERTICAL
        top.addView(Ui.iconBtn(this, R.drawable.ic_back) { finish() }, LinearLayout.LayoutParams(Ui.px(this, 46), Ui.px(this, 46)))
        top.addView(Ui.label(this, t("Gallery", "Galeri"), 22f, Ui.TEXT, true).apply { setPadding(d, 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(top)
        val r1 = LinearLayout(this); r1.orientation = LinearLayout.HORIZONTAL
        r1.addView(btn(t("Import Video & Photo", "Import Video & Gambar"), true) { importer.launch(PickMedia.Req(true, "all", saved = false)) }, LinearLayout.LayoutParams(0, Ui.px(this, 42), 1f).apply { rightMargin = d / 2 })
        r1.addView(btn(t("Join", "Gabung")) { joinPicked() }.apply { setTextColor(Ui.GOLD) }, LinearLayout.LayoutParams(0, Ui.px(this, 42), 1f))
        root.addView(r1, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d })
        val r2 = LinearLayout(this); r2.orientation = LinearLayout.HORIZONTAL
        draftBtn = btn(t("Drafts", "Draf")) { drafts() }; draftBtn.setTextColor(Ui.GOLD)
        r2.addView(draftBtn, LinearLayout.LayoutParams(0, Ui.px(this, 42), 1f).apply { rightMargin = d / 2 })
        r2.addView(btn("Template") { startActivity(android.content.Intent(this, TemplatePickActivity::class.java)) }.apply { setTextColor(Ui.GOLD) }, LinearLayout.LayoutParams(0, Ui.px(this, 42), 1f))
        root.addView(r2, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d / 2 })
        // Videos | Photos tabs
        tabs = LinearLayout(this); tabs.orientation = LinearLayout.HORIZONTAL
        root.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d })
        hint = Ui.hint(this, t("Tick 2 or more, then Join Video.", "Tanda 2 atau lebih, kemudian Gabung."))
        root.addView(hint)
        val sv = ScrollView(this); list = LinearLayout(this); list.orientation = LinearLayout.VERTICAL; sv.addView(list)
        root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = d })
        root.addView(Tabs.bar(this, Tabs.GALLERY), LinearLayout.LayoutParams(-1, Ui.px(this, 66)).apply { topMargin = d / 2 })
        setContentView(root)
    }
    override fun onResume() { super.onResume(); load(); val n = Drafts.list(this).size; draftBtn.text = t("Drafts", "Draf") + if (n > 0) " ($n)" else "" }
    private lateinit var draftBtn: Button
    private lateinit var tabs: LinearLayout
    private lateinit var hint: android.view.View
    private var photosTab = false
    private fun drawTabs() {
        tabs.removeAllViews(); val d = Ui.px(this, 6)
        val nv = Store.list(this).size; val np = Photo.list(this).size
        tabs.addView(Ui.pill(this, "🎬 " + t("Videos", "Video") + " ($nv)", !photosTab) { photosTab = false; load() }, LinearLayout.LayoutParams(0, Ui.px(this, 38), 1f).apply { rightMargin = d })
        tabs.addView(Ui.pill(this, "📷 " + t("Photos", "Gambar") + " ($np)", photosTab) { photosTab = true; load() }, LinearLayout.LayoutParams(0, Ui.px(this, 38), 1f))
    }
    /* photo boxes, 3 per row; tap to view, zoom, save, share or delete */
    private fun loadPhotos() {
        val ps = Photo.list(this)
        if (ps.isEmpty()) { list.addView(Ui.label(this, t("No photos yet. Take one with the camera button in the Director.", "Belum ada gambar. Ambil dengan butang kamera dalam Director."), 15f, Ui.SUB)); return }
        val g = android.widget.GridLayout(this); g.columnCount = 3
        val w = (resources.displayMetrics.widthPixels - Ui.px(this, 24)) / 3 - Ui.px(this, 6)
        ps.forEachIndexed { i, f ->
            val iv = ImageView(this); iv.scaleType = ImageView.ScaleType.CENTER_CROP; iv.background = Ui.round(Color.BLACK, Ui.dp(this, 8f)); iv.clipToOutline = true
            iv.setOnClickListener { PhotoView.show(this, i) { load() } }
            val p = android.widget.GridLayout.LayoutParams(); p.width = w; p.height = w; p.setMargins(Ui.px(this, 3), Ui.px(this, 3), Ui.px(this, 3), Ui.px(this, 3))
            g.addView(iv, p)
            Thread { val b = Photo.thumb(f, 300); main.post { iv.setImageBitmap(b) } }.start()
        }
        list.addView(g)
    }
    /* unfinished edits: open or throw away */
    private fun drafts() {
        val l = Drafts.list(this)
        if (l.isEmpty()) { Toast.makeText(this, t("No drafts", "Tiada draf"), Toast.LENGTH_SHORT).show(); return }
        val fm = java.text.SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
        AlertDialog.Builder(this).setTitle(t("Drafts", "Draf")).setItems(l.map { (_, j) -> j.optString("name") + "  ·  " + fm.format(java.util.Date(j.optLong("at"))) }.toTypedArray()) { _, w ->
            val id = l[w].first
            AlertDialog.Builder(this).setTitle(l[w].second.optString("name"))
                .setPositiveButton(t("Open", "Buka")) { _, _ -> startActivity(Intent(this, EditorActivity::class.java).putExtra("draft", id)) }
                .setNegativeButton(t("Delete", "Padam")) { _, _ -> Drafts.delete(this, id); onResume() }.setNeutralButton(t("Cancel", "Batal"), null).show()
        }.show()
    }

    /* all buttons the same height, one line */
    private fun btn(label: String, gold: Boolean = false, f: () -> Unit): Button { val b = Ui.btn(this, label, gold, f); b.textSize = 14f; b.maxLines = 1; b.setPadding(Ui.px(this, 6), Ui.px(this, 6), Ui.px(this, 6), Ui.px(this, 10)); return b }

    private fun thumb(f: File): Bitmap? = try { MediaMetadataRetriever().run { setDataSource(f.absolutePath); val b = getFrameAtTime(500_000); release(); b } } catch (e: Exception) { null }
    private fun durSec(f: File): Long = try { MediaMetadataRetriever().run { setDataSource(f.absolutePath); val v = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0; release(); v / 1000 } } catch (e: Exception) { 0 }

    private fun load() {
        list.removeAllViews(); picked.clear(); drawTabs(); hint.visibility = if (photosTab) android.view.View.GONE else android.view.View.VISIBLE
        if (photosTab) { loadPhotos(); return }
        val vs = Store.list(this)
        val d = Ui.px(this, 10)
        if (vs.isEmpty()) list.addView(Ui.label(this, t("No videos yet.", "Belum ada video."), 15f, Ui.SUB))
        // one small line per video: tick, picture (with its length), then the buttons
        for (f in vs) {
            val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
            row.background = Ui.round(Ui.CARD, Ui.dp(this, 14f)); row.setPadding(Ui.px(this, 2), Ui.px(this, 6), Ui.px(this, 6), Ui.px(this, 6))
            val cb = CheckBox(this); cb.buttonTintList = android.content.res.ColorStateList.valueOf(Ui.GOLD); cb.setOnCheckedChangeListener { _, on -> if (on) picked.add(f) else picked.remove(f) }
            row.addView(cb, LinearLayout.LayoutParams(Ui.px(this, 34), -2))
            val th = FrameLayout(this)
            val iv = ImageView(this); iv.scaleType = ImageView.ScaleType.CENTER_CROP; iv.background = Ui.round(Color.BLACK, Ui.dp(this, 8f)); iv.clipToOutline = true
            th.addView(iv, FrameLayout.LayoutParams(-1, -1))
            val len = Ui.label(this, "", 9f, Color.WHITE, true); len.background = Ui.round(0xAA000000.toInt(), Ui.dp(this, 4f)); len.setPadding(Ui.px(this, 3), 0, Ui.px(this, 3), 0)
            th.addView(len, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(2, 2, 2, 2) })
            th.setOnClickListener { startActivity(Intent(this, PlayerActivity::class.java).putExtra("path", f.absolutePath)) }
            th.setOnLongClickListener { Toast.makeText(this, f.name + String.format(Locale.US, "  ·  %.1f MB", f.length() / 1048576f), Toast.LENGTH_LONG).show(); true }
            row.addView(th, LinearLayout.LayoutParams(Ui.px(this, 48), Ui.px(this, 48)).apply { rightMargin = Ui.px(this@VideosActivity, 6) })
            Thread { val bm = thumb(f); main.post { iv.setImageBitmap(bm) } }.start()
            Thread { val sec = durSec(f); main.post { len.text = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60) } }.start()
            fun mini(ic: String, lab: String, col: Int = Ui.TEXT, bg: Int = 0xFF26241F.toInt(), go: () -> Unit): View {
                val v = LinearLayout(this); v.orientation = LinearLayout.VERTICAL; v.gravity = Gravity.CENTER; v.background = Ui.round(bg, Ui.dp(this, 10f)); v.isClickable = true
                v.addView(Ui.label(this, ic, 15f, col, true).apply { gravity = Gravity.CENTER })
                v.addView(Ui.label(this, lab, 9f, col).apply { gravity = Gravity.CENTER; maxLines = 1 })
                v.contentDescription = lab; v.setOnClickListener { go() }; return v }
            val btns = listOf(
                mini("▶", t("Play", "Tonton")) { startActivity(Intent(this, PlayerActivity::class.java).putExtra("path", f.absolutePath)) },
                mini("⬇", t("Save", "Simpan"), 0xFF1A1408.toInt(), Ui.GOLD) { saveToPhone(f) },
                mini("↗", t("Share", "Kongsi")) { share(f) },
                mini("⏩", t("Continue", "Sambung")) { startActivity(Intent(this, DirectorActivity::class.java).putExtra("resume", f.absolutePath).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)) },
                mini("✎", "Edit") { Nav.open(this, "edit", f.name) },
                mini("🗑", t("Delete", "Padam"), 0xFFFF8A80.toInt(), 0xFF3A1D1B.toInt()) { del(f) })
            btns.forEachIndexed { i, x -> row.addView(x, LinearLayout.LayoutParams(0, Ui.px(this, 46), 1f).apply { if (i > 0) leftMargin = Ui.px(this@VideosActivity, 4) }) }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.px(this@VideosActivity, 6) })
        }
    }

    private fun saveToPhone(f: File) { toast(t("Saving…", "Menyimpan…")); Thread { val ok = Store.saveToPhone(this, f); main.post { toast(if (ok) t("Saved to gallery: Movies/ProMultiCam", "Disimpan ke galeri: Movies/ProMultiCam") else t("Could not save", "Gagal simpan")) } }.start() }
    private fun share(f: File) { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, Store.uri(this, f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), t("Share", "Kongsi"))) }
    private fun del(f: File) {
        AlertDialog.Builder(this).setTitle(t("Delete this video?", "Padam video ini?")).setMessage(f.name + "\n" + t("Copies on your phone stay.", "Salinan di telefon kekal."))
            .setPositiveButton(t("Delete", "Padam")) { _, _ -> f.delete(); load() }.setNegativeButton(t("Cancel", "Batal"), null).show()
    }

    private fun importVideos(l: List<Uri>) {
        toast(t("Importing…", "Mengimport…"))
        Thread {
            var n = 0; var np = 0
            for (u in l) try {
                if ((contentResolver.getType(u) ?: "").startsWith("image")) {   // photos go to the Photos tab
                    val raw = contentResolver.openInputStream(u)?.use { it.readBytes() } ?: continue
                    var b = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: continue
                    val o = try { android.media.ExifInterface(java.io.ByteArrayInputStream(raw)).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } catch (e: Exception) { 1 }
                    val deg = when (o) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
                    if (deg != 0f) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(deg) }, true)
                    val bo = java.io.ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 94, bo)
                    File(Photo.dir(this), "Import_" + System.currentTimeMillis() + "_" + np + ".jpg").writeBytes(bo.toByteArray()); np++; continue }; val out = Store.newFile(this, "Import"); contentResolver.openInputStream(u)?.use { i -> out.outputStream().use { i.copyTo(it) } }; n++ } catch (e: Exception) {}
            main.post { toast(listOfNotNull(if (n > 0) t("$n video(s) imported", "$n video diimport") else null, if (np > 0) t("$np photo(s) added to Photos", "$np gambar ditambah ke Gambar") else null).joinToString(" · ").ifEmpty { t("Nothing imported", "Tiada yang diimport") })
                if (np > 0 && n == 0) photosTab = true; load() }
        }.start()
    }

    private fun joinPicked() {
        if (picked.size < 2) { toast(t("Tick 2 or more videos", "Tanda 2 video atau lebih")); return }
        val parts = picked.toList().sortedBy { it.lastModified() }
        toast(t("Joining…", "Menggabung…"))
        Thread {
            val out = Store.newFile(this, "Join")
            val ok = try { android.os.ParcelFileDescriptor.open(out, android.os.ParcelFileDescriptor.MODE_CREATE or android.os.ParcelFileDescriptor.MODE_READ_WRITE or android.os.ParcelFileDescriptor.MODE_TRUNCATE).use { Joiner.join(this, parts.map { Uri.fromFile(it) }, it.fileDescriptor) } } catch (e: Exception) { false }
            if (!ok) out.delete()
            main.post { if (ok) { toast(t("Joined — new video saved", "Siap digabung — video baru disimpan")); load() }
                else AlertDialog.Builder(this).setMessage(t("These videos have different sizes. Join them in the Editor? (Export makes one new video.)", "Saiz video berbeza. Gabung dalam Editor? (Simpan = satu video baru.)"))
                    .setPositiveButton(t("Open Editor", "Buka Editor")) { _, _ -> startActivity(android.content.Intent(this, EditorActivity::class.java).putExtra("fs", parts.map { it.name }.toTypedArray())) }
                    .setNegativeButton(t("Cancel", "Batal"), null).show() }
        }.start()
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    @Suppress("unused") private val sdk = Build.VERSION.SDK_INT
}
