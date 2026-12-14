package com.promulticam.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.promulticam.app.Ui.t

/* The four tabs at the bottom: Camera · Studio · Gallery · Account */
object Tabs {
    const val CAM = "cam"; const val STUDIO = "studio"; const val GALLERY = "gallery"; const val ACCOUNT = "account"

    fun go(a: Activity, tab: String) {
        if (tab == CAM && !Auth.signedIn) { android.widget.Toast.makeText(a, t("Please log in first", "Sila log masuk dahulu"), android.widget.Toast.LENGTH_SHORT).show(); if (a !is MainActivity) go(a, ACCOUNT); return }
        val i = when (tab) {
            CAM -> Intent(a, DirectorActivity::class.java).putExtra("mode", "cam")
            STUDIO -> Intent(a, StudioActivity::class.java)
            GALLERY -> Intent(a, VideosActivity::class.java)
            else -> Intent(a, MainActivity::class.java).putExtra("tab", true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (tab != ACCOUNT) i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        a.startActivity(i)
        @Suppress("DEPRECATION") a.overridePendingTransition(0, 0)
    }

    /* the pill-shaped bar; active = which tab is lit */
    fun bar(a: Activity, active: String): View {
        val c: Context = a
        val bar = LinearLayout(c); bar.orientation = LinearLayout.HORIZONTAL; bar.gravity = Gravity.CENTER
        bar.background = Ui.round(0xF0151515.toInt(), Ui.dp(c, 33f), 0xFF262626.toInt(), Ui.px(c, 1))
        val p = Ui.px(c, 6); bar.setPadding(p, p, p, p)
        val items = listOf(Triple(CAM, R.drawable.ic_camera, t("Camera", "Kamera")), Triple(STUDIO, R.drawable.ic_video, "Studio"),
            Triple(GALLERY, R.drawable.ic_book, t("Gallery", "Galeri")), Triple(ACCOUNT, R.drawable.ic_user, t("Account", "Akaun")))
        for ((id, ic, label) in items) {
            val on = id == active
            val b = LinearLayout(c); b.orientation = LinearLayout.VERTICAL; b.gravity = Gravity.CENTER
            if (on) b.background = Ui.round(0x1FE6C27A, Ui.dp(c, 26f))
            val iv = ImageView(c); iv.setImageResource(ic); iv.setColorFilter(if (on) Ui.GOLD2 else 0xFF8A8A8A.toInt())
            b.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 22), Ui.px(c, 22)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            val tx = TextView(c); tx.text = label; tx.textSize = 11f; tx.setTextColor(if (on) Ui.GOLD2 else 0xFF8A8A8A.toInt()); tx.typeface = android.graphics.Typeface.DEFAULT_BOLD
            tx.gravity = Gravity.CENTER; tx.maxLines = 1
            b.addView(tx, LinearLayout.LayoutParams(-1, -2))
            b.contentDescription = label
            b.setOnClickListener { if (!on) go(a, id) }
            bar.addView(b, LinearLayout.LayoutParams(0, Ui.px(c, 52), 1f))
        }
        return bar
    }

    /* the page background: warm studio light from the top right, faint logo frames, fine film grain */
    class PageBg(private val c: Context) : Drawable() {
        private val pa = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(cv: Canvas) {
            val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
            cv.drawColor(0xFF0B0B0C.toInt())
            pa.shader = RadialGradient(w * 0.85f, 0f, maxOf(w, h) * 0.75f, intArrayOf(0xFF2A2116.toInt(), 0xFF121110.toInt(), 0xFF0B0B0C.toInt()), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            cv.drawRect(0f, 0f, w, h, pa); pa.shader = null
            // the logo's three frames, very faint
            val s = Ui.dp(c, 1f); pa.style = Paint.Style.STROKE; pa.strokeWidth = 8 * s; pa.alpha = 26
            val ox = w - 230 * s; val oy = 40 * s
            pa.color = 0xFF9FB3D9.toInt(); pa.alpha = 26; cv.drawRoundRect(RectF(ox, oy, ox + 170 * s, oy + 130 * s), 30 * s, 30 * s, pa)
            pa.color = 0xFFD8D2C8.toInt(); pa.alpha = 26; cv.drawRoundRect(RectF(ox + 50 * s, oy + 40 * s, ox + 220 * s, oy + 170 * s), 30 * s, 30 * s, pa)
            pa.color = 0xFFE5383B.toInt(); pa.alpha = 26; cv.drawRoundRect(RectF(ox + 104 * s, oy + 84 * s, ox + 284 * s, oy + 224 * s), 30 * s, 30 * s, pa)
            pa.style = Paint.Style.FILL; pa.alpha = 255
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
        @Deprecated("old") override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
    }

    /* "ProMultiCam" with the small logo */
    fun wordmark(c: Context): View {
        val row = LinearLayout(c); row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
        val iv = ImageView(c); iv.setImageResource(R.drawable.ic_logo)
        row.addView(iv, LinearLayout.LayoutParams(Ui.px(c, 30), Ui.px(c, 26)))
        val tx = TextView(c); tx.textSize = 17f; tx.typeface = android.graphics.Typeface.DEFAULT_BOLD
        tx.text = android.text.SpannableString("ProMultiCam").apply { setSpan(android.text.style.ForegroundColorSpan(Ui.GOLD2), 3, 11, 0) }
        tx.setTextColor(Ui.TEXT); tx.setPadding(Ui.px(c, 8), 0, 0, 0)
        row.addView(tx)
        return row
    }
    @Suppress("unused") private val keep = Color.TRANSPARENT
}
