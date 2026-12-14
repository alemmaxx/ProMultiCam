package com.promulticam.app

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.promulticam.app.Ui.t

/* Studio tab: everything for video — plain recording, recording with a template, multi-camera, editor, join, my videos */
class StudioActivity : AppCompatActivity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var recent: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.init(this); Auth.init(this)
        val c = this; val d = Ui.px(c, 12)
        val root = FrameLayout(c); root.background = Tabs.PageBg(c)
        val sv = ScrollView(c); val col = LinearLayout(c); col.orientation = LinearLayout.VERTICAL
        col.setPadding(Ui.px(c, 18), Ui.px(c, 22), Ui.px(c, 18), Ui.px(c, 110)); sv.addView(col)
        root.addView(sv, Ui.fl(-1, -1))

        col.addView(Tabs.wordmark(c))
        val head = LinearLayout(c); head.orientation = LinearLayout.HORIZONTAL; head.gravity = Gravity.CENTER_VERTICAL
        head.addView(Ui.label(c, "Studio", 30f, Ui.TEXT, true), LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(head, Ui.lp(c, 8))

        // two ways to record
        col.addView(hero(R.drawable.ic_logo, t("Plain recording", "Rakam biasa"), t("Record yourself · can Continue", "Rakam sendiri · boleh Sambung"), false) { goVideo() }, Ui.lp(c, 12))
        col.addView(hero(R.drawable.ic_studio, t("Record with a template", "Rakam ikut template"), t("Pick a template first · follow the steps", "Pilih template dulu · ikut langkah"), true) {
            if (!ProGate.need(this)) startActivity(Intent(c, TemplatePickActivity::class.java)) }, Ui.lp(c, 10))

        // tools
        val g = LinearLayout(c); g.orientation = LinearLayout.HORIZONTAL
        val tools = listOf(Triple(R.drawable.ic_camera, t("Multi-camera", "Multi-kamera")) { goVideo() },
            Triple(R.drawable.ic_studio, "Editor") { if (!ProGate.need(this)) Nav.open(this, "edit") },
            Triple(R.drawable.ic_link, t("Join", "Gabung")) { if (!ProGate.need(this)) Tabs.go(this, Tabs.GALLERY) })
        tools.forEachIndexed { i, (ic, l, f) ->
            val b = LinearLayout(c); b.orientation = LinearLayout.VERTICAL; b.gravity = Gravity.CENTER
            b.background = Ui.round(0xFF151515.toInt(), Ui.dp(c, 18f), 0xFF242424.toInt(), Ui.px(c, 1))
            val iv = ImageView(c); iv.setImageResource(ic); iv.setColorFilter(Ui.GOLD2)
            b.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 24), Ui.px(c, 24)))
            b.addView(Ui.center(Ui.label(c, l, 12f, Ui.TEXT, true)), Ui.lp(c, 6))
            b.setOnClickListener { f() }
            g.addView(b, LinearLayout.LayoutParams(0, Ui.px(c, 86), 1f).apply { if (i > 0) leftMargin = d / 2 })
        }
        col.addView(g, Ui.lp(c, 12))

        // my videos
        val vh = LinearLayout(c); vh.orientation = LinearLayout.HORIZONTAL; vh.gravity = Gravity.CENTER_VERTICAL
        vh.addView(Ui.label(c, t("MY VIDEOS", "VIDEO SAYA"), 12f, Ui.SUB, true), LinearLayout.LayoutParams(0, -2, 1f))
        vh.addView(Ui.label(c, t("See all", "Lihat semua"), 13f, Ui.GOLD2, true).apply { setOnClickListener { Tabs.go(this@StudioActivity, Tabs.GALLERY) } })
        col.addView(vh, Ui.lp(c, 20))
        recent = LinearLayout(c); recent.orientation = LinearLayout.HORIZONTAL
        col.addView(recent, Ui.lp(c, 10))

        root.addView(Tabs.bar(this, Tabs.STUDIO), Ui.fl(-1, Ui.px(c, 66), Gravity.BOTTOM).apply { val m = Ui.px(c, 12); leftMargin = m; rightMargin = m; bottomMargin = Ui.px(c, 14) })
        setContentView(root)
    }
    override fun onResume() { super.onResume(); loadRecent() }
    @Deprecated("back") override fun onBackPressed() { Tabs.go(this, Tabs.CAM) }

    private fun goVideo() {
        if (!Auth.signedIn) { android.widget.Toast.makeText(this, t("Please log in first", "Sila log masuk dahulu"), android.widget.Toast.LENGTH_SHORT).show(); Tabs.go(this, Tabs.ACCOUNT); return }
        startActivity(Intent(this, DirectorActivity::class.java).putExtra("mode", "vid").addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    private fun hero(ic: Int, title: String, sub: String, gold: Boolean, f: () -> Unit): View {
        val c = this
        val b = LinearLayout(c); b.orientation = LinearLayout.HORIZONTAL; b.gravity = Gravity.CENTER_VERTICAL
        b.background = Ui.round(if (gold) 0xFF17140F.toInt() else 0xFF1A1612.toInt(), Ui.dp(c, 24f), if (gold) Ui.GOLD2 else 0xFF3A2F22.toInt(), Ui.px(c, 1))
        b.setPadding(Ui.px(c, 18), 0, Ui.px(c, 14), 0)
        val iv = ImageView(c); iv.setImageResource(ic); if (gold) iv.setColorFilter(Ui.GOLD2)
        b.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 60), Ui.px(c, 50)))
        val tc = LinearLayout(c); tc.orientation = LinearLayout.VERTICAL; tc.setPadding(Ui.px(c, 14), 0, 0, 0)
        tc.addView(Ui.label(c, title, 18f, Ui.TEXT, true))
        tc.addView(Ui.label(c, sub, 13f, 0xFFB8AC9A.toInt()))
        b.addView(tc, LinearLayout.LayoutParams(0, -2, 1f))
        b.setOnClickListener { f() }
        b.minimumHeight = Ui.px(c, 96)
        return b
    }

    private fun loadRecent() {
        recent.removeAllViews()
        val fs = Store.list(this).take(3)
        if (fs.isEmpty()) { recent.addView(Ui.hint(this, t("No videos yet.", "Belum ada video."))); return }
        fs.forEachIndexed { i, f ->
            val fr = FrameLayout(this); fr.background = Ui.round(0xFF1E1C1A.toInt(), Ui.dp(this, 16f)); fr.clipToOutline = true
            val iv = ImageView(this); iv.scaleType = ImageView.ScaleType.CENTER_CROP; fr.addView(iv, Ui.fl(-1, -1))
            val du = TextView(this); du.textSize = 12f; du.setTextColor(0xFFFFFFFF.toInt()); du.typeface = android.graphics.Typeface.DEFAULT_BOLD; du.setShadowLayer(4f, 0f, 1f, 0xFF000000.toInt())
            fr.addView(du, Ui.fl(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = Ui.px(this@StudioActivity, 8); bottomMargin = Ui.px(this@StudioActivity, 6) })
            fr.setOnClickListener { Tabs.go(this, Tabs.GALLERY) }
            recent.addView(fr, LinearLayout.LayoutParams(Ui.px(this, 104), Ui.px(this, 150)).apply { if (i > 0) leftMargin = Ui.px(this@StudioActivity, 10) })
            Thread {
                var b: Bitmap? = null; var ms = 0L
                try { val r = MediaMetadataRetriever(); r.setDataSource(f.absolutePath); b = r.getFrameAtTime(500_000); ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0; r.release() } catch (e: Exception) {}
                main.post { if (!isFinishing) { iv.setImageBitmap(b); val s = ms / 1000; du.text = "${s / 60}:${String.format(java.util.Locale.US, "%02d", s % 60)}" } }
            }.start()
        }
    }
}
