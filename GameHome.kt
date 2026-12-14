package com.optimez.riff

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow

// Komponen layar utama Game Space. Semua animasi digerakkan oleh waktu nyata / posisi gulir,
// bukan ValueAnimator, jadi tetap hidup walau "Animation Scale" sistem sudah OFF.

private val C_TILE = Color.parseColor("#22252A")
private val C_LINE = Color.parseColor("#30343A")
private val C_DIM = Color.parseColor("#96999F")
private val C_SOFT = Color.parseColor("#C4C5C7")
private val C_GREEN = Color.parseColor("#3DDC97")
private val C_AMBER = Color.parseColor("#FFA93B")

private fun mix(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    return Color.argb(
        (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).toInt(),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
    )
}

private fun roundBg(fill: Int, stroke: Int, r: Float, sw: Float): GradientDrawable = GradientDrawable().apply {
    cornerRadius = r
    setColor(fill)
    if (stroke != 0) setStroke(sw.toInt().coerceAtLeast(1), stroke)
}

// ---------------------------------------------------------------- Ikon garis minimalis
object Ico {
    const val PLAY = 0
    const val BOLT = 1
    const val TRASH = 2
    const val LOG = 3
    const val ANIM = 4
    const val LAYERS = 5
    const val PULSE = 6
    const val CHIP = 7
    const val TEMP = 8
    const val DRIVE = 9
    const val CHECK = 10
    const val CROSS = 11
    const val ALERT = 12
    const val DASH = 13

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rf = RectF()

    // Gambar ikon pada kotak size x size dengan pusat (cx, cy). Hanya dari thread UI.
    fun draw(cv: Canvas, kind: Int, cx: Float, cy: Float, size: Float, color: Int) {
        val s = size / 24f
        cv.save()
        cv.translate(cx - size / 2f, cy - size / 2f)
        cv.scale(s, s)
        p.shader = null
        p.color = color
        p.strokeWidth = 1.8f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.style = Paint.Style.STROKE
        path.reset()
        when (kind) {
            PLAY -> {
                path.moveTo(8f, 5.5f); path.lineTo(18.5f, 12f); path.lineTo(8f, 18.5f); path.close()
                p.style = Paint.Style.FILL_AND_STROKE
                p.strokeWidth = 1.4f
                cv.drawPath(path, p)
            }
            BOLT -> {
                path.moveTo(13f, 3f); path.lineTo(5f, 13.5f); path.lineTo(11f, 13.5f)
                path.lineTo(10f, 21f); path.lineTo(19f, 10f); path.lineTo(13f, 10f); path.close()
                cv.drawPath(path, p)
            }
            TRASH -> {
                cv.drawLine(4f, 7f, 20f, 7f, p)
                path.moveTo(9f, 7f); path.lineTo(9f, 4.5f); path.lineTo(15f, 4.5f); path.lineTo(15f, 7f)
                path.moveTo(6f, 7f); path.lineTo(7f, 20f); path.lineTo(17f, 20f); path.lineTo(18f, 7f)
                cv.drawPath(path, p)
                cv.drawLine(10f, 11f, 10f, 16f, p)
                cv.drawLine(14f, 11f, 14f, 16f, p)
            }
            LOG -> {
                cv.drawRoundRect(4f, 4f, 20f, 20f, 3f, 3f, p)
                cv.drawLine(8f, 9f, 16f, 9f, p)
                cv.drawLine(8f, 13f, 16f, 13f, p)
                cv.drawLine(8f, 17f, 12f, 17f, p)
            }
            ANIM -> {
                cv.drawCircle(12f, 12f, 8f, p)
                cv.drawLine(6.4f, 17.6f, 17.6f, 6.4f, p)
            }
            LAYERS -> {
                path.moveTo(12f, 3.5f); path.lineTo(20f, 8f); path.lineTo(12f, 12.5f); path.lineTo(4f, 8f); path.close()
                path.moveTo(4f, 12f); path.lineTo(12f, 16.5f); path.lineTo(20f, 12f)
                path.moveTo(4f, 16f); path.lineTo(12f, 20.5f); path.lineTo(20f, 16f)
                cv.drawPath(path, p)
            }
            PULSE -> {
                path.moveTo(3f, 12f); path.lineTo(7.5f, 12f); path.lineTo(10f, 5.5f)
                path.lineTo(14f, 18.5f); path.lineTo(16.5f, 12f); path.lineTo(21f, 12f)
                cv.drawPath(path, p)
            }
            CHIP -> {
                cv.drawRoundRect(7f, 7f, 17f, 17f, 2f, 2f, p)
                for (x in floatArrayOf(10f, 14f)) {
                    cv.drawLine(x, 7f, x, 4f, p); cv.drawLine(x, 17f, x, 20f, p)
                    cv.drawLine(7f, x, 4f, x, p); cv.drawLine(17f, x, 20f, x, p)
                }
            }
            TEMP -> {
                cv.drawLine(10f, 5.5f, 10f, 14.2f, p)
                cv.drawLine(14f, 5.5f, 14f, 14.2f, p)
                rf.set(10f, 3.5f, 14f, 7.5f)
                cv.drawArc(rf, 180f, 180f, false, p)
                cv.drawCircle(12f, 17f, 3.4f, p)
                cv.drawLine(12f, 9f, 12f, 16f, p)
            }
            DRIVE -> {
                path.moveTo(5f, 13f); path.lineTo(7.5f, 5.5f); path.lineTo(16.5f, 5.5f); path.lineTo(19f, 13f)
                cv.drawPath(path, p)
                cv.drawRoundRect(4f, 13f, 20f, 19f, 2.5f, 2.5f, p)
                cv.drawLine(8f, 16f, 11f, 16f, p)
            }
            CHECK -> {
                path.moveTo(5f, 12.5f); path.lineTo(10f, 17.5f); path.lineTo(19f, 7f)
                cv.drawPath(path, p)
            }
            CROSS -> {
                cv.drawLine(6f, 6f, 18f, 18f, p)
                cv.drawLine(18f, 6f, 6f, 18f, p)
            }
            ALERT -> {
                cv.drawCircle(12f, 12f, 9f, p)
                cv.drawLine(12f, 7.5f, 12f, 13f, p)
                cv.drawLine(12f, 16.4f, 12f, 16.5f, p)
            }
            DASH -> cv.drawLine(7f, 12f, 17f, 12f, p)
        }
        cv.restore()
    }
}

class IconView(c: Context, private val kind: Int, tint: Int) : View(c) {
    var tint: Int = tint
        set(v) { field = v; invalidate() }

    override fun onDraw(cv: Canvas) {
        Ico.draw(cv, kind, width / 2f, height / 2f, min(width, height).toFloat(), tint)
    }
}

// ---------------------------------------------------------------- Status tiap fitur
class StatusIcon(c: Context, private val accent: Int) : View(c) {
    var state: Optimizer.St = Optimizer.St.WAIT
        set(v) { field = v; invalidate() }

    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
        strokeCap = Paint.Cap.ROUND
    }
    private val rf = RectF()

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val sz = min(width, height).toFloat()
        val r = sz * 0.34f
        when (state) {
            Optimizer.St.WAIT -> {
                p.color = Color.parseColor("#3A3E45")
                cv.drawCircle(cx, cy, r, p)
            }
            Optimizer.St.RUN -> {
                p.color = Color.parseColor("#2C3036")
                cv.drawCircle(cx, cy, r, p)
                p.color = accent
                rf.set(cx - r, cy - r, cx + r, cy + r)
                val ang = (SystemClock.uptimeMillis() % 900L) / 900f * 360f
                cv.drawArc(rf, ang, 100f, false, p)
                postInvalidateOnAnimation()
            }
            Optimizer.St.OK -> Ico.draw(cv, Ico.CHECK, cx, cy, sz * 0.82f, C_GREEN)
            Optimizer.St.PART -> Ico.draw(cv, Ico.ALERT, cx, cy, sz * 0.82f, C_AMBER)
            Optimizer.St.SKIP -> Ico.draw(cv, Ico.DASH, cx, cy, sz * 0.82f, C_DIM)
            Optimizer.St.FAIL -> Ico.draw(cv, Ico.CROSS, cx, cy, sz * 0.82f, accent)
        }
    }
}

class FeatureRow(
    c: Context, kind: Int, title: String, private val idle: String, private val accent: Int
) : LinearLayout(c) {
    private val sub: TextView
    private val st: StatusIcon

    init {
        val d = c.resources.displayMetrics.density
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding((14 * d).toInt(), (11 * d).toInt(), (14 * d).toInt(), (11 * d).toInt())

        val box = FrameLayout(c)
        box.background = roundBg(C_TILE, C_LINE, 12 * d, d)
        val ic = IconView(c, kind, Color.WHITE)
        box.addView(ic, FrameLayout.LayoutParams((18 * d).toInt(), (18 * d).toInt(), Gravity.CENTER))
        addView(box, LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()))

        val col = LinearLayout(c)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding((12 * d).toInt(), 0, (8 * d).toInt(), 0)
        val t = TextView(c)
        t.text = title; t.textSize = 13f; t.setTextColor(Color.WHITE); t.typeface = Typeface.DEFAULT_BOLD
        sub = TextView(c)
        sub.text = idle; sub.textSize = 10f; sub.setTextColor(C_DIM); sub.typeface = Typeface.MONOSPACE
        sub.maxLines = 2; sub.ellipsize = TextUtils.TruncateAt.END
        col.addView(t)
        col.addView(sub)
        addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        st = StatusIcon(c, accent)
        addView(st, LinearLayout.LayoutParams((24 * d).toInt(), (24 * d).toInt()))
    }

    fun set(s: Optimizer.St, detail: String?) {
        st.state = s
        sub.text = if (detail.isNullOrEmpty()) idle else detail
        sub.setTextColor(
            when (s) {
                Optimizer.St.OK -> C_GREEN
                Optimizer.St.PART -> C_AMBER
                Optimizer.St.FAIL -> accent
                Optimizer.St.RUN -> C_SOFT
                else -> C_DIM
            }
        )
    }
}

// ---------------------------------------------------------------- Tile info (FPS / RAM / suhu / penyimpanan)
class InfoTile(c: Context, kind: Int, label: String, withMeter: Boolean) : LinearLayout(c) {
    val value: TextView
    val sub: TextView
    val meter: Meter?

    init {
        val d = c.resources.displayMetrics.density
        orientation = LinearLayout.VERTICAL
        setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#1C1F24"), Color.parseColor("#191B1F"))
        ).apply {
            cornerRadius = 16 * d
            setStroke(d.toInt().coerceAtLeast(1), C_LINE)
        }
        val head = LinearLayout(c)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(IconView(c, kind, C_DIM), LinearLayout.LayoutParams((15 * d).toInt(), (15 * d).toInt()))
        val l = TextView(c)
        l.text = label; l.textSize = 9f; l.setTextColor(C_DIM); l.typeface = Typeface.MONOSPACE
        l.letterSpacing = 0.14f
        l.setPadding((7 * d).toInt(), 0, 0, 0)
        head.addView(l)
        addView(head)

        value = TextView(c)
        value.text = "--"; value.textSize = 20f; value.setTextColor(Color.WHITE); value.typeface = Typeface.DEFAULT_BOLD
        value.setPadding(0, (6 * d).toInt(), 0, 0)
        addView(value)

        sub = TextView(c)
        sub.text = ""; sub.textSize = 10f; sub.setTextColor(C_DIM)
        sub.maxLines = 1; sub.ellipsize = TextUtils.TruncateAt.END
        sub.setPadding(0, (1 * d).toInt(), 0, (6 * d).toInt())
        addView(sub)

        if (withMeter) {
            val m = Meter(c)
            meter = m
            addView(m, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (5 * d).toInt()))
        } else meter = null
    }
}

// ---------------------------------------------------------------- Titik indikator carousel
class CarouselDots(c: Context, private val accent: Int) : View(c) {
    var count = 0
        set(v) { field = v; invalidate() }
    var pos = 0f
        set(v) { field = v; invalidate() }

    private val d = c.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rf = RectF()
    private val off = Color.parseColor("#3A3E45")

    override fun onDraw(cv: Canvas) {
        if (count <= 1 || count > 9) return
        val dot = 6 * d
        val wide = 18 * d
        val gap = 6 * d
        var total = gap * (count - 1)
        for (i in 0 until count) total += dot + (wide - dot) * (1f - min(1f, abs(pos - i)))
        var x = (width - total) / 2f
        val cy = height / 2f
        for (i in 0 until count) {
            val t = 1f - min(1f, abs(pos - i))
            val w = dot + (wide - dot) * t
            p.color = mix(off, accent, t)
            rf.set(x, cy - dot / 2f, x + w, cy + dot / 2f)
            cv.drawRoundRect(rf, dot / 2f, dot / 2f, p)
            x += w + gap
        }
    }
}

// ---------------------------------------------------------------- Carousel game
// Geser mulus, snap ke tengah, kartu terpilih membesar (scale) dan bercahaya.
class GameCarousel(c: Context, private val accent: Int) : HorizontalScrollView(c) {
    class Item(val pkg: String, val name: String, val icon: Drawable?, val isGame: Boolean)

    private val d = c.resources.displayMetrics.density
    private val itemW = (112 * d).toInt()
    private val itemH = (148 * d).toInt()
    private val gap = (10 * d).toInt()
    private val step: Int get() = itemW + gap
    private val slop = ViewConfiguration.get(c).scaledTouchSlop
    private val row = LinearLayout(c)
    private val cards = ArrayList<View>()
    private var items: List<Item> = emptyList()
    private var pendingIdx = 0
    private var needSettle = false
    private var ready = false
    private var flung = false
    private var downX = 0f
    private var downY = 0f

    var selected = -1
        private set
    var onSelect: ((Int, Item) -> Unit)? = null
    var onPos: ((Float) -> Unit)? = null

    // animasi snap berbasis waktu (tidak bergantung pada skala animasi sistem)
    private var sFrom = 0
    private var sTo = 0
    private var sStart = 0L
    private var sDur = 1L
    private val snapRun = object : Runnable {
        override fun run() {
            val t = ((SystemClock.uptimeMillis() - sStart).toFloat() / sDur).coerceIn(0f, 1f)
            val e = 1f - (1f - t).pow(3)
            scrollTo((sFrom + (sTo - sFrom) * e).toInt(), 0)
            if (t < 1f) postOnAnimation(this)
        }
    }

    init {
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        clipChildren = false
        clipToPadding = false
        row.orientation = LinearLayout.HORIZONTAL
        row.clipChildren = false
        row.clipToPadding = false
        row.gravity = Gravity.CENTER_VERTICAL
        addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    fun viewHeight(): Int = itemH + (10 * d).toInt()

    fun setItems(list: List<Item>, selPkg: String?) {
        removeCallbacks(snapRun)
        items = list
        row.removeAllViews()
        cards.clear()
        ready = false
        selected = -1
        list.forEachIndexed { i, item ->
            val v = buildCard(item)
            v.scaleX = 0.8f; v.scaleY = 0.8f; v.alpha = 0.45f
            v.setOnClickListener { snapTo(i) }
            val lp = LinearLayout.LayoutParams(itemW, itemH)
            if (i > 0) lp.leftMargin = gap
            row.addView(v, lp)
            cards.add(v)
        }
        val idx = list.indexOfFirst { it.pkg == selPkg }
        pendingIdx = if (idx < 0) 0 else idx
        needSettle = true
        requestLayout()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val pad = ((w - itemW) / 2).coerceAtLeast(0)
        if (row.paddingLeft != pad) row.setPadding(pad, 0, pad, 0)
        super.onMeasure(wSpec, hSpec)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (ow != w && items.isNotEmpty()) {
            pendingIdx = if (selected >= 0) selected else pendingIdx
            needSettle = true
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (needSettle && width > 0) {
            needSettle = false
            if (items.isEmpty()) { ready = true; return }
            scrollTo(pendingIdx.coerceIn(0, items.size - 1) * step, 0)
            ready = true
            applySelection(pendingIdx.coerceIn(0, items.size - 1), true)
            updateScales(true)
            onPos?.invoke(scrollX / step.toFloat())
        }
    }

    private fun nearest(): Int =
        Math.round(scrollX / step.toFloat()).coerceIn(0, (items.size - 1).coerceAtLeast(0))

    fun snapTo(i: Int) {
        if (items.isEmpty()) return
        val to = i.coerceIn(0, items.size - 1) * step
        removeCallbacks(snapRun)
        if (scrollX == to) return
        sFrom = scrollX
        sTo = to
        sStart = SystemClock.uptimeMillis()
        sDur = (230 + 80 * min(abs(to - sFrom) / step.toFloat(), 3f)).toLong()
        postOnAnimation(snapRun)
    }

    override fun fling(velocityX: Int) {
        // Tidak memakai fling bawaan: pilih kartu tujuan dari kecepatan, lalu geser mulus ke sana.
        flung = true
        val cur = scrollX / step.toFloat()
        val target = Math.round(cur + (velocityX / 2400f).coerceIn(-2.4f, 2.4f))
        snapTo(target)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y
                flung = false
                removeCallbacks(snapRun)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = abs(ev.x - downX)
                if (dx > slop && dx > abs(ev.y - downY)) parent?.requestDisallowInterceptTouchEvent(true)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val r = super.onTouchEvent(ev)
        if ((ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) && !flung) {
            snapTo(nearest())
        }
        return r
    }

    override fun onScrollChanged(l: Int, t: Int, ol: Int, ot: Int) {
        super.onScrollChanged(l, t, ol, ot)
        if (items.isEmpty()) return
        updateScales(false)
        if (ready) {
            applySelection(nearest(), false)
            onPos?.invoke(l / step.toFloat())
        }
    }

    private fun updateScales(full: Boolean) {
        if (cards.isEmpty()) return
        val pos = if (ready) scrollX / step.toFloat() else pendingIdx.toFloat()
        val from = if (full) 0 else (pos.toInt() - 2).coerceAtLeast(0)
        val to = if (full) cards.size - 1 else (pos.toInt() + 3).coerceAtMost(cards.size - 1)
        for (i in from..to) {
            val x = min(1f, abs(pos - i))
            val t = 1f - x * x * (3f - 2f * x)
            val v = cards[i]
            val sc = 0.80f + 0.20f * t
            v.scaleX = sc
            v.scaleY = sc
            v.alpha = 0.45f + 0.55f * t
        }
    }

    private fun applySelection(idx: Int, silent: Boolean) {
        if (idx == selected || idx !in items.indices) return
        selected = idx
        cards.forEachIndexed { i, v -> v.background = cardBg(i == idx) }
        if (!silent) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onSelect?.invoke(idx, items[idx])
    }

    private fun cardBg(sel: Boolean): GradientDrawable {
        val top = Color.parseColor("#23262C")
        val bot = Color.parseColor("#1A1C20")
        return if (sel) {
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(mix(top, accent, 0.20f), mix(bot, accent, 0.07f))
            ).apply { cornerRadius = 22 * d; setStroke((1.5f * d).toInt().coerceAtLeast(1), accent) }
        } else {
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bot)).apply {
                cornerRadius = 22 * d
                setStroke(d.toInt().coerceAtLeast(1), C_LINE)
            }
        }
    }

    private fun buildCard(item: Item): View {
        val ctx = context
        val f = LinearLayout(ctx)
        f.orientation = LinearLayout.VERTICAL
        f.gravity = Gravity.CENTER_HORIZONTAL
        f.setPadding((8 * d).toInt(), (16 * d).toInt(), (8 * d).toInt(), (12 * d).toInt())
        f.background = cardBg(false)

        val iv = ImageView(ctx)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        if (item.icon != null) iv.setImageDrawable(item.icon) else iv.setImageResource(R.drawable.ic_logo)
        iv.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) {
                o.setRoundRect(0, 0, v.width, v.height, 16 * d)
            }
        }
        iv.clipToOutline = true
        f.addView(iv, LinearLayout.LayoutParams((64 * d).toInt(), (64 * d).toInt()))

        val nm = TextView(ctx)
        nm.text = item.name; nm.textSize = 12f; nm.setTextColor(Color.WHITE); nm.typeface = Typeface.DEFAULT_BOLD
        nm.gravity = Gravity.CENTER; nm.maxLines = 2; nm.ellipsize = TextUtils.TruncateAt.END
        nm.setPadding(0, (10 * d).toInt(), 0, 0)
        f.addView(nm, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val tg = TextView(ctx)
        tg.text = if (item.isGame) "GAME" else "APP"
        tg.textSize = 8f; tg.setTextColor(C_DIM); tg.typeface = Typeface.MONOSPACE
        tg.letterSpacing = 0.16f; tg.gravity = Gravity.CENTER
        tg.setPadding(0, (6 * d).toInt(), 0, 0)
        f.addView(tg, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return f
    }
}

// ---------------------------------------------------------------- Tombol OPTIMIZE NOW (animasi scanning)
class OptimizeButton(c: Context, private val accent: Int) : View(c) {
    companion object {
        const val IDLE = 0
        const val RUN = 1
        const val DONE = 2
    }

    var state = IDLE
        set(v) {
            field = v
            if (v == RUN) { shown = 0f }
            lastT = SystemClock.uptimeMillis()
            invalidate()
        }
    var text = "OPTIMIZE NOW"
        set(v) { field = v; invalidate() }
    var icon = Ico.BOLT
    var target = 0f             // progres nyata 0..1
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var lastT = 0L
    private val rf = RectF()
    private val clip = Path()
    private val accentDark = mix(accent, Color.BLACK, 0.38f)
    private val sweepW = 90 * d
    private val fillIdle = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillRun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D1F24") }
    private val fillDone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#17241F") }
    private val prog = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d }
    private val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.12f
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val r = 16 * d
        rf.set(0f, 0f, w.toFloat(), h.toFloat())
        clip.reset()
        clip.addRoundRect(rf, r, r, Path.Direction.CW)
        val grad = LinearGradient(0f, 0f, w.toFloat(), 0f, accentDark, accent, Shader.TileMode.CLAMP)
        fillIdle.shader = grad
        prog.shader = grad
        sheen.shader = LinearGradient(
            0f, 0f, 0f, h * 0.55f, Color.argb(40, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        sweepP.shader = LinearGradient(
            0f, 0f, sweepW, 0f,
            intArrayOf(Color.TRANSPARENT, Color.argb(80, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = 16 * d
        val now = SystemClock.uptimeMillis()
        val dt = (now - lastT).coerceIn(0L, 64L)
        lastT = now
        var iconColor = Color.WHITE

        when (state) {
            IDLE -> {
                cv.drawRoundRect(rf, r, r, fillIdle)
                cv.save()
                cv.clipPath(clip)
                cv.drawRect(0f, 0f, w, h * 0.55f, sheen)
                cv.restore()
            }
            RUN -> {
                shown += (target - shown) * (1f - exp(-dt.toFloat() / 140f))
                if (abs(target - shown) < 0.002f) shown = target
                cv.drawRoundRect(rf, r, r, fillRun)
                cv.save()
                cv.clipPath(clip)
                cv.save()
                cv.clipRect(0f, 0f, w * shown, h)
                cv.drawRect(0f, 0f, w, h, prog)
                cv.restore()
                // garis pemindai bergerak
                val f = (now % 1250L) / 1250f
                cv.save()
                cv.translate(-sweepW + (w + 2 * sweepW) * f, 0f)
                cv.drawRect(0f, 0f, sweepW, h, sweepP)
                cv.restore()
                cv.restore()
                line.color = mix(accent, Color.BLACK, 0.2f)
                cv.drawRoundRect(d, d, w - d, h - d, r, r, line)
                postInvalidateOnAnimation()
            }
            else -> {
                cv.drawRoundRect(rf, r, r, fillDone)
                line.color = Color.parseColor("#2E7F5E")
                cv.drawRoundRect(d, d, w - d, h - d, r, r, line)
                iconColor = C_GREEN
            }
        }

        tx.textSize = 14f * sp
        tx.color = if (state == DONE) C_GREEN else Color.WHITE
        val tw = tx.measureText(text)
        val isz = 20 * d
        val total = isz + 10 * d + tw
        val sx = (w - total) / 2f
        Ico.draw(cv, if (state == DONE) Ico.CHECK else icon, sx + isz / 2f, h / 2f, isz, iconColor)
        val fm = tx.fontMetrics
        cv.drawText(text, sx + isz + 10 * d, h / 2f - (fm.ascent + fm.descent) / 2f, tx)
    }
}


// ---------------------------------------------------------------- Cincin skor performa (v7.3)
// Skor 0..100 dihitung dari RAM bebas, suhu baterai, dan ruang penyimpanan (nilai nyata).
// Animasi digerakkan waktu nyata, jadi tetap hidup walau Animation Scale OFF.
class ScoreRing(c: Context, private val accent: Int) : View(c) {
    var score = 0
        set(v) { field = v.coerceIn(0, 100); invalidate() }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var lastT = 0L
    private val rf = RectF()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = C_LINE }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.WHITE }
    private val cap = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER; color = C_DIM; letterSpacing = 0.15f }

    private fun colorFor(s: Float): Int =
        if (s >= 50f) mix(C_AMBER, C_GREEN, (s - 50f) / 30f) else mix(accent, C_AMBER, s / 50f)

    override fun onDraw(cv: Canvas) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastT == 0L) 16L else (now - lastT).coerceIn(0L, 64L)
        lastT = now
        shown += (score - shown) * (1f - exp(-dt.toFloat() / 380f))
        if (abs(score - shown) < 0.15f) shown = score.toFloat()

        val w = width.toFloat()
        val h = height.toFloat()
        val sw = 9f * d
        val cx = w / 2f
        val cy = h / 2f
        val r = min(w, h) / 2f - sw * 1.2f
        rf.set(cx - r, cy - r, cx + r, cy + r)
        track.strokeWidth = sw
        arc.strokeWidth = sw
        glow.strokeWidth = sw * 2.2f
        cv.drawArc(rf, 0f, 360f, false, track)

        val col = colorFor(shown)
        val sweep = 360f * shown / 100f
        if (sweep > 0.5f) {
            glow.color = Color.argb(46, Color.red(col), Color.green(col), Color.blue(col))
            arc.color = col
            cv.drawArc(rf, -90f, sweep, false, glow)
            cv.drawArc(rf, -90f, sweep, false, arc)
        }
        // titik cahaya yang mengorbit
        val ang = Math.toRadians(((now % 4200L) / 4200.0) * 360.0 - 90.0)
        dot.alpha = 150
        cv.drawCircle(cx + (r * Math.cos(ang)).toFloat(), cy + (r * Math.sin(ang)).toFloat(), 2.2f * d, dot)

        num.textSize = 30f * sp
        val fm = num.fontMetrics
        cv.drawText(Math.round(shown).toString(), cx, cy - (fm.ascent + fm.descent) / 2f - 2f * d, num)
        cap.textSize = 8f * sp
        cv.drawText("SKOR", cx, cy + 22f * d, cap)

        postInvalidateDelayed(33)
    }
}
