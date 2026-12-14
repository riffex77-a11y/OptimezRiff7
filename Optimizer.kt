package com.optimez.riff

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.Settings
import java.io.File
import java.util.Locale

// Format ukuran.
object Fmt {
    fun bytes(b: Long): String = when {
        b < 1024L * 1024L -> "${b / 1024} KB"
        b < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
        else -> String.format(Locale.US, "%.2f GB", b / 1073741824.0)
    }

    fun gb(b: Long): String = String.format(Locale.US, "%.1f GB", b / 1073741824.0)

    fun mb(m: Long): String =
        if (m >= 1024L) String.format(Locale.US, "%.1f GB", m / 1024.0) else "$m MB"
}

// Info perangkat untuk layar utama.
object Dev {
    class Storage(val used: Long, val total: Long) {
        val free: Long get() = total - used
    }

    fun storage(): Storage? = try {
        val s = StatFs(Environment.getDataDirectory().path)
        val total = s.totalBytes
        val free = s.availableBytes
        if (total <= 0L) null else Storage(total - free, total)
    } catch (e: Throwable) { null }
}

// Pembersih sampah (cache). Ukuran diukur nyata; tidak ada angka tebakan.
object Junk {
    class Size(val bytes: Long, val allApps: Boolean)

    @Suppress("DEPRECATION")
    private fun launcherPkgs(c: Context): Set<String> {
        val out = HashSet<String>()
        try {
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in c.packageManager.queryIntentActivities(q, 0)) out.add(ri.activityInfo.packageName)
        } catch (e: Throwable) {}
        out.add(c.packageName)
        return out
    }

    private fun dirSize(f: File?): Long {
        if (f == null || !f.exists()) return 0L
        if (f.isFile) return f.length()
        var s = 0L
        f.listFiles()?.forEach { s += dirSize(it) }
        return s
    }

    private fun clearDir(f: File?): Long {
        var freed = 0L
        f?.listFiles()?.forEach {
            val sz = dirSize(it)
            if (it.deleteRecursively()) freed += sz
        }
        return freed
    }

    // Total cache semua aplikasi bila bisa (Shizuku / Akses penggunaan), kalau tidak hanya cache app ini.
    fun measure(c: Context): Size {
        if (Sh.ready()) {
            try {
                val r = Sh.run("dumpsys diskstats")
                val v = Regex("""App Cache Size:\s*(\d+)""").find(r.second)?.groupValues?.get(1)?.toLongOrNull()
                if (v != null) return Size(v, true)
            } catch (e: Throwable) {}
        }
        if (Build.VERSION.SDK_INT >= 26 && Games.hasUsage(c)) {
            try {
                val ssm = c.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
                val user = Process.myUserHandle()
                val t0 = SystemClock.uptimeMillis()
                var sum = 0L
                var n = 0
                for (p in launcherPkgs(c)) {
                    if (SystemClock.uptimeMillis() - t0 > 8000L) break
                    try {
                        sum += ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, p, user).cacheBytes
                        n++
                    } catch (e: Throwable) {}
                }
                if (n > 0) return Size(sum, true)
            } catch (e: Throwable) {}
        }
        return Size(dirSize(c.cacheDir) + dirSize(c.externalCacheDir), false)
    }

    fun cleanOwn(c: Context): Long = clearDir(c.cacheDir) + clearDir(c.externalCacheDir)
}

// Satu tombol: Junk Cleaner, Log Buffer 64 KB, Animation Scale OFF, optimasi background, Game Mode.
// Setiap langkah benar-benar dijalankan dan hasilnya diperiksa; progres naik saat langkah selesai.
object Optimizer {
    const val J = 0   // Junk Cleaner
    const val L = 1   // Log Buffer 64 KB
    const val A = 2   // Animation Scale OFF
    const val B = 3   // Optimasi background
    const val G = 4   // Game Mode Performance (game terpilih)
    const val P = 5   // Refresh rate & profil sentuhan

    enum class St { WAIT, RUN, OK, PART, SKIP, FAIL }

    class Summary(
        val junkFound: Long?,
        val junkFreed: Long,
        val ramBefore: Long,
        val ramAfter: Long,
        val killed: Int,
        val ok: Int,
        val partial: Int
    )

    private fun animIsOff(c: Context): Boolean = try {
        Act.animKeys.all { Settings.Global.getFloat(c.contentResolver, it, 1f) == 0f }
    } catch (e: Throwable) { false }

    // Baca ukuran buffer log main, dalam KB. Null bila tidak terbaca.
    private fun logSizeKb(): Int? {
        val r = Sh.run("logcat -b main -g")
        val m = Regex("""ring buffer is\s+(\d+(?:\.\d+)?)\s*([KkMm])""").find(r.second) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return (if (m.groupValues[2].equals("m", true)) v * 1024 else v).toInt()
    }

    /**
     * Jalankan di thread background.
     * onProgress(0..1, label): naik hanya saat pekerjaan nyata selesai.
     * onStep(baris, status, detail): status tiap fitur.
     */
    fun run(
        c: Context,
        keep: String?,
        mode: Int,
        onProgress: (Float, String) -> Unit,
        onStep: (Int, St, String) -> Unit
    ): Summary {
        val app = c.applicationContext
        val sh = Sh.ready()
        val keepSet = if (keep != null) setOf(keep) else emptySet()
        var ok = 0
        var partial = 0
        fun mark(i: Int, s: St, d: String) {
            if (s == St.OK) ok++ else if (s == St.PART) partial++
            onStep(i, s, d)
        }

        // 1. Pemindaian
        onProgress(0.02f, "Memindai sampah, RAM, penyimpanan")
        onStep(J, St.RUN, "Memindai...")
        val ramBefore = Act.freeMb(app)
        val scan: Junk.Size? = try { Junk.measure(app) } catch (e: Throwable) { null }
        onProgress(0.12f, "Pemindaian selesai")

        // 2. Junk Cleaner
        var freed = 0L
        try {
            onStep(J, St.RUN, if (scan != null) "Ditemukan " + Fmt.bytes(scan.bytes) else "Membersihkan...")
            onProgress(0.16f, "Junk Cleaner: membersihkan cache")
            val own = Junk.cleanOwn(app)
            onProgress(0.22f, "Junk Cleaner: cache aplikasi")
            val trimmed = if (sh) Act.trimCache() else false
            onProgress(0.38f, "Junk Cleaner: memeriksa hasil")
            val after: Junk.Size? = if (scan != null) {
                try { Junk.measure(app) } catch (e: Throwable) { null }
            } else null
            // diskstats bisa memakai data lama; ambil yang terbesar dari selisih ukur dan cache app ini yang pasti terhapus
            freed = if (scan != null && after != null) maxOf(own, scan.bytes - after.bytes) else own
            val d = if (freed > 0L) Fmt.bytes(freed) + " dibersihkan" else "Sudah bersih"
            when {
                sh && trimmed -> mark(J, St.OK, d)
                sh -> mark(J, St.PART, "Cache app ini dibersihkan, trim cache gagal")
                else -> mark(J, St.PART, "$d (cache app lain butuh Shizuku)")
            }
        } catch (e: Throwable) {
            mark(J, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.42f, "Junk Cleaner selesai")

        // 3. Animation Scale OFF
        try {
            onStep(A, St.RUN, "Mematikan animasi...")
            onProgress(0.46f, "Animation Scale OFF")
            if (animIsOff(app)) {
                Store.setBool(app, "opt", true)
                mark(A, St.OK, "Sudah OFF (0x)")
            } else {
                val done = Act.anim(app, true)
                if (done && animIsOff(app)) {
                    Store.setBool(app, "opt", true)
                    mark(A, St.OK, "OFF (0x): window, transisi, animator")
                } else if (done) {
                    mark(A, St.PART, "Diterapkan, belum terbaca OFF")
                } else {
                    mark(A, St.SKIP, "Butuh Shizuku atau izin WRITE_SECURE_SETTINGS")
                }
            }
        } catch (e: Throwable) {
            mark(A, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.54f, "Animation Scale selesai")

        // 4. Log Buffer 64 KB
        try {
            if (!sh) {
                mark(L, St.SKIP, "Butuh Shizuku")
            } else {
                onStep(L, St.RUN, "Mengatur buffer...")
                onProgress(0.58f, "Log Buffer 64 KB")
                val done = Act.logBuf(true)
                val kb = if (done) logSizeKb() else null
                when {
                    !done -> mark(L, St.FAIL, "Sistem menolak perubahan buffer")
                    kb == null -> mark(L, St.OK, "64 KB diterapkan")
                    kb in 60..70 -> mark(L, St.OK, "64 KB aktif (terverifikasi)")
                    else -> mark(L, St.FAIL, "Terbaca $kb KB, ditolak sistem")
                }
            }
        } catch (e: Throwable) {
            mark(L, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.66f, "Log Buffer selesai")

        // 5. Optimasi background
        var killed = 0
        try {
            onStep(B, St.RUN, "Memindai proses latar...")
            onProgress(0.70f, "Optimasi background: memindai proses")
            if (sh) {
                val r = Act.clean(app, mode.coerceAtLeast(1), keepSet)
                if (r != null) {
                    killed = r.third
                    mark(B, St.OK, if (killed > 0) "$killed app dihentikan" else "Tidak ada proses latar berlebih")
                } else mark(B, St.FAIL, "Gagal membersihkan proses")
            } else {
                // Jangan mengirim killBackgroundProcesses ke seluruh aplikasi pihak ketiga.
                // Android mengelola proses latar sendiri; pemaksaan dapat memutus sinkronisasi.
                mark(B, St.SKIP, "Dikelola Android · tidak menghentikan aplikasi secara paksa")
            }
        } catch (e: Throwable) {
            mark(B, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.84f, "Optimasi background selesai")

        // 6. Game Mode Performance untuk game terpilih (Android 12+, butuh Shizuku)
        try {
            onStep(G, St.RUN, "Mengatur game mode...")
            onProgress(0.88f, "Game Mode: performa")
            if (keep == null) mark(G, St.SKIP, "Pilih game dulu")
            else if (!sh) mark(G, St.SKIP, "Butuh Shizuku")
            else if (Build.VERSION.SDK_INT < 31) mark(G, St.SKIP, "Butuh Android 12+")
            else if (Act.gameMode(keep)) mark(G, St.OK, "Mode performa untuk game terpilih")
            else mark(G, St.FAIL, "Ditolak sistem")
        } catch (e: Throwable) {
            mark(G, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.90f, "Game Mode selesai")

        // 7. Refresh rate & profil sentuhan sesuai pilihan di bagian PENYETELAN halaman GAME
        try {
            onStep(P, St.RUN, "Menerapkan profil...")
            onProgress(0.92f, "Refresh rate & sentuhan")
            val hzv = Store.int(app, "hz", 0)
            val tp = Store.int(app, "tp", 0).coerceIn(0, 2)
            if (!sh && !Act.hasSecure(app)) {
                mark(P, St.SKIP, "Butuh Shizuku")
            } else {
                val a = Act.touch(app, tp)
                val b = if (hzv != 0 && sh) Act.hz(app, hzv) else true
                val hzTxt = if (hzv != 0 && sh) Act.hzLabel(hzv) else "AUTO"
                val d = "Refresh $hzTxt  ·  Sentuhan " + Act.touchNames[tp]
                if (a && b) mark(P, St.OK, d) else mark(P, St.PART, "Sebagian gagal: $d")
            }
        } catch (e: Throwable) {
            mark(P, St.FAIL, "Gagal: " + (e.message ?: "error").take(40))
        }
        onProgress(0.96f, "Profil selesai")

        val ramAfter = Act.freeMb(app)
        onProgress(1f, "Selesai")
        return Summary(scan?.bytes, freed, ramBefore, ramAfter, killed, ok, partial)
    }
}
