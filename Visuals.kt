package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

private fun blend(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    return Color.argb(
        (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
    )
}

// Animasi masuk berurutan (fade + naik). Digerakkan waktu nyata, jadi jalan walau Animation Scale OFF.
object Fx {
    fun cascade(parent: ViewGroup) {
        val d = parent.resources.displayMetrics.density
        val t0 = SystemClock.uptimeMillis()
        val n = minOf(parent.childCount, 10)
        for (i in 0 until n) {
            val v = parent.getChildAt(i)
            v.alpha = 0f
            v.translationY = 18f * d
        }
        val step = object : Runnable {
            override fun run() {
                val el = SystemClock.uptimeMillis() - t0
                var done = true
                for (i in 0 until minOf(parent.childCount, 10)) {
                    val v = parent.getChildAt(i)
                    val t = if (el > 1500L) 1f else ((el - i * 50L) / 340f).coerceIn(0f, 1f)
                    val e = 1f - (1f - t) * (1f - t) * (1f - t)
                    v.alpha = e
                    v.translationY = (1f - e) * 18f * d
                    if (t < 1f) done = false
                }
                if (!done) parent.postOnAnimation(this)
            }
        }
        parent.postOnAnimation(step)
    }
}

// Handle Game Space di overlay: pil bercahaya, kilau bergerak, denyut tepi, panah naik.
class HandleView(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val rf = RectF()
    private val clip = Path()
    private val arrow = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f * d }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.8f * d
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; letterSpacing = 0.2f
        textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val sheenW = 60f * d

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((176 * d).toInt(), (30 * d).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        rf.set(d, d, w - d, h - d)
        clip.reset()
        clip.addRoundRect(rf, h / 2f, h / 2f, Path.Direction.CW)
        val mid = blend(Color.parseColor("#EE17171D"), accent, 0.30f)
        fill.shader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(Color.parseColor("#EE17171D"), mid, Color.parseColor("#EE17171D")),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        sheen.shader = LinearGradient(
            0f, 0f, sheenW, 0f,
            intArrayOf(Color.TRANSPARENT, Color.argb(70, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        val now = SystemClock.uptimeMillis()
        val pulse = (0.5 + 0.5 * sin(now / 520.0)).toFloat()

        cv.drawRoundRect(rf, r, r, fill)
        cv.save()
        cv.clipPath(clip)
        val f = (now % 2800L) / 2800f
        cv.translate(-sheenW + (w + 2 * sheenW) * f, 0f)
        cv.drawRect(0f, 0f, sheenW, h, sheen)
        cv.restore()

        edge.color = Color.argb(
            (120 + 120 * pulse).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent)
        )
        cv.drawRoundRect(rf, r, r, edge)

        val bob = (sin(now / 360.0) * 1.6 * d).toFloat()
        chev.color = Color.argb((150 + 90 * pulse).toInt(), 255, 255, 255)
        val cy = h / 2f + bob
        for (x in floatArrayOf(18f * d, w - 18f * d)) {
            arrow.reset()
            arrow.moveTo(x - 4.5f * d, cy + 2.2f * d)
            arrow.lineTo(x, cy - 2.2f * d)
            arrow.lineTo(x + 4.5f * d, cy + 2.2f * d)
            cv.drawPath(arrow, chev)
        }

        txt.textSize = 9f * sp
        val fm = txt.fontMetrics
        cv.drawText("GAME SPACE", w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, txt)
        postInvalidateDelayed(40)
    }
}

// Grafik batang 7 hari waktu bermain. Batang tumbuh halus; hari ini memakai warna aksen.
class WeekBars(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var data = LongArray(7)
    private var labels: List<String> = emptyList()
    private val shown = FloatArray(7)
    private var lastT = 0L
    private val rf = RectF()
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
    }

    fun set(v: LongArray, l: List<String>) {
        if (v.contentEquals(data) && l == labels) return
        data = v.copyOf()
        labels = l
        lastT = 0L
        invalidate()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (96 * d).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastT == 0L) 16f else (now - lastT).coerceIn(0L, 64L).toFloat()
        lastT = now
        val mx = max(data.maxOrNull() ?: 0L, 1800L).toFloat()
        val w = width.toFloat()
        val h = height.toFloat()
        val labelH = 16f * d
        val topPad = 16f * d
        val chartH = h - labelH - topPad
        val slot = w / 7f
        val bw = slot * 0.46f
        var moving = false
        for (i in 0 until 7) {
            val tgt = data[i] / mx
            shown[i] += (tgt - shown[i]) * (1f - exp(-dt / 170f))
            if (abs(tgt - shown[i]) < 0.004f) shown[i] = tgt else moving = true
            val cx = slot * (i + 0.5f)
            val bh = max(shown[i] * chartH, 3f * d)
            val top = topPad + chartH - bh
            val today = i == 6
            rf.set(cx - bw / 2f, top, cx + bw / 2f, topPad + chartH)
            if (today && data[i] > 0L) {
                bar.color = Color.argb(48, Color.red(accent), Color.green(accent), Color.blue(accent))
                cv.drawRoundRect(rf.left - 3f * d, rf.top - 3f * d, rf.right + 3f * d, rf.bottom, 7f * d, 7f * d, bar)
            }
            bar.color = if (today) accent else Color.parseColor("#3A3F47")
            cv.drawRoundRect(rf, 5f * d, 5f * d, bar)
            if (i < labels.size) {
                txt.textSize = 9f * sp
                txt.color = if (today) Color.WHITE else Color.parseColor("#96999F")
                cv.drawText(labels[i], cx, h - 3f * d, txt)
            }
            if (today && data[i] > 0L) {
                txt.textSize = 9f * sp
                txt.color = Color.WHITE
                cv.drawText(Play.dur(data[i]), cx, max(top - 4f * d, 10f * d), txt)
            }
        }
        if (moving) postInvalidateOnAnimation()
    }
}
