package com.optimez.riff

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import rikka.shizuku.Shizuku
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Sh {
    fun on(): Boolean =
        try { Shizuku.pingBinder() && !Shizuku.isPreV11() } catch (e: Throwable) { false }

    fun granted(): Boolean =
        try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (e: Throwable) { false }

    fun ready(): Boolean = on() && granted()

    private fun proc(cmd: String): java.lang.Process {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        return m.invoke(null, arrayOf("sh", "-c", "exec 2>&1; $cmd"), null, null) as java.lang.Process
    }

    fun run(cmd: String): Pair<Int, String> = try {
        val p = proc(cmd)
        val out = p.inputStream.bufferedReader().readText()
        Pair(p.waitFor(), out.trim())
    } catch (e: Throwable) {
        Pair(-1, e.message ?: "error")
    }

    fun ok(cmd: String): Boolean = run(cmd).first == 0

    fun spawn(cmd: String): Boolean = try { proc(cmd); true } catch (e: Throwable) { false }
}

object Store {
    private fun p(c: Context) = c.getSharedPreferences("riff", Context.MODE_PRIVATE)
    fun bool(c: Context, k: String, d: Boolean = false): Boolean = p(c).getBoolean(k, d)
    fun setBool(c: Context, k: String, v: Boolean) { p(c).edit().putBoolean(k, v).apply() }
    fun int(c: Context, k: String, d: Int = 0): Int = p(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) { p(c).edit().putInt(k, v).apply() }
    fun str(c: Context, k: String, d: String = ""): String = p(c).getString(k, d) ?: d
    fun setStr(c: Context, k: String, v: String) { p(c).edit().putString(k, v).apply() }

    fun games(c: Context): Set<String> =
        str(c, "games").split(",").filter { it.isNotBlank() }.toSet()

    fun setGames(c: Context, s: Set<String>) = setStr(c, "games", s.joinToString(","))

    fun hist(c: Context): List<String> =
        (p(c).getString("hist", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun log(c: Context, t: String) {
        val stamp = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())
        val l = listOf("$stamp  $t") + hist(c)
        p(c).edit().putString("hist", l.take(30).joinToString("\n")).apply()
    }
}


/** Backup lokal preferensi OptimezRiff. */
object PrefBackup {
    private const val FORMAT = 1
    private const val PREFS = "riff"
    fun create(c: Context): String {
        val values = org.json.JSONObject()
        for ((key, value) in c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all) {
            when (value) {
                is String -> values.put(key, value)
                is Boolean, is Int, is Long, is Float, is Double -> values.put(key, value)
                is Set<*> -> values.put(key, org.json.JSONArray(value.filterIsInstance<String>()))
            }
        }
        return org.json.JSONObject().put("format", FORMAT).put("application", c.packageName)
            .put("createdAt", System.currentTimeMillis()).put("values", values).toString(2)
    }
    fun restore(c: Context, raw: String): Pair<Boolean, String> {
        return try {
        if (raw.length > 2_000_000) return Pair(false, "File backup terlalu besar.")
        val root = org.json.JSONObject(raw)
        if (root.optInt("format", -1) != FORMAT) return Pair(false, "Versi format backup tidak didukung.")
        if (root.optString("application") != c.packageName) return Pair(false, "Backup bukan milik OptimezRiff.")
        val values = root.optJSONObject("values") ?: return Pair(false, "Data backup tidak ditemukan.")
        val editor = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear()
        val keys = values.keys(); var count = 0
        while (keys.hasNext()) {
            val key = keys.next()
            if (!key.matches(Regex("[A-Za-z0-9_.-]{1,180}"))) continue
            when (val v = values.get(key)) {
                is String -> editor.putString(key, v.take(100_000))
                is Boolean -> editor.putBoolean(key, v)
                is Int -> editor.putInt(key, v)
                is Long -> editor.putLong(key, v)
                is Double -> editor.putFloat(key, v.toFloat())
                is org.json.JSONArray -> { val set = LinkedHashSet<String>(); for (i in 0 until v.length()) if (!v.isNull(i)) set.add(v.optString(i).take(500)); editor.putStringSet(key, set) }
                else -> continue
            }; count++
        }
        if (count == 0) return Pair(false, "Backup kosong atau tidak valid.")
        if (!editor.commit()) Pair(false, "Gagal menyimpan data backup.") else Pair(true, "$count item preferensi berhasil dipulihkan.")
        } catch (e: Throwable) { Pair(false, "File backup rusak atau tidak valid.") }
    }
}

class BoostReport(
    val ok: Boolean,
    val lines: List<String>,
    val before: Long,
    val after: Long,
    val stopped: Int
)

object Act {
    val animKeys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")
    val hzList = listOf(0, 60, 90, 120)
    val modeNames = listOf("RINGAN", "SEIMBANG", "AGRESIF")
    val modeDesc = listOf(
        "Animasi OFF, buffer log kecil, bersihkan RAM dasar. Paling aman untuk harian.",
        "Ringan + bersihkan semua proses latar yang aman + terapkan profil sentuhan.",
        "Seimbang + hentikan layanan latar + bersihkan cache semua app. Terbaik sebelum main game."
    )
    val touchNames = listOf("NORMAL", "SEIMBANG", "AGRESIF")

    fun hzLabel(v: Int): String = if (v == 0) "AUTO" else "$v Hz"

    fun hasSecure(c: Context): Boolean =
        c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun anim(c: Context, enable: Boolean): Boolean {
        val v = if (enable) "0" else "1"
        if (Sh.ready()) {
            return animKeys.map { Sh.ok("settings put global $it $v") }.all { it }
        }
        if (hasSecure(c)) {
            return try {
                animKeys.forEach { Settings.Global.putFloat(c.contentResolver, it, v.toFloat()) }
                true
            } catch (e: Throwable) { false }
        }
        return false
    }

    fun logBuf(enable: Boolean): Boolean {
        if (!Sh.ready()) return false
        val a = Sh.ok(if (enable) "logcat -b all -G 64K" else "logcat -b all -G 256K")
        Sh.ok(if (enable) "setprop persist.logd.size 65536" else "setprop persist.logd.size ''")
        return a
    }

    fun hz(c: Context, v: Int): Boolean {
        if (!Sh.ready()) return false
        val a = if (v == 0) Sh.ok("settings delete system peak_refresh_rate")
        else Sh.ok("settings put system peak_refresh_rate $v")
        val b = if (v == 0) Sh.ok("settings delete system min_refresh_rate")
        else Sh.ok("settings put system min_refresh_rate $v")
        if (a && b) Store.setInt(c, "hz", v)
        return a && b
    }

    // Profil sentuhan. 0 = normal, 1 = seimbang, 2 = agresif.
    // Catatan: multi_press selalu dikembalikan ke 300 (nilai lama 200 bikin double-tap susah),
    // dan long-press tidak diturunkan di bawah 250 ms supaya tap pelan tidak terbaca tahan-lama.
    fun touch(c: Context, level: Int): Boolean {
        val lp = when (level) { 1 -> 300; 2 -> 250; else -> 400 }
        val ok: Boolean
        if (Sh.ready()) {
            val a = Sh.ok("settings put secure long_press_timeout $lp")
            val b = Sh.ok("settings put secure multi_press_timeout 300")
            if (level == 2) Sh.ok("settings put system high_touch_sensitivity_enable 1")
            else Sh.ok("settings delete system high_touch_sensitivity_enable")
            ok = a && b
        } else if (hasSecure(c)) {
            ok = try {
                Settings.Secure.putInt(c.contentResolver, "long_press_timeout", lp)
                Settings.Secure.putInt(c.contentResolver, "multi_press_timeout", 300)
                true
            } catch (e: Throwable) { false }
        } else ok = false
        if (ok) Store.setInt(c, "tp", level)
        return ok
    }

    fun freeMb(c: Context): Long {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / 1048576
    }

    fun totalMb(c: Context): Long {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.totalMem / 1048576
    }

    private fun thirdParty(): Set<String> {
        val r = Sh.run("pm list packages -3")
        if (r.first != 0) return emptySet()
        return r.second.lines().map { it.trim().removePrefix("package:") }.filter { it.isNotBlank() }.toSet()
    }

    private fun protectedPkgs(c: Context, keep: Set<String>): Set<String> {
        val s = HashSet<String>(keep)
        s.add(c.packageName)
        s.add("moe.shizuku.privileged.api")
        try {
            val home = c.packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
            )
            home?.activityInfo?.packageName?.let { s.add(it) }
        } catch (e: Throwable) {}
        try {
            val ime = Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ime?.substringBefore("/")?.let { s.add(it) }
        } catch (e: Throwable) {}
        return s
    }

    // Ambil paket pihak ketiga yang sedang di latar belakang dari LRU list.
    // includeServices = true juga mengambil yang berstatus layanan latar (svc).
    private fun bgPackages(c: Context, includeServices: Boolean, keep: Set<String>): List<String> {
        val r = Sh.run("dumpsys activity lru")
        if (r.first != 0) return emptyList()
        val third = thirdParty()
        if (third.isEmpty()) return emptyList()
        val prot = protectedPkgs(c, keep)
        val re = Regex("""#\s*\d+:\s+(\S+)\s.*?\d+:([A-Za-z0-9_.]+)/u\d+a\d+""")
        val out = LinkedHashSet<String>()
        for (line in r.second.lineSequence()) {
            val m = re.find(line) ?: continue
            val st = m.groupValues[1]
            val pkg = m.groupValues[2]
            val bg = st.startsWith("cch") || st.startsWith("cac") ||
                (includeServices && (st.startsWith("svc") || st.startsWith("bsvc") || st.startsWith("prev")))
            if (bg && pkg in third && pkg !in prot) out.add(pkg)
        }
        return out.toList()
    }

    // mode: 0 ringan, 1 seimbang, 2 agresif. Jalankan di thread background.
    fun clean(c: Context, mode: Int, keep: Set<String> = emptySet()): Triple<Long, Long, Int>? {
        if (!Sh.ready()) return null
        val before = freeMb(c)
        var n = 0
        if (mode >= 1) {
            val t = bgPackages(c, mode >= 2, keep)
            n = t.size
            if (t.isNotEmpty()) Sh.run(t.joinToString("; ") { "am kill $it" })
        }
        // Hanya hentikan paket cached pihak ketiga yang lolos filter dan daftar proteksi.
        // Hindari `am kill-all` karena dapat menghentikan layanan sistem/aplikasi lain.
        Thread.sleep(500)
        return Triple(before, freeMb(c), n)
    }

    fun trimCache(): Boolean = Sh.ok("pm trim-caches 128G")

    fun gameMode(pkg: String): Boolean {
        val a = Sh.ok("cmd game set --mode performance $pkg")
        if (a) return true
        return Sh.ok("cmd game mode performance $pkg")
    }

    // Satu tombol: animasi + log + sentuhan + bersihkan RAM + extra sesuai mode.
    fun boost(c: Context, mode: Int, step: (Int, String) -> Unit): BoostReport {
        val shOk = Sh.ready()
        if (!shOk && !hasSecure(c)) {
            return BoostReport(false, listOf("Shizuku belum aktif / izin belum diberikan"), 0, 0, 0)
        }
        val lines = ArrayList<String>()
        step(8, "Mematikan animasi")
        if (anim(c, true)) { Store.setBool(c, "opt", true); lines.add("Animasi sistem dimatikan") }
        else lines.add("Animasi gagal diatur")

        step(24, "Menyetel buffer log")
        if (logBuf(true)) lines.add("Buffer log dikecilkan")

        step(38, "Menyetel sentuhan")
        val tp = Store.int(c, "tp", 0)
        if (touch(c, tp)) lines.add("Profil sentuhan: " + touchNames[tp])
        else lines.add("Sentuhan gagal diatur")

        var before = freeMb(c)
        var after = before
        var stopped = 0
        step(55, "Membersihkan RAM")
        if (shOk) {
            val r = clean(c, mode)
            if (r != null) {
                before = r.first; after = r.second; stopped = r.third
                val d = after - before
                lines.add("RAM dibersihkan (" + (if (d >= 0) "+$d" else "$d") + " MB)")
                if (stopped > 0) lines.add("$stopped proses latar dihentikan")
            }
        } else lines.add("Bersihkan RAM butuh Shizuku")

        if (mode >= 2 && shOk) {
            step(80, "Membersihkan cache")
            if (trimCache()) lines.add("Cache aplikasi dibersihkan")
        }
        val hzv = Store.int(c, "hz", 0)
        if (hzv != 0 && shOk) {
            step(92, "Refresh rate")
            if (hz(c, hzv)) lines.add("Refresh rate: " + hzLabel(hzv))
        }
        step(100, "Selesai")
        return BoostReport(true, lines, before, after, stopped)
    }

    fun restore(c: Context): Boolean {
        val a = anim(c, false)
        logBuf(false)
        touch(c, 0)
        Store.setBool(c, "opt", false)
        return a
    }

    fun shot(): Boolean =
        Sh.ok("mkdir -p /sdcard/Pictures/OptimezRiff; screencap -p /sdcard/Pictures/OptimezRiff/Riff_\$(date +%Y%m%d_%H%M%S).png")

    fun recording(): Boolean {
        val r = Sh.run("pidof screenrecord")
        return r.first == 0 && r.second.isNotEmpty()
    }

    fun recStart(): Boolean =
        Sh.spawn("mkdir -p /sdcard/Movies/OptimezRiff; screenrecord --time-limit 180 /sdcard/Movies/OptimezRiff/Riff_\$(date +%Y%m%d_%H%M%S).mp4 >/dev/null 2>&1")

    fun recStop(): Boolean = Sh.ok("kill -2 \$(pidof screenrecord)")

    // Ini mengukur waktu koneksi TCP ke resolver publik, bukan ICMP atau ping server game.
    // use{} memastikan socket selalu ditutup, termasuk ketika connect() gagal.
    fun ping(): String = try {
        Socket().use { sk ->
            val st = System.nanoTime()
            sk.connect(InetSocketAddress("1.1.1.1", 53), 1500)
            ((System.nanoTime() - st) / 1_000_000).toString()
        }
    } catch (e: Throwable) { "--" }
}

class AppItem(val pkg: String, val name: String, val isGame: Boolean)

object Games {
    @Suppress("DEPRECATION")
    fun launchable(c: Context): List<AppItem> {
        val pm = c.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(q, 0)
        val out = ArrayList<AppItem>()
        val seen = HashSet<String>()
        for (ri in list) {
            val ai = ri.activityInfo.applicationInfo
            val pkg = ai.packageName
            if (pkg == c.packageName || !seen.add(pkg)) continue
            val game = (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME)
            out.add(AppItem(pkg, ri.loadLabel(pm).toString(), game))
        }
        return out.sortedWith(compareByDescending<AppItem> { it.isGame }.thenBy { it.name.lowercase() })
    }

    // Baca nama dan penanda game langsung dari PackageManager untuk paket yang dipilih.
    // Paket yang sudah di-uninstall dilewati.
    fun resolve(c: Context, pkgs: Collection<String>): List<AppItem> {
        val pm = c.packageManager
        val out = ArrayList<AppItem>()
        for (pkg in pkgs) {
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                val game = (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0 ||
                    (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME)
                out.add(AppItem(pkg, pm.getApplicationLabel(ai).toString(), game))
            } catch (e: Throwable) {
            }
        }
        return out.sortedBy { it.name.lowercase() }
    }

    @Suppress("DEPRECATION")
    fun hasUsage(c: Context): Boolean = try {
        val ao = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val uid = android.os.Process.myUid()
        val m = if (Build.VERSION.SDK_INT >= 29)
            ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, c.packageName)
        else
            ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, c.packageName)
        m == AppOpsManager.MODE_ALLOWED
    } catch (e: Throwable) { false }

    fun grantUsage(c: Context): Boolean =
        Sh.ready() && Sh.ok("appops set ${c.packageName} GET_USAGE_STATS allow")
}

// Pembaca app teratas lewat Shizuku (kebenaran dasar untuk memastikan game benar-benar masih di depan).
object Top {
    private val re = Regex("""u\d+\s+([A-Za-z0-9_.]+)/""")

    fun read(): String? {
        if (!Sh.ready()) return null
        val r = Sh.run("dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -n 2")
        if (r.first != 0) return null
        return re.find(r.second)?.groupValues?.get(1)
    }
}

// Melacak aplikasi yang sedang di depan. Panggil dari thread background.
// v7.5: status per paket. Paket dianggap di depan bila RESUMED terakhirnya lebih baru dari PAUSED/STOPPED/DESTROYED
// terakhirnya. Bila tidak ada paket yang di depan hasilnya "" (bukan paket lama yang basi).
class FgTracker(private val c: Context) {
    private var last: String? = null
    private var lastQuery = 0L
    private val resT = HashMap<String, Long>()
    private val pauT = HashMap<String, Long>()

    @Suppress("DEPRECATION")
    fun current(): String? {
        val now = System.currentTimeMillis()
        if (Games.hasUsage(c)) {
            try {
                val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val begin = if (lastQuery == 0L) now - 24 * 60 * 60_000L else maxOf(0L, lastQuery - 15_000L)
                val events = usm.queryEvents(begin, now)
                val ev = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(ev)
                    val p = ev.packageName ?: continue
                    val t = ev.timeStamp
                    when (ev.eventType) {
                        1 -> if (t >= (resT[p] ?: 0L)) resT[p] = t              // RESUMED / MOVE_TO_FOREGROUND
                        2, 23, 24 -> if (t >= (pauT[p] ?: 0L)) pauT[p] = t      // PAUSED / STOPPED / DESTROYED
                    }
                }
                lastQuery = now
                var best: String? = null
                var bestT = -1L
                for ((p, rt) in resT) {
                    if (rt >= (pauT[p] ?: 0L) && rt > bestT) { best = p; bestT = rt }
                }
                if (best != null) { last = best; return best }
                if (!Sh.ready()) { last = ""; return "" }
            } catch (_: Throwable) {
                // lanjut ke fallback Shizuku
            }
        }

        if (Sh.ready()) {
            val t = try { Top.read() } catch (_: Throwable) { null }
            if (t != null) { last = t; return t }
        }
        return last
    }
}
