package com.optimez.riff

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.ScrollView
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Bentuk dengan sudut dipotong miring (chamfer) gaya ROG.
fun chamferPath(
    w: Float, h: Float, c: Float,
    tl: Boolean, tr: Boolean, br: Boolean, bl: Boolean, inset: Float = 0f
): Path {
    val l = inset; val t = inset; val r = w - inset; val b = h - inset
    val p = Path()
    p.moveTo(if (tl) l + c else l, t)
    p.lineTo(if (tr) r - c else r, t)
    if (tr) p.lineTo(r, t + c)
    p.lineTo(r, if (br) b - c else b)
    if (br) p.lineTo(r - c, b)
    p.lineTo(if (bl) l + c else l, b)
    if (bl) p.lineTo(l, b - c)
    p.lineTo(l, if (tl) t + c else t)
    if (tl) p.lineTo(l + c, t)
    p.close()
    return p
}

class Chamfer(
    private val fill: Int,
    private val stroke: Int,
    private val cut: Float,
    private val sw: Float = 1f,
    private val tl: Boolean = true,
    private val br: Boolean = true,
    private val tr: Boolean = false,
    private val bl: Boolean = false
) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c: Canvas) {
        val b = bounds
        val path = chamferPath(b.width().toFloat(), b.height().toFloat(), cut, tl, tr, br, bl, sw / 2f)
        c.save()
        c.translate(b.left.toFloat(), b.top.toFloat())
        p.style = Paint.Style.FILL
        p.color = fill
        c.drawPath(path, p)
        if (stroke != 0) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = sw
            p.color = stroke
            c.drawPath(path, p)
        }
        c.restore()
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

// Bingkai panel: hitam pekat, pola heksagon halus, garis tepi bercahaya yang berdenyut pelan.
class RogFrame(
    c: Context,
    private val tl: Boolean, private val tr: Boolean,
    private val br: Boolean, private val bl: Boolean
) : FrameLayout(c) {
    private val d = c.resources.displayMetrics.density
    private val cut = 18 * d
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5050506") }
    private val hexP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private var pulse = 0f
    private var lastDraw = 0L
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2400
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        addUpdateListener {
            pulse = it.animatedValue as Float
            val n = SystemClock.uptimeMillis()
            if (n - lastDraw >= 50L) { lastDraw = n; invalidate() }   // maks ~20 fps agar ringan
        }
    }

    init {
        setWillNotDraw(false)
        hexP.shader = BitmapShader(hexTile(), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun hexTile(): Bitmap {
        val r = 15 * d
        val tw = Math.ceil((1.732f * r).toDouble()).toInt()
        val th = Math.round(3 * r)
        val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = d
            color = Color.parseColor("#1EFF2D2D")
        }
        val hw = tw.toFloat()
        val rr = th / 3f
        fun hex(cx: Float, cy: Float) {
            val p = Path()
            for (k in 0..5) {
                val a = Math.toRadians(60.0 * k - 30.0)
                val x = cx + rr * cos(a).toFloat()
                val y = cy + rr * sin(a).toFloat()
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            cv.drawPath(p, lp)
        }
        for (x in listOf(-hw, 0f, hw, 2 * hw)) for (y in listOf(0f, th.toFloat())) hex(x, y)
        for (x in listOf(-hw / 2, hw / 2, 3 * hw / 2)) for (y in listOf(-1.5f * rr, 1.5f * rr, 4.5f * rr)) hex(x, y)
        return bmp
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val shape = chamferPath(w, h, cut, tl, tr, br, bl, 1.5f * d)
        cv.drawPath(shape, fillP)
        cv.save()
        cv.clipPath(shape)
        cv.drawRect(0f, 0f, w, h, hexP)
        cv.restore()
        edgeP.strokeWidth = 5 * d
        edgeP.color = Color.argb((28 + 55 * pulse).toInt(), 255, 45, 45)
        cv.drawPath(shape, edgeP)
        edgeP.strokeWidth = 1.2f * d
        edgeP.color = Color.argb((150 + 105 * pulse).toInt(), 255, 59, 59)
        cv.drawPath(shape, edgeP)
        super.onDraw(cv)
    }
}

class MaxHeightScroll(c: Context, private val maxH: Int) : ScrollView(c) {
    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
    }
}

// Grafik garis kecil (30 titik terakhir).
class LineGraph(c: Context) : View(c) {
    private val n = 30
    private val data = FloatArray(n)
    private var count = 0
    private val d = c.resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * d
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FF3B3B")
    }
    private val area = Paint(Paint.ANTI_ALIAS_FLAG)

    fun push(v: Float) {
        if (count < n) { data[count++] = v }
        else { System.arraycopy(data, 1, data, 0, n - 1); data[n - 1] = v }
        invalidate()
    }

    override fun onDraw(cv: Canvas) {
        if (count < 2) return
        val w = width.toFloat(); val h = height.toFloat()
        var mn = data[0]; var mx = data[0]
        for (i in 0 until count) { mn = min(mn, data[i]); mx = max(mx, data[i]) }
        if (mx - mn < 1f) mx = mn + 1f
        val path = Path(); val fillPath = Path()
        for (i in 0 until count) {
            val x = w * i / (n - 1)
            val y = h - 2 * d - (data[i] - mn) / (mx - mn) * (h - 4 * d)
            if (i == 0) { path.moveTo(x, y); fillPath.moveTo(x, h); fillPath.lineTo(x, y) }
            else { path.lineTo(x, y); fillPath.lineTo(x, y) }
        }
        fillPath.lineTo(w * (count - 1) / (n - 1), h)
        fillPath.close()
        area.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#55FF3B3B"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        cv.drawPath(fillPath, area)
        cv.drawPath(path, line)
    }
}

// Bubble: garis merah tipis di tepi layar. Lebar jendela membesar saat disentuh dan
// bentuknya berubah jadi tab ROG (lebar jendela itu sendiri yang menentukan tampilan).
class EdgeTab(c: Context, private val onRight: Boolean) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val logo = c.getDrawable(R.drawable.ic_logo)?.mutate()

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val e = ((w - 14 * d) / (30 * d)).coerceIn(0f, 1f)
        val lw = 3 * d
        if (e > 0.02f) {
            val path = chamferPath(w, h, 10 * d, onRight, !onRight, !onRight, onRight, d)
            p.style = Paint.Style.FILL
            p.color = Color.argb((238 * e).toInt(), 12, 8, 10)
            cv.drawPath(path, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.5f * d
            p.color = Color.argb((255 * e).toInt(), 255, 59, 59)
            cv.drawPath(path, p)
            logo?.let {
                val s = (22 * d).toInt()
                val cx = (w / 2).toInt(); val cy = (h / 2).toInt()
                it.setBounds(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
                it.alpha = (255 * e).toInt()
                it.draw(cv)
            }
        }
        p.style = Paint.Style.FILL
        p.color = Color.argb(70, 255, 45, 45)
        if (onRight) cv.drawRect(w - lw * 3, 0f, w, h, p) else cv.drawRect(0f, 0f, lw * 3, h, p)
        p.color = Color.parseColor("#FF3B3B")
        if (onRight) cv.drawRect(w - lw, 0f, w, h, p) else cv.drawRect(0f, 0f, lw, h, p)
    }
}
