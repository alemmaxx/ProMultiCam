package com.promulticam.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/* Shooting aids on the Director's screen only (never in the recording): grid lines and a brightness graph */

/* rule-of-thirds lines over the picture (picW × picH fitted inside this view) */
class GridView(c: Context, private val picW: () -> Int, private val picH: () -> Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt(); strokeWidth = Ui.dp(c, 1f) }
    override fun onDraw(cv: Canvas) {
        val pw = picW().toFloat(); val ph = picH().toFloat(); if (pw <= 0 || ph <= 0) return
        var w = width.toFloat(); var h = w * ph / pw; if (h > height) { h = height.toFloat(); w = h * pw / ph }
        val x = (width - w) / 2; val y = (height - h) / 2
        for (k in 1..2) { cv.drawLine(x + w * k / 3, y, x + w * k / 3, y + h, p); cv.drawLine(x, y + h * k / 3, x + w, y + h * k / 3, p) }
    }
}

/* brightness graph: dark on the left, bright on the right; a red bar at the right end = parts that are pure white */
class HistView(c: Context) : View(c) {
    private val bins = FloatArray(32); private var clip = 0f
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
    private val bar = Paint().apply { color = 0xDDFFFFFF.toInt() }
    private val red = Paint().apply { color = 0xFFFF4D4D.toInt() }
    fun update(px: ByteArray) {
        val b = IntArray(32); var n = 0; var hi = 0
        var i = 0; while (i + 2 < px.size) { val l = (0.299f * (px[i].toInt() and 255) + 0.587f * (px[i + 1].toInt() and 255) + 0.114f * (px[i + 2].toInt() and 255)).toInt(); b[(l shr 3).coerceIn(0, 31)]++; if (l >= 250) hi++; n++; i += 4 }
        val mx = (b.maxOrNull() ?: 1).coerceAtLeast(1); for (k in 0..31) bins[k] = b[k].toFloat() / mx; clip = if (n > 0) hi.toFloat() / n else 0f
        postInvalidate()
    }
    override fun onDraw(cv: Canvas) {
        val r = Ui.dp(context, 8f); cv.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, bg)
        val pad = Ui.dp(context, 6f); val w = (width - 2 * pad) / 32f; val h = height - 2 * pad
        for (k in 0..31) cv.drawRect(pad + k * w, pad + h * (1 - bins[k]), pad + (k + 1) * w - 1, pad + h, bar)
        if (clip > 0.02f) cv.drawRect(width - pad - w, pad, width - pad, pad + h, red)
    }
}
