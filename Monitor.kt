package com.optimez.riff

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

// Grafik garis halus dengan area gradien. Menyimpan 60 titik terakhir.
class Spark(c: Context, private val color: Int) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val cap = 60
    private val v = ArrayList<Float>()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.2f * d
        strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grid = Paint().apply { strokeWidth = d }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val area = Path()

    // Skala tetap (lo..hi) bila auto = false; bila auto = true skala mengikuti data dengan rentang minimal minSpan.
    var lo = 0f
    var hi = 100f
    var auto = false
    var minSpan = 1f

    fun push(x: Float) {
        v.add(x)
        if (v.size > cap) v.removeAt(0)
        invalidate()
    }

    fun min(): Float? = if (v.isEmpty()) null else v.minOrNull()
    fun max(): Float? = if (v.isEmpty()) null else v.maxOrNull()
    fun avg(): Float? = if (v.isEmpty()) null else (v.sum() / v.size)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        fill.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(), Pal.alpha(color, 110), Pal.alpha(color, 0), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        grid.color = Pal.alpha(Color.WHITE, 16)
        for (i in 1..3) cv.drawLine(0f, h * i / 4f, w, h * i / 4f, grid)
        val n = v.size
        if (n < 2) return

        var a = lo
        var b = hi
        if (auto) {
            val mn = v.minOrNull() ?: 0f
            val mx = v.maxOrNull() ?: 1f
            val span = maxOf(mx - mn, minSpan)
            val mid = (mx + mn) / 2f
            a = mid - span * 0.6f
            b = mid + span * 0.6f
        }
        if (b <= a) b = a + 1f
        val pad = 6f * d
        val step = w / (cap - 1).toFloat()

        path.reset()
        for (i in 0 until n) {
            val x = w - (n - 1 - i) * step
            val y = h - pad - ((v[i] - a) / (b - a)).coerceIn(0f, 1f) * (h - 2f * pad)
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                val px = w - (n - i) * step
                val py = h - pad - ((v[i - 1] - a) / (b - a)).coerceIn(0f, 1f) * (h - 2f * pad)
                val mx = (px + x) / 2f
                path.cubicTo(mx, py, mx, y, x, y)
            }
        }
        area.set(path)
        area.lineTo(w, h)
        area.lineTo(w - (n - 1) * step, h)
        area.close()
        cv.drawPath(area, fill)
        line.color = color
        cv.drawPath(path, line)

        val ly = h - pad - ((v[n - 1] - a) / (b - a)).coerceIn(0f, 1f) * (h - 2f * pad)
        dot.color = Pal.alpha(color, 60)
        cv.drawCircle(w, ly, 7f * d, dot)
        dot.color = Color.WHITE
        cv.drawCircle(w, ly, 3f * d, dot)
    }
}

// Saran pintar berbasis aturan dari kondisi nyata perangkat. Tingkat: 0 normal, 1 perhatian, 2 bahaya.
object Insight {
    class Tip(val level: Int, val text: String)

    @Suppress("DEPRECATION")
    fun build(c: Context): List<Tip> {
        val out = ArrayList<Tip>()
        if (!Sh.ready()) out.add(Tip(1, "Shizuku belum aktif. Fitur sistem lanjutan memerlukan Shizuku; pemantauan dasar tetap berjalan."))

        val total = Act.totalMb(c).coerceAtLeast(1L)
        val freePct = Act.freeMb(c) * 100f / total
        if (freePct < 12f) out.add(Tip(2, String.format(Locale.US, "RAM tersisa %.0f%%. Jalankan OPTIMIZE NOW sebelum main.", freePct)))
        else if (freePct < 22f) out.add(Tip(1, String.format(Locale.US, "RAM bebas %.0f%%. Cukup, tapi OPTIMIZE NOW akan melegakan.", freePct)))

        val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val raw = b?.getIntExtra("temperature", 0) ?: 0
        val lvl = b?.getIntExtra("level", -1) ?: -1
        val scl = b?.getIntExtra("scale", 100) ?: 100
        val plug = (b?.getIntExtra("plugged", 0) ?: 0) != 0
        if (raw > 0) {
            val t = raw / 10f
            if (t >= 43f) out.add(Tip(2, String.format(Locale.US, "Suhu %.1f°C tinggi. Pilih profil HEMAT dan istirahatkan HP.", t)))
            else if (t >= 38f) out.add(Tip(1, String.format(Locale.US, "Suhu %.1f°C mulai hangat. Hindari TURBO terlalu lama.", t)))
        }
        if (lvl >= 0 && scl > 0) {
            val pct = lvl * 100 / scl
            if (!plug && pct < 20) out.add(Tip(1, "Baterai $pct%. Profil TURBO boros; colok charger atau pakai HEMAT."))
        }

        val st = Dev.storage()
        if (st != null && st.free.toFloat() / st.total < 0.10f) {
            out.add(Tip(1, "Penyimpanan tinggal " + Fmt.gb(st.free) + ". Bersihkan sampah lewat OPTIMIZE NOW."))
        }
        if (!GS.enabled(c)) out.add(Tip(1, "Game Space otomatis mati. Aktifkan di Setelan agar overlay muncul sendiri."))

        if (out.isEmpty()) out.add(Tip(0, "Semua normal. Perangkat siap dipakai bermain."))
        return out
    }
}

// Halaman MONITOR: grafik live RAM, CPU, suhu, ping, baterai + saran pintar + laporan sesi.
class MonitorPage(private val c: Context, private val accent: Int) {
    private class Card(val value: TextView, val sub: TextView, val spark: Spark, val stat: TextView)

    private val ui = Handler(Looper.getMainLooper())
    private val busy = AtomicBoolean(false)
    private var running = false
    private var n = 0

    private val cardHolders = ArrayList<Triple<String, Int, Card>>()

    private val ramC = makeCard("RAM TERPAKAI", Pal.mix(accent, Color.parseColor("#4B91F1"), 0.7f), 0f, 100f, false)
    private val cpuC = makeCard("CPU CLOCK", Pal.mix(accent, Color.parseColor("#A47AF5"), 0.7f), 0f, 3500f, true)
    private val tmpC = makeCard("SUHU BATERAI", Pal.AMBER, 20f, 50f, false)
    private val pngC = makeCard("NETWORK LATENCY", Pal.GREEN, 0f, 200f, true)
    private val batC = makeCard("BATERAI", Pal.mix(accent, Pal.GREEN, 0.5f), 0f, 100f, false)
    private val tipBox = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
    private val sessBox = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }

    val view: View

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            sample()
            ui.postDelayed(this, 1000)
        }
    }

    private fun makeCard(label: String, col: Int, lo: Float, hi: Float, auto: Boolean): Card {
        val spark = Spark(c, col).apply {
            this.lo = lo
            this.hi = hi
            this.auto = auto
            this.minSpan = if (hi > 1000f) 400f else 20f
        }
        val value = Ui.tv(c, "--", 22f, Color.WHITE, bold = true)
        val sub = Ui.tv(c, "", 10f, Pal.DIM, mono = true)
        val stat = Ui.tv(c, "", 9f, Pal.DIM, mono = true)
        cardHolders.add(Triple(label, col, Card(value, sub, spark, stat)))
        return cardHolders[cardHolders.size - 1].third
    }

    init {
        view = build()
    }

    private fun build(): View {
        val body = Ui.vbox(c, 16, 8, 16, 28)
        body.addView(Ui.tv(c, "MONITOR", 22f, Color.WHITE, bold = true, spacing = 0.08f))
        body.addView(Ui.tv(c, "Pantau perangkatmu secara langsung", 12f, Pal.DIM).apply { setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 14)) })

        // saran pintar
        val tipCard = Ui.card(c)
        val tipHead = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 4))
        }
        tipHead.addView(Ui.tv(c, "SARAN PINTAR", 10f, Pal.DIM, mono = true, spacing = 0.15f), Ui.lp(0, -2, 1f))
        tipHead.addView(Ui.tv(c, "LIVE", 9f, accent, bold = true, mono = true, spacing = 0.2f))
        tipCard.addView(tipHead, Ui.lp(-1, -2))
        tipBox.setPadding(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 14))
        tipCard.addView(tipBox, Ui.lp(-1, -2))
        body.addView(tipCard, Ui.lp(-1, -2))

        for ((label, col, card) in cardHolders) {
            val box = Ui.card(c)
            val top = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), 0)
            }
            val dotV = View(c).apply { background = Ui.rr(c, col, 0, 5) }
            top.addView(dotV, Ui.lp(Ui.dp(c, 8), Ui.dp(c, 8)).apply { rightMargin = Ui.dp(c, 8) })
            top.addView(Ui.tv(c, label, 10f, Pal.DIM, mono = true, spacing = 0.15f), Ui.lp(0, -2, 1f))
            top.addView(card.value)
            box.addView(top, Ui.lp(-1, -2))
            box.addView(card.sub.apply { setPadding(Ui.dp(c, 16), Ui.dp(c, 2), Ui.dp(c, 16), 0) }, Ui.lp(-1, -2))
            box.addView(card.spark, Ui.lp(-1, Ui.dp(c, 70)).apply {
                setMargins(Ui.dp(c, 6), Ui.dp(c, 8), Ui.dp(c, 6), 0)
            })
            box.addView(card.stat.apply { setPadding(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 12)) }, Ui.lp(-1, -2))
            body.addView(box, Ui.lp(-1, -2).apply { topMargin = Ui.dp(c, 10) })
        }

        body.addView(Ui.head(c, "SESI TERAKHIR"))
        val sc = Ui.card(c)
        sc.addView(sessBox, Ui.lp(-1, -2))
        body.addView(sc, Ui.lp(-1, -2))

        return ScrollView(c).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }
    }

    fun start() {
        if (running) return
        running = true
        renderSessions()
        renderTips()
        ui.post(tick)
    }

    fun stop() {
        running = false
        ui.removeCallbacks(tick)
    }

    private fun stat(card: Card, unit: String) {
        val mn = card.spark.min()
        val mx = card.spark.max()
        val av = card.spark.avg()
        if (mn == null || mx == null || av == null) { card.stat.text = ""; return }
        card.stat.text = String.format(Locale.US, "MIN %.0f  ·  RATA %.0f  ·  MAKS %.0f %s", mn, av, mx, unit)
    }

    @Suppress("DEPRECATION")
    private fun sample() {
        n++
        val total = Act.totalMb(c).coerceAtLeast(1L)
        val free = Act.freeMb(c)
        val usedPct = 100f * (total - free) / total
        ramC.spark.push(usedPct)
        ramC.value.text = String.format(Locale.US, "%.0f%%", usedPct)
        ramC.sub.text = "bebas " + Fmt.mb(free) + " dari " + Fmt.mb(total)
        stat(ramC, "%")

        val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val raw = b?.getIntExtra("temperature", 0) ?: 0
        if (raw > 0) {
            val t = raw / 10f
            tmpC.spark.push(t)
            tmpC.value.text = String.format(Locale.US, "%.1f°C", t)
            tmpC.value.setTextColor(if (t >= 43f) Pal.BAD else if (t >= 38f) Pal.AMBER else Color.WHITE)
            tmpC.sub.text = if (t >= 43f) "Terlalu panas" else if (t >= 38f) "Hangat" else "Normal"
            stat(tmpC, "°C")
        } else {
            tmpC.value.text = "--"
            tmpC.sub.text = "Sensor tidak didukung"
        }

        val lvl = b?.getIntExtra("level", -1) ?: -1
        val scl = b?.getIntExtra("scale", 100) ?: 100
        val plug = (b?.getIntExtra("plugged", 0) ?: 0) != 0
        val volt = b?.getIntExtra("voltage", 0) ?: 0
        if (lvl >= 0 && scl > 0) {
            val pct = lvl * 100 / scl
            batC.spark.push(pct.toFloat())
            batC.value.text = "$pct%"
            batC.sub.text = (if (plug) "Mengisi" else "Memakai baterai") +
                (if (volt > 0) String.format(Locale.US, "  ·  %.2f V", volt / 1000f) else "")
            stat(batC, "%")
        } else {
            batC.value.text = "--"
            batC.sub.text = "Tidak terbaca"
        }

        if (n % 3 == 1 && busy.compareAndSet(false, true)) {
            thread {
                try {
                    val ms = Act.ping().toIntOrNull()
                    val cpu = Cpu.maxMhz()
                    ui.post {
                        if (running) {
                            if (ms != null) {
                                pngC.spark.push(ms.toFloat())
                                pngC.value.text = "$ms ms"
                                pngC.value.setTextColor(if (ms < 60) Color.WHITE else if (ms < 120) Pal.AMBER else Pal.BAD)
                                pngC.sub.text = "TCP ke 1.1.1.1:53 · bukan ping server game"
                                stat(pngC, "ms")
                            } else {
                                pngC.value.text = "--"
                                pngC.sub.text = "Tidak ada koneksi"
                            }
                            if (cpu != null) {
                                cpuC.spark.push(cpu.toFloat())
                                cpuC.value.text = String.format(Locale.US, "%.2f GHz", cpu / 1000f)
                                cpuC.sub.text = "frekuensi inti tertinggi · bukan utilisasi CPU"
                                stat(cpuC, "MHz")
                            } else {
                                cpuC.value.text = "--"
                                cpuC.sub.text = "Tidak didukung HP ini (butuh Shizuku)"
                            }
                        }
                    }
                } finally {
                    busy.set(false)
                }
            }
        }
        if (n % 6 == 0) renderTips()
    }

    private fun renderTips() {
        val tips = try { Insight.build(c) } catch (e: Throwable) { emptyList() }
        tipBox.removeAllViews()
        for (t in tips.take(4)) {
            val r = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, Ui.dp(c, 5), 0, Ui.dp(c, 5))
            }
            val col = if (t.level == 2) Pal.BAD else if (t.level == 1) Pal.AMBER else Pal.GREEN
            r.addView(View(c).apply { background = Ui.rr(c, col, 0, 4) }, Ui.lp(Ui.dp(c, 8), Ui.dp(c, 8)).apply {
                topMargin = Ui.dp(c, 5); rightMargin = Ui.dp(c, 10)
            })
            r.addView(Ui.tv(c, t.text, 12f, Pal.SOFT), Ui.lp(0, -2, 1f))
            tipBox.addView(r, Ui.lp(-1, -2))
        }
    }

    private fun renderSessions() {
        sessBox.removeAllViews()
        val list = Sess.list(c).take(5)
        if (list.isEmpty()) {
            sessBox.addView(Ui.tv(c, "Belum ada sesi. Mainkan game lewat Game Space dan laporannya muncul di sini.", 11f, Pal.DIM).apply {
                setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14))
            })
            return
        }
        list.forEachIndexed { i, s ->
            val r = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(Ui.dp(c, 16), Ui.dp(c, 12), Ui.dp(c, 16), Ui.dp(c, 12))
            }
            r.addView(Ui.tv(c, s.name, 13f, Color.WHITE, bold = true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            val parts = ArrayList<String>()
            parts.add(Play.dur(s.secs))
            if (s.maxT > 0f) parts.add(String.format(Locale.US, "puncak %.1f°C", s.maxT))
            if (s.bat > 0) parts.add("baterai -" + s.bat + "%")
            if (s.fps > 0) parts.add("rata " + s.fps + " fps")
            r.addView(Ui.tv(c, parts.joinToString("  ·  "), 10f, Pal.DIM, mono = true).apply { setPadding(0, Ui.dp(c, 3), 0, 0) })
            sessBox.addView(r, Ui.lp(-1, -2))
            if (i < list.size - 1) sessBox.addView(View(c).apply { setBackgroundColor(Pal.LINE) }, Ui.lp(-1, 1))
        }
    }
}
