package com.optimez.riff

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import android.view.animation.LinearInterpolator

// Lingkaran utama: busur = RAM terpakai, tengah = tombol BOOST.
class BoostView(c: Context) : View(c) {
    var ratio = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var progress = -1f          // <0 = idle, 0..1 = sedang berjalan
        set(v) { field = v; invalidate() }
    var title = "BOOST"
        set(v) { field = v; invalidate() }
    var sub = ""
        set(v) { field = v; invalidate() }
    var done = false
        set(v) { field = v; invalidate() }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#1E1E28"); strokeWidth = 12 * d
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 12 * d
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rect = RectF()
    private var spin = 0f
    private val anim = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 1100; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { spin = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (progress >= 0f && !done) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    fun running(on: Boolean) { if (on) { if (!anim.isRunning) anim.start() } else anim.cancel(); invalidate() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val r = minOf(w, h) / 2f - 16 * d
        rect.set(cx - r, cy - r, cx + r, cy + r)

        // glow tengah
        glow.shader = android.graphics.RadialGradient(
            cx, cy, r, intArrayOf(Color.parseColor("#33FF3B3B"), Color.TRANSPARENT), null, Shader.TileMode.CLAMP
        )
        cv.drawCircle(cx, cy, r, glow)

        cv.drawArc(rect, 135f, 270f, false, track)
        arc.shader = LinearGradient(
            0f, h, w, 0f, Color.parseColor("#FF3B3B"), Color.parseColor("#FF9A3B"), Shader.TileMode.CLAMP
        )
        val frac = if (progress >= 0f) progress else ratio
        cv.drawArc(rect, 135f, 270f * frac.coerceIn(0.02f, 1f), false, arc)

        if (progress >= 0f && !done) {
            arc.shader = null
            arc.color = Color.WHITE
            arc.strokeWidth = 4 * d
            val r2 = r - 18 * d
            val rr = RectF(cx - r2, cy - r2, cx + r2, cy + r2)
            cv.drawArc(rr, spin, 70f, false, arc)
            arc.strokeWidth = 12 * d
        }

        tx.textSize = 28 * sp
        tx.color = Color.WHITE
        val fm = tx.fontMetrics
        cv.drawText(title, cx, cy - (fm.ascent + fm.descent) / 2f - 4 * d, tx)
        tx.textSize = 12 * sp
        tx.typeface = Typeface.MONOSPACE
        tx.color = Color.parseColor("#9A9AA8")
        cv.drawText(sub, cx, cy + 30 * d, tx)
        tx.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
}

// Bar tipis membulat.
class Meter(c: Context) : View(c) {
    var frac = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var color = Color.parseColor("#FF3B3B")
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rf = RectF()
    override fun onDraw(cv: Canvas) {
        val h = height.toFloat(); val w = width.toFloat()
        p.color = Color.parseColor("#22222C")
        rf.set(0f, 0f, w, h)
        cv.drawRoundRect(rf, h / 2, h / 2, p)
        p.color = color
        rf.set(0f, 0f, maxOf(h, w * frac), h)
        cv.drawRoundRect(rf, h / 2, h / 2, p)
    }
}

class Cross(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF3B3B")
        strokeWidth = 2 * c.resources.displayMetrics.density
        style = Paint.Style.STROKE
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val g = w * 0.12f
        cv.drawLine(cx, 0f, cx, cy - g, p)
        cv.drawLine(cx, cy + g, cx, h, p)
        cv.drawLine(0f, cy, cx - g, cy, p)
        cv.drawLine(cx + g, cy, w, cy, p)
        p.style = Paint.Style.FILL
        cv.drawCircle(cx, cy, w * 0.035f, p)
        p.style = Paint.Style.STROKE
    }
}
