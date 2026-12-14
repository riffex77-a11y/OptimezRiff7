package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

// Palet bersama untuk halaman-halaman baru (Monitor, Profil). Diisi dari MainActivity.
object Pal {
    var BG = Color.parseColor("#080B12")
    var CARD = Color.parseColor("#111827")
    var TILE = Color.parseColor("#182235")
    var LINE = Color.parseColor("#29364B")
    val DIM = Color.parseColor("#96999F")
    val SOFT = Color.parseColor("#C4C5C7")
    val GREEN = Color.parseColor("#3DDC97")
    val AMBER = Color.parseColor("#FFA93B")
    val BAD = Color.parseColor("#FF5A5F")

    fun init(amoled: Boolean) {
        if (amoled) {
            BG = Color.parseColor("#000000")
            CARD = Color.parseColor("#080C14")
            TILE = Color.parseColor("#111B2B")
            LINE = Color.parseColor("#1F2E43")
        } else {
            BG = Color.parseColor("#080B12")
            CARD = Color.parseColor("#111827")
            TILE = Color.parseColor("#182235")
            LINE = Color.parseColor("#29364B")
        }
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
        )
    }

    fun alpha(c: Int, a: Int): Int = Color.argb(a.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
}

object Ui {
    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun rr(c: Context, fill: Int, stroke: Int, r: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(c, r).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(c, 1), stroke)
    }

    fun lp(w: Int, h: Int, weight: Float = 0f): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h, weight)

    fun tv(c: Context, t: String, size: Float, color: Int, bold: Boolean = false, mono: Boolean = false, spacing: Float = 0f): TextView =
        TextView(c).apply {
            text = t
            textSize = size
            setTextColor(color)
            letterSpacing = spacing
            if (bold) typeface = Typeface.DEFAULT_BOLD
            if (mono) typeface = Typeface.MONOSPACE
        }

    fun vbox(c: Context, l: Int, t: Int, r: Int, b: Int): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b))
    }

    fun card(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = rr(c, Pal.CARD, Pal.LINE, 18)
    }

    fun head(c: Context, t: String): TextView = tv(c, t, 10f, Pal.DIM, mono = true, spacing = 0.15f).apply {
        setPadding(dp(c, 4), dp(c, 22), 0, dp(c, 8))
    }
}

// Penanda splash sudah tampil sekali per proses (tidak muncul lagi saat ganti warna aksen).
object SplashState {
    @Volatile var shown = false
}

// Latar aurora: tiga bola cahaya lembut yang bergerak pelan. Digerakkan waktu nyata.
class Aurora(c: Context, private val accent: Int, private val base: Int, private val radiusDp: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = d }
    private val rf = RectF()
    private val clip = Path()
    private val c2 = Pal.mix(accent, Color.parseColor("#4B91F1"), 0.6f)
    private val c3 = Pal.mix(accent, Color.parseColor("#A47AF5"), 0.55f)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        rf.set(0f, 0f, w.toFloat(), h.toFloat())
        clip.reset()
        val r = radiusDp * d
        clip.addRoundRect(rf, r, r, Path.Direction.CW)
    }

    private fun blob(cv: Canvas, x: Float, y: Float, r: Float, col: Int, a: Int) {
        p.shader = RadialGradient(
            x, y, r, Pal.alpha(col, a), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        cv.drawCircle(x, y, r, p)
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = SystemClock.uptimeMillis() / 1000f
        cv.save()
        cv.clipPath(clip)
        cv.drawColor(base)
        val big = maxOf(w, h)
        blob(cv, w * (0.22f + 0.14f * sin(t * 0.5f)), h * (0.35f + 0.25f * cos(t * 0.41f)), big * 0.62f, accent, 105)
        blob(cv, w * (0.82f + 0.10f * cos(t * 0.37f)), h * (0.70f + 0.22f * sin(t * 0.47f)), big * 0.55f, c2, 80)
        blob(cv, w * (0.55f + 0.18f * sin(t * 0.29f)), h * (0.10f + 0.20f * cos(t * 0.53f)), big * 0.45f, c3, 70)
        cv.restore()
        if (radiusDp > 0) {
            edge.color = Pal.LINE
            val r = radiusDp * d
            cv.drawRoundRect(rf, r, r, edge)
        }
        postInvalidateOnAnimation()
    }
}

// Cincin level: busur XP, angka level di tengah. Mengisi halus dari 0 setiap kali dibuka.
class LevelRing(c: Context, private val accent: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var last = 0L
    private val rf = RectF()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 8f * d }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 8f * d; strokeCap = Paint.Cap.ROUND
    }
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f * d; strokeCap = Paint.Cap.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
        letterSpacing = 0.2f; color = Color.parseColor("#C4C5C7")
    }

    var level = 1
        set(v) { field = v; invalidate() }
    var frac = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f - 14f * d
        if (r <= 0f) return
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
        last = now
        shown += (frac - shown) * minOf(1f, dt * 3.2f)
        val moving = Math.abs(frac - shown) > 0.002f
        if (!moving) shown = frac

        // gerigi tipis di luar cincin
        for (i in 0 until 48) {
            val a = (i / 48f) * 6.2831853f
            val on = i / 48f <= shown
            tick.color = if (on) Pal.alpha(accent, 200) else Pal.alpha(Color.WHITE, 36)
            val r1 = r + 8f * d
            val r2 = r + 12f * d
            cv.drawLine(cx + r1 * cos(a), cy + r1 * sin(a), cx + r2 * cos(a), cy + r2 * sin(a), tick)
        }

        rf.set(cx - r, cy - r, cx + r, cy + r)
        track.color = Pal.alpha(Color.WHITE, 22)
        cv.drawCircle(cx, cy, r, track)
        arc.color = accent
        if (shown > 0.004f) cv.drawArc(rf, -90f, 360f * shown, false, arc)

        txt.textSize = 40f * sp
        cv.drawText(level.toString(), cx, cy - (txt.ascent() + txt.descent()) / 2f + 2f * d, txt)
        small.textSize = 9f * sp
        cv.drawText("LEVEL", cx, cy - 30f * d, small)
        if (moving) postInvalidateOnAnimation()
    }
}

// Lencana heksagon. Terbuka = menyala dengan warna aksen, terkunci = redup.
class BadgeView(c: Context, private val accent: Int, private val glyph: String, private val on: Boolean) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((46 * d).toInt(), (46 * d).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - 3f * d
        path.reset()
        for (i in 0 until 6) {
            val a = Math.toRadians((-90 + 60 * i).toDouble())
            val x = cx + r * Math.cos(a).toFloat()
            val y = cy + r * Math.sin(a).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (on) {
            fill.shader = android.graphics.LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                Pal.mix(accent, Color.WHITE, 0.25f), Pal.mix(accent, Color.BLACK, 0.45f), Shader.TileMode.CLAMP
            )
            edge.color = Pal.alpha(Color.WHITE, 150)
        } else {
            fill.shader = null
            fill.color = Pal.TILE
            edge.color = Pal.LINE
        }
        cv.drawPath(path, fill)
        cv.drawPath(path, edge)
        txt.color = if (on) Color.WHITE else Pal.DIM
        txt.textSize = (if (glyph.length > 2) 11f else 14f) * sp
        cv.drawText(glyph, cx, cy - (txt.ascent() + txt.descent()) / 2f, txt)
    }
}
