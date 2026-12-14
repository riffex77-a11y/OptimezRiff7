package com.optimez.riff

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings

// Izin yang kurang beserta langkah pemulihannya.
class Need(val key: String, val title: String, val steps: String)

// Pusat status Game Space: izin, start/restart layanan, dan pemberitahuan pemulihan.
object GS {
    @Volatile var running = false
    private const val CH = "gs_perm"
    private const val NID = 2
    @Volatile private var shown = ""

    fun overlayOk(c: Context): Boolean = Settings.canDrawOverlays(c)
    fun usageOk(c: Context): Boolean = Games.hasUsage(c)

    fun notifOk(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) return false
        return try {
            (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).areNotificationsEnabled()
        } catch (e: Throwable) { true }
    }

    fun batteryOk(c: Context): Boolean = try {
        (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)
    } catch (e: Throwable) { true }

    fun setupDone(c: Context): Boolean = Store.bool(c, "gs_setup")
    fun enabled(c: Context): Boolean = Store.bool(c, "gs")

    // Izin wajib. "overlay" menghentikan layanan; "usage" hanya membuat game tidak terdeteksi.
    fun required(c: Context): List<Need> {
        val l = ArrayList<Need>()
        if (!overlayOk(c)) {
            l.add(
                Need(
                    "overlay", "Tampil di atas aplikasi lain",
                    "1. Buka Pengaturan > Aplikasi > Optimez Riff.\n" +
                        "2. Pilih \"Tampil di atas aplikasi lain\".\n" +
                        "3. Nyalakan izinnya, lalu kembali ke Optimez Riff."
                )
            )
        }
        if (!usageOk(c) && !Sh.ready()) {
            l.add(
                Need(
                    "usage", "Akses penggunaan (deteksi game)",
                    "1. Buka Pengaturan > Aplikasi > Akses khusus aplikasi > Akses penggunaan.\n" +
                        "2. Pilih Optimez Riff dan nyalakan izinnya.\n" +
                        "   (Atau jalankan Shizuku lewat Debug Nirkabel.)\n" +
                        "3. Kembali ke Optimez Riff."
                )
            )
        }
        return l
    }

    fun fixIntent(c: Context, key: String): Intent = when (key) {
        "overlay" -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
        "usage" -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))
        else -> Intent(c, MainActivity::class.java)
    }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun start(c: Context): Boolean {
        val i = Intent(c, GameSpaceService::class.java)
        return try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            true
        } catch (e: Throwable) { false }
    }

    // Dipanggil saat aplikasi dibuka / perangkat menyala: nyalakan lagi bila seharusnya aktif.
    fun ensure(c: Context): Boolean {
        if (!enabled(c)) return false
        val miss = required(c)
        if (miss.any { it.key == "overlay" }) {
            notifyMissing(c, miss)
            return false
        }
        if (running) return true
        return start(c)
    }

    fun notifyMissing(c: Context, list: List<Need>) {
        if (list.isEmpty()) { clearMissing(c); return }
        val sig = list.joinToString(",") { it.key }
        if (sig == shown) return
        shown = sig
        try {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(CH, "Izin Game Space", NotificationManager.IMPORTANCE_HIGH))
            }
            @Suppress("DEPRECATION")
            val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(c, CH) else Notification.Builder(c)
            val target = if (list.size == 1) fixIntent(c, list[0].key) else fixIntent(c, "app")
            val pi = PendingIntent.getActivity(c, 11, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val text = "Izin dicabut: " + list.joinToString(", ") { it.title } + ". Ketuk untuk memulihkan."
            val big = list.joinToString("\n\n") { "● " + it.title + "\n" + it.steps }
            nm.notify(
                NID,
                b.setContentTitle("Game Space butuh izin")
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(big))
                    .setSmallIcon(R.drawable.ic_logo)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build()
            )
        } catch (e: Throwable) {}
    }

    fun clearMissing(c: Context) {
        if (shown.isEmpty()) return
        shown = ""
        try { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NID) } catch (e: Throwable) {}
    }

    // Jadwalkan start ulang layanan (mis. setelah aplikasi dibersihkan dari recents). Dibatasi 1x / 20 dtk.
    fun scheduleRestart(c: Context, delayMs: Long = 1500L) {
        try {
            val now = System.currentTimeMillis()
            val last = Store.str(c, "gs_rs").toLongOrNull() ?: 0L
            if (now - last < 20_000L) return
            Store.setStr(c, "gs_rs", now.toString())
            val ctx = c.applicationContext
            val i = Intent(ctx, GameSpaceService::class.java)
            val fl = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            val pi = if (Build.VERSION.SDK_INT >= 26) PendingIntent.getForegroundService(ctx, 7, i, fl)
            else PendingIntent.getService(ctx, 7, i, fl)
            (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                .set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + delayMs, pi)
        } catch (e: Throwable) {}
    }
}
