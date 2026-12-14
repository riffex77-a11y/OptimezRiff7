package com.optimez.riff

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

// Profil performa (sama dengan yang di MainActivity) + profil per game.
// Profil per game memasang refresh rate dan sentuhan saat game dibuka, lalu mengembalikannya saat keluar.
object Prof {
    val names = listOf("HEMAT", "SEIMBANG", "PERFORMA", "TURBO")
    val mode = intArrayOf(0, 1, 1, 2)
    val hz = intArrayOf(60, 0, 90, 120)
    val tp = intArrayOf(0, 1, 2, 2)
    val desc = listOf(
        "Hemat baterai dan suhu. 60 Hz, sentuhan normal, pembersihan ringan.",
        "Untuk harian. Refresh rate otomatis, sentuhan seimbang.",
        "Untuk game berat. 90 Hz, sentuhan agresif, pembersihan seimbang.",
        "Performa maksimal. 120 Hz, sentuhan agresif, pembersihan agresif. HP lebih cepat panas."
    )

    private val ex = Executors.newSingleThreadExecutor()
    private var prevHz = 0
    private var prevTp = 0
    private var active = false

    // -1 = ikut profil global, 0..3 = profil khusus game ini.
    fun forGame(c: Context, pkg: String): Int = Store.int(c, "gp_$pkg", -1)

    fun setForGame(c: Context, pkg: String, v: Int) { Store.setInt(c, "gp_$pkg", v) }

    @Synchronized
    fun begin(c: Context, i: Int) {
        if (!Sh.ready()) return
        val app = c.applicationContext
        if (!active) {
            prevHz = Store.int(app, "hz", 0)
            prevTp = Store.int(app, "tp", 0)
            active = true
        }
        val k = i.coerceIn(0, 3)
        ex.execute {
            try {
                Act.touch(app, tp[k])
                Act.hz(app, hz[k])
            } catch (e: Throwable) {}
        }
    }

    @Synchronized
    fun end(c: Context) {
        if (!active) return
        active = false
        val app = c.applicationContext
        val h = prevHz
        val t = prevTp
        ex.execute {
            try {
                Act.touch(app, t.coerceIn(0, 2))
                Act.hz(app, h.coerceAtLeast(0))
            } catch (e: Throwable) {}
        }
    }
}

// Laporan sesi bermain (12 terakhir): waktu, suhu puncak, baterai terpakai, rata-rata FPS.
object Sess {
    class Row(val ts: Long, val pkg: String, val name: String, val secs: Long, val bat: Int, val maxT: Float, val fps: Int)

    @Synchronized
    fun save(c: Context, pkg: String, name: String, secs: Long, bat: Int, maxT: Float, fps: Int) {
        if (secs < 20L) return
        val clean = name.replace('|', ' ').replace('\n', ' ')
        val line = System.currentTimeMillis().toString() + "|" + pkg + "|" + clean + "|" + secs + "|" +
            bat + "|" + String.format(Locale.US, "%.1f", maxT) + "|" + fps
        val old = Store.str(c, "sesslog").split("\n").filter { it.isNotBlank() }
        Store.setStr(c, "sesslog", (listOf(line) + old).take(12).joinToString("\n"))
        Store.setInt(c, "sess_cnt", Store.int(c, "sess_cnt", 0) + 1)
    }

    @Synchronized
    fun list(c: Context): List<Row> {
        val out = ArrayList<Row>()
        for (l in Store.str(c, "sesslog").split("\n")) {
            val p = l.split("|")
            if (p.size != 7) continue
            out.add(
                Row(
                    p[0].toLongOrNull() ?: 0L, p[1], p[2], p[3].toLongOrNull() ?: 0L,
                    p[4].toIntOrNull() ?: 0, p[5].toFloatOrNull() ?: 0f, p[6].toIntOrNull() ?: 0
                )
            )
        }
        return out
    }
}

// Level, XP, streak, dan lencana. Semua dihitung dari data nyata yang tersimpan di perangkat.
object Rank {
    class Badge(val glyph: String, val title: String, val desc: String, val on: Boolean)

    private val titles = listOf("ROOKIE", "SCOUT", "RAIDER", "VETERAN", "ELITE", "CHAMPION", "LEGEND", "MYTHIC")
    private val df = SimpleDateFormat("yyyyMMdd", Locale.US)

    private class Entry(val day: String, val pkg: String, val secs: Long)

    private fun entries(c: Context): List<Entry> {
        val out = ArrayList<Entry>()
        for (l in Store.str(c, "playlog").split("\n")) {
            val p = l.split("|")
            if (p.size != 3) continue
            out.add(Entry(p[0], p[1], p[2].toLongOrNull() ?: 0L))
        }
        return out
    }

    fun totalSecs(c: Context): Long {
        val life = Store.str(c, "life_secs").toLongOrNull() ?: 0L
        return maxOf(life, entries(c).sumOf { it.secs })
    }

    fun xp(c: Context): Long =
        totalSecs(c) / 60L * 2L + Store.int(c, "opt_cnt", 0) * 20L + Store.int(c, "sess_cnt", 0) * 10L

    fun level(xp: Long): Int = (Math.floor(Math.sqrt(xp / 60.0)).toInt() + 1).coerceIn(1, 99)
    fun floorXp(l: Int): Long = 60L * (l - 1) * (l - 1)
    fun ceilXp(l: Int): Long = 60L * l * l
    fun title(l: Int): String = titles[((l - 1) / 3).coerceIn(0, titles.size - 1)]

    private fun dayTotals(c: Context): Map<String, Long> {
        val m = HashMap<String, Long>()
        for (e in entries(c)) m[e.day] = (m[e.day] ?: 0L) + e.secs
        return m
    }

    fun streak(c: Context): Int {
        val days = dayTotals(c)
        val cal = Calendar.getInstance()
        if ((days[df.format(cal.time)] ?: 0L) < 60L) cal.add(Calendar.DAY_OF_YEAR, -1)
        var s = 0
        while ((days[df.format(cal.time)] ?: 0L) >= 60L) {
            s++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return s
    }

    fun bestDay(c: Context): Long = dayTotals(c).values.maxOrNull() ?: 0L

    fun games(c: Context): List<Pair<String, Long>> {
        val m = HashMap<String, Long>()
        for (e in entries(c)) m[e.pkg] = (m[e.pkg] ?: 0L) + e.secs
        return m.entries.sortedByDescending { it.value }.map { Pair(it.key, it.value) }
    }

    fun badges(c: Context): List<Badge> {
        val sess = Store.int(c, "sess_cnt", 0)
        val opt = Store.int(c, "opt_cnt", 0)
        val st = streak(c)
        val lv = level(xp(c))
        val cool = Sess.list(c).any { it.secs >= 1200L && it.maxT in 1f..37.9f }
        return listOf(
            Badge("1", "PEMULA", "Selesaikan sesi game pertama", sess >= 1),
            Badge("10", "TUKANG OPTIMASI", "Jalankan OPTIMIZE NOW 10 kali", opt >= 10),
            Badge("3H", "KONSISTEN", "Main 3 hari berturut-turut", st >= 3),
            Badge("7H", "BESI", "Main 7 hari berturut-turut", st >= 7),
            Badge("3J", "MARATON", "Main 3 jam dalam satu hari", bestDay(c) >= 10800L),
            Badge("5G", "PENJELAJAH", "Mainkan 5 game berbeda", games(c).size >= 5),
            Badge("AC", "ADEM", "Sesi 20 menit dengan suhu di bawah 38°C", cool),
            Badge("L5", "ULAR", "Capai level 5", lv >= 5)
        )
    }
}

// Halaman PROFIL: kartu level dengan aurora, statistik, grafik 7 hari, lencana, game teratas.
class PlayerPage(private val c: Context, private val accent: Int) {
    private val body = Ui.vbox(c, 16, 8, 16, 28)
    val view: View = ScrollView(c).apply { addView(body, ViewGroup.LayoutParams(-1, -2)) }

    fun refresh() {
        body.removeAllViews()
        body.addView(Ui.tv(c, "PROFIL", 22f, Color.WHITE, bold = true, spacing = 0.08f))
        body.addView(Ui.tv(c, "Level, lencana, dan statistik bermainmu", 12f, Pal.DIM).apply {
            setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 14))
        })

        val xp = Rank.xp(c)
        val lv = Rank.level(xp)
        val lo = Rank.floorXp(lv)
        val hi = Rank.ceilXp(lv)
        val frac = ((xp - lo).toFloat() / (hi - lo).toFloat()).coerceIn(0f, 1f)

        // kartu level
        val hero = FrameLayout(c)
        hero.addView(Aurora(c, accent, Pal.CARD, 18), FrameLayout.LayoutParams(-1, -1))
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(Ui.dp(c, 16), Ui.dp(c, 18), Ui.dp(c, 16), Ui.dp(c, 18))
        }
        val ring = LevelRing(c, accent)
        ring.level = lv
        ring.frac = frac
        col.addView(ring, Ui.lp(Ui.dp(c, 170), Ui.dp(c, 170)))
        col.addView(Ui.tv(c, Rank.title(lv), 18f, Color.WHITE, bold = true, spacing = 0.25f).apply {
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(c, 6), 0, 0)
        })
        col.addView(Ui.tv(c, "$xp XP  ·  " + (hi - xp) + " XP ke level " + (lv + 1), 11f, Pal.SOFT, mono = true).apply {
            gravity = Gravity.CENTER
            setPadding(0, Ui.dp(c, 4), 0, 0)
        })
        hero.addView(col, FrameLayout.LayoutParams(-1, -2))
        body.addView(hero, Ui.lp(-1, -2))

        // tiga statistik
        val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val total = Rank.totalSecs(c)
        val st = Rank.streak(c)
        row.addView(statTile("TOTAL MAIN", if (total <= 0L) "0m" else Play.dur(total)), Ui.lp(0, -2, 1f).apply { rightMargin = Ui.dp(c, 4) })
        row.addView(statTile("STREAK", "$st hari"), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 4); rightMargin = Ui.dp(c, 4) })
        row.addView(statTile("OPTIMASI", Store.int(c, "opt_cnt", 0).toString() + "x"), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 4) })
        body.addView(row, Ui.lp(-1, -2).apply { topMargin = Ui.dp(c, 10) })

        // grafik 7 hari
        body.addView(Ui.head(c, "7 HARI TERAKHIR"))
        val wc = Ui.card(c).apply { setPadding(Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 12), Ui.dp(c, 8)) }
        val wb = WeekBars(c, accent)
        wb.set(Play.week(c), Play.dayLabels())
        wc.addView(wb, Ui.lp(-1, -2))
        body.addView(wc, Ui.lp(-1, -2))

        // lencana
        val bs = Rank.badges(c)
        body.addView(Ui.head(c, "LENCANA  " + bs.count { it.on } + " / " + bs.size))
        val grid = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        bs.chunked(2).forEachIndexed { idx, pair ->
            val r = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(badgeTile(pair[0]), Ui.lp(0, -2, 1f).apply { rightMargin = Ui.dp(c, 5) })
            if (pair.size > 1) r.addView(badgeTile(pair[1]), Ui.lp(0, -2, 1f).apply { leftMargin = Ui.dp(c, 5) })
            else r.addView(View(c), Ui.lp(0, 1, 1f).apply { leftMargin = Ui.dp(c, 5) })
            grid.addView(r, Ui.lp(-1, -2).apply { if (idx > 0) topMargin = Ui.dp(c, 10) })
        }
        body.addView(grid, Ui.lp(-1, -2))

        // game teratas
        val tg = Rank.games(c).take(4)
        if (tg.isNotEmpty()) {
            body.addView(Ui.head(c, "GAME TERATAS"))
            val gc = Ui.card(c)
            val mx = (tg[0].second).coerceAtLeast(1L).toFloat()
            tg.forEachIndexed { i, g ->
                val r = Ui.vbox(c, 16, 12, 16, 12)
                val line = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
                line.addView(Ui.tv(c, labelOf(g.first), 13f, Color.WHITE, bold = true).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, Ui.lp(0, -2, 1f))
                line.addView(Ui.tv(c, Play.dur(g.second), 11f, Pal.SOFT, mono = true))
                r.addView(line, Ui.lp(-1, -2))
                val m = Meter(c)
                m.color = accent
                m.frac = g.second / mx
                r.addView(m, Ui.lp(-1, Ui.dp(c, 6)).apply { topMargin = Ui.dp(c, 8) })
                gc.addView(r, Ui.lp(-1, -2))
                if (i < tg.size - 1) gc.addView(View(c).apply { setBackgroundColor(Pal.LINE) }, Ui.lp(-1, 1))
            }
            body.addView(gc, Ui.lp(-1, -2))
        }
    }

    private fun statTile(label: String, value: String): View {
        val t = Ui.vbox(c, 12, 12, 12, 12)
        t.background = Ui.rr(c, Pal.CARD, Pal.LINE, 16)
        t.addView(Ui.tv(c, label, 9f, Pal.DIM, mono = true, spacing = 0.12f))
        t.addView(Ui.tv(c, value, 17f, Color.WHITE, bold = true).apply { setPadding(0, Ui.dp(c, 4), 0, 0) })
        return t
    }

    private fun badgeTile(b: Rank.Badge): View {
        val t = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10))
            background = Ui.rr(c, if (b.on) Pal.alpha(accent, 40) else Pal.CARD, if (b.on) accent else Pal.LINE, 16)
        }
        t.addView(BadgeView(c, accent, b.glyph, b.on))
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(c, 10), 0, 0, 0)
        }
        col.addView(Ui.tv(c, b.title, 11f, if (b.on) Color.WHITE else Pal.DIM, bold = true, mono = true))
        col.addView(Ui.tv(c, b.desc, 9f, Pal.DIM).apply { setPadding(0, Ui.dp(c, 2), 0, 0) })
        t.addView(col, Ui.lp(0, -2, 1f))
        return t
    }

    @Suppress("DEPRECATION")
    private fun labelOf(pkg: String): String = try {
        val pm = c.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Throwable) { pkg }
}
