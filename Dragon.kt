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
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

// Naga mengitari bola energi. Cincin terisi sesuai progres nyata; bola menyala dan tertulis SIAP saat selesai.
// Digerakkan waktu nyata (Choreographer), jadi tetap jalan walau Animation Scale sistem OFF.
class DragonOrb(c: Context, private val accent: Int) : View(c) {
    companion object {
        const val IDLE = 0
        const val RUN = 1
        const val DONE = 2
        private val OK = Color.parseColor("#3DDC97")
    }

    private val d = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private var shown = 0f
    private var ang = 0f
    private var last = 0L
    private var doneAt = 0L
    private var cx = 0f
    private var cy = 0f
    private var rad = 0f

    var state = IDLE
        set(v) {
            if (field != v) {
                field = v
                if (v == RUN) shown = 0f
                if (v == DONE) doneAt = SystemClock.uptimeMillis()
            }
            invalidate()
        }

    var target = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    // Skor kesiapan 0..100 (tampil saat diam); -1 bila belum terhitung.
    var score = -1
        set(v) { field = v; invalidate() }
    var scoreColor = Color.WHITE
        set(v) { field = v; invalidate() }

    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f * d; color = Color.parseColor("#2A2E34")
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f * d; strokeCap = Paint.Cap.ROUND
    }
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    private val flame = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER; color = Color.WHITE
    }
    private val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER
        letterSpacing = 0.15f; color = Color.parseColor("#C4C5C7")
    }
    private val rf = RectF()
    private val path = Path()

    private fun mx(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(a) + (Color.red(b) - Color.red(a)) * k).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * k).toInt(),
            (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).toInt()
        )
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        cx = w / 2f
        cy = h / 2f
        rad = minOf(w, h) / 2f - 6f * d
        if (rad > 0f) {
            orb.shader = RadialGradient(
                cx, cy, rad * 0.44f,
                intArrayOf(mx(accent, Color.WHITE, 0.55f), accent, mx(accent, Color.BLACK, 0.7f)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDetachedFromWindow() {
        last = 0L
        super.onDetachedFromWindow()
    }

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        if (rad <= 0f) return
        val now = SystemClock.uptimeMillis()
        val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
        last = now
        val t = now / 1000f
        val k = minOf(1f, dt * 5f)
        val goal: Float = if (state == RUN) target else if (state == DONE) 1f else if (score >= 0) score / 100f else 0f
        shown += (goal - shown) * k
        val speed: Float = if (state == RUN) 1.6f + 3.2f * shown else if (state == DONE) 0.7f else 0.55f
        ang += speed * dt

        val glow = if (state == IDLE) 0.3f else 0.55f + 0.45f * shown
        val pulse = 1f + 0.035f * sin(t * (2f + 3f * shown))
        val r0 = rad * 0.44f * pulse
        val rr = rad * 0.70f
        val rd = rad * 0.88f
        val good = state == DONE

        // halo + bola
        halo.color = if (good) OK else accent
        halo.strokeWidth = 10f * d
        halo.alpha = (30 + 80 * glow).toInt()
        cv.drawCircle(cx, cy, r0 + 6f * d, halo)
        orb.alpha = (110 + 145 * glow).toInt().coerceIn(0, 255)
        cv.drawCircle(cx, cy, r0, orb)

        // percikan api naik dari bola saat bekerja
        if (state == RUN) {
            for (i in 0..13) {
                val ph = (t * 0.7f + i * 0.0714f) % 1f
                val a = i * 2.399f + t * 0.3f
                val rp = r0 + ph * (rad * 0.70f - r0)
                flame.color = mx(Color.parseColor("#FFD36B"), accent, ph)
                flame.alpha = (230 * (1f - ph)).toInt().coerceIn(0, 255)
                cv.drawCircle(cx + rp * cos(a), cy + rp * sin(a), (1.2f + 1.6f * (1f - ph)) * d, flame)
            }
        }

        // cincin progres
        rf.set(cx - rr, cy - rr, cx + rr, cy + rr)
        cv.drawCircle(cx, cy, rr, track)
        if (shown > 0.004f) {
            arc.color = if (good) OK else if (state == IDLE && score >= 0) scoreColor else accent
            cv.drawArc(rf, -90f, 360f * shown, false, arc)
        }

        // naga: badan dari ekor ke kepala
        val n = 28
        val gap = 0.095f
        val light = mx(accent, Color.WHITE, 0.35f)
        val dark = mx(accent, Color.BLACK, 0.55f)
        for (i in n - 1 downTo 1) {
            val a = ang - i * gap
            val wob = sin(a * 3f + t * 3f) * rad * 0.03f
            val r = rd + wob
            val px = cx + r * cos(a)
            val py = cy + r * sin(a)
            val f = i / n.toFloat()
            val sr = (6.5f - 4.2f * f) * d
            body.color = mx(light, dark, f)
            cv.drawCircle(px, py, sr, body)
            if (i % 3 == 0) {
                val nx = cos(a)
                val ny = sin(a)
                val tx = -ny
                val ty = nx
                path.reset()
                path.moveTo(px - tx * sr * 0.7f + nx * sr * 0.5f, py - ty * sr * 0.7f + ny * sr * 0.5f)
                path.lineTo(px - tx * sr * 0.6f + nx * sr * 1.9f, py - ty * sr * 0.6f + ny * sr * 1.9f)
                path.lineTo(px + tx * sr * 0.7f + nx * sr * 0.5f, py + ty * sr * 0.7f + ny * sr * 0.5f)
                path.close()
                body.color = mx(accent, dark, f)
                cv.drawPath(path, body)
            }
        }

        // kepala
        val ha = ang
        val hw = sin(ha * 3f + t * 3f) * rad * 0.03f
        val hx = cx + (rd + hw) * cos(ha)
        val hy = cy + (rd + hw) * sin(ha)
        cv.save()
        cv.translate(hx, hy)
        cv.rotate(ha * 180f / Math.PI.toFloat() + 90f)
        val u = d
        line.color = mx(accent, Color.WHITE, 0.2f)
        line.strokeWidth = 2.2f * u
        cv.drawLine(-1f * u, -4f * u, -10f * u, -9f * u, line)
        cv.drawLine(-1f * u, 4f * u, -10f * u, 9f * u, line)
        line.strokeWidth = 1.3f * u
        cv.drawLine(7f * u, -2f * u, 15f * u, -7f * u, line)
        cv.drawLine(7f * u, 2f * u, 15f * u, 7f * u, line)
        body.color = mx(accent, Color.WHITE, 0.5f)
        rf.set(-7f * u, -5f * u, 10f * u, 5f * u)
        cv.drawOval(rf, body)
        body.color = Color.parseColor("#101114")
        cv.drawCircle(3f * u, -2.2f * u, 1.6f * u, body)
        body.color = Color.WHITE
        cv.drawCircle(3.4f * u, -2.6f * u, 0.5f * u, body)
        if (state == RUN) {
            for (j in 0..3) {
                val fr = (3.4f - j * 0.7f) * u * (0.8f + 0.2f * sin(t * 30f + j))
                flame.color = mx(Color.parseColor("#FFD36B"), Color.parseColor("#FF5A2A"), j / 3f)
                flame.alpha = 230 - j * 45
                cv.drawCircle((13f + j * 5f) * u, sin(t * 22f + j * 1.7f) * 1.2f * u, fr, flame)
            }
        }
        cv.restore()

        // kilatan saat selesai
        if (good) {
            val el = (now - doneAt) / 1000f
            if (el < 0.9f) {
                val p = el / 0.9f
                halo.color = Color.WHITE
                halo.strokeWidth = 3f * d
                halo.alpha = (200 * (1f - p)).toInt().coerceIn(0, 255)
                cv.drawCircle(cx, cy, r0 + p * (rad - r0), halo)
            }
        }

        // teks tengah
        when (state) {
            RUN -> {
                txt.textSize = 26f * sp
                cv.drawText((shown * 100f).toInt().toString() + "%", cx, cy - (txt.ascent() + txt.descent()) / 2f - 5f * d, txt)
                sub.textSize = 8f * sp
                cv.drawText(if (target < 0.13f) "SCANNING" else "OPTIMIZING", cx, cy + 22f * d, sub)
            }
            DONE -> {
                Ico.draw(cv, Ico.CHECK, cx, cy - 10f * d, 26f * d, Color.WHITE)
                txt.textSize = 15f * sp
                cv.drawText("SIAP", cx, cy + 20f * d, txt)
            }
            else -> {
                if (score >= 0) {
                    txt.textSize = 32f * sp
                    cv.drawText((shown * 100f + 0.5f).toInt().toString(), cx, cy - (txt.ascent() + txt.descent()) / 2f - 5f * d, txt)
                    sub.textSize = 8f * sp
                    cv.drawText("SKOR", cx, cy + 22f * d, sub)
                } else {
                    Ico.draw(cv, Ico.BOLT, cx, cy - 6f * d, 30f * d, Color.WHITE)
                    sub.textSize = 8f * sp
                    cv.drawText("OPTIMIZE", cx, cy + 22f * d, sub)
                }
            }
        }
        postInvalidateOnAnimation()
    }
}
