package com.optimez.riff

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import android.os.Environment
import java.util.Locale

/** Read-only device telemetry shared by the V14 intelligence modules. */
data class SingularitySnapshot(
    val capturedAt: Long,
    val ramTotalMb: Long?,
    val ramAvailableMb: Long?,
    val ramUsedPercent: Int?,
    val batteryPercent: Int?,
    val batteryTempC: Float?,
    val thermalStatus: Int?,
    val storageFreeGb: Float?,
    val shizukuAvailable: Boolean,
    val androidApi: Int,
    val deviceTier: String
)

data class SingularityRecommendation(val severity: Int, val title: String, val detail: String, val action: String)

object SingularityCore {
    fun sample(context: Context): SingularitySnapshot {
        val c = context.applicationContext
        var total: Long? = null
        var available: Long? = null
        try {
            val info = ActivityManager.MemoryInfo()
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
            total = info.totalMem / 1048576L
            available = info.availMem / 1048576L
        } catch (_: Throwable) {}
        val used = if (total != null && available != null && total!! > 0L)
            (((total!! - available!!) * 100L) / total!!).toInt().coerceIn(0, 100) else null

        var battery: Int? = null
        var temp: Float? = null
        try {
            val intent = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) battery = (level * 100f / scale).toInt().coerceIn(0, 100)
                val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                if (rawTemp > 0) temp = rawTemp / 10f
            }
        } catch (_: Throwable) {}
        try {
            val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val cap = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (battery == null && cap in 0..100) battery = cap
        } catch (_: Throwable) {}

        val thermal = if (Build.VERSION.SDK_INT >= 29) try {
            (c.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus
        } catch (_: Throwable) { null } else null
        val storage = try {
            val s = StatFs(Environment.getDataDirectory().path)
            (s.availableBytes / 1073741824f)
        } catch (_: Throwable) { null }
        val tier = when {
            total == null -> "UNKNOWN"
            total!! >= 10000L -> "FLAGSHIP CLASS"
            total!! >= 5500L -> "PERFORMANCE CLASS"
            total!! >= 3000L -> "BALANCED CLASS"
            else -> "ENTRY CLASS"
        }
        return SingularitySnapshot(System.currentTimeMillis(), total, available, used, battery, temp,
            thermal, storage, Sh.ready(), Build.VERSION.SDK_INT, tier)
    }

    fun recommendations(s: SingularitySnapshot): List<SingularityRecommendation> {
        val out = ArrayList<SingularityRecommendation>()
        val ram = s.ramUsedPercent
        if (ram != null && ram >= 90) out.add(SingularityRecommendation(2, "Memory pressure tinggi", "RAM terpakai $ram%. Tutup aplikasi yang tidak diperlukan melalui kontrol Android.", "Pilih profil BALANCED dan periksa aplikasi aktif."))
        else if (ram != null && ram >= 80) out.add(SingularityRecommendation(1, "RAM mulai padat", "Penggunaan RAM mencapai $ram%.", "Hindari membuka banyak aplikasi saat bermain."))
        val temp = s.batteryTempC
        if (temp != null && temp >= 42f) out.add(SingularityRecommendation(2, "Baterai panas", String.format(Locale.US, "Suhu baterai %.1f°C.", temp), "Hentikan sesi atau kurangi beban; jangan lakukan pendinginan ekstrem."))
        else if (temp != null && temp >= 39f) out.add(SingularityRecommendation(1, "Suhu meningkat", String.format(Locale.US, "Suhu baterai %.1f°C.", temp), "Pantau suhu dan pertimbangkan profil BALANCED."))
        if (s.thermalStatus != null && s.thermalStatus >= 3) out.add(SingularityRecommendation(2, "Thermal framework memberi peringatan", "Android melaporkan thermal status ${s.thermalStatus}.", "Kurangi beban game dan beri perangkat waktu untuk mendingin."))
        if (s.batteryPercent != null && s.batteryPercent <= 15) out.add(SingularityRecommendation(1, "Baterai rendah", "Sisa baterai ${s.batteryPercent}%.", "Aktifkan mode hemat daya Android bila diperlukan."))
        if (s.storageFreeGb != null && s.storageFreeGb < 2f) out.add(SingularityRecommendation(1, "Penyimpanan hampir penuh", String.format(Locale.US, "Ruang kosong %.1f GB.", s.storageFreeGb), "Tinjau file besar dan hapus hanya yang tidak diperlukan."))
        if (!s.shizukuAvailable) out.add(SingularityRecommendation(0, "Mode kompatibilitas aktif", "Shizuku tidak tersedia. Pemantauan dasar tetap berjalan; kontrol lanjutan dinonaktifkan.", "Tidak perlu tindakan jika hanya menggunakan fitur non-root."))
        if (out.isEmpty()) out.add(SingularityRecommendation(0, "Kondisi terlihat stabil", "Tidak ada indikator utama yang melewati ambang peringatan.", "Lanjutkan pemantauan selama sesi bermain."))
        return out.sortedByDescending { it.severity }
    }

    /** Conservative profile selection; this module never writes system settings or kills processes. */
    fun ouroborosProfile(s: SingularitySnapshot): String {
        if ((s.batteryTempC ?: 0f) >= 42f || (s.thermalStatus ?: 0) >= 4) return "COOLING"
        if ((s.ramUsedPercent ?: 0) >= 90 || (s.batteryPercent ?: 100) <= 12) return "BALANCED"
        return "PERFORMANCE READY"
    }

    fun record(context: Context, s: SingularitySnapshot) {
        val row = listOf(s.capturedAt.toString(), s.ramUsedPercent?.toString() ?: "-",
            s.batteryTempC?.let { String.format(Locale.US, "%.1f", it) } ?: "-",
            s.batteryPercent?.toString() ?: "-").joinToString("|")
        val old = Store.str(context, "singularity_history").split('\n').filter { it.isNotBlank() }
        Store.setStr(context, "singularity_history", (old + row).takeLast(240).joinToString("\n"))
    }
}
