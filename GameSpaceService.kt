package com.optimez.riff

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.animation.ValueAnimator
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.os.PowerManager
import java.util.concurrent.atomic.AtomicBoolean
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class GameSpaceService : Service() {

    private val RED: Int
        get() = when (Store.int(this, "accent", 0)) {
            1 -> Color.parseColor("#4B91F1")
            2 -> Color.parseColor("#35B887")
            3 -> Color.parseColor("#A47AF5")
            else -> Color.parseColor("#E0444E")
        }
    private val DIM = Color.parseColor("#96999F")
    private val LINE = Color.parseColor("#30343A")
    private val TILE = Color.parseColor("#22252A")

    private lateinit var wm: WindowManager
    private val ui = Handler(Looper.getMainLooper())
    private var pollThread: HandlerThread? = null
    private var poll: Handler? = null
    private var tracker: FgTracker? = null
    private var alive = false

    private var curGame: String? = null
    private var curName = ""
    private var sessionStart = 0L
    private var sessMaxT = 0f
    private var sessBat0 = -1
    private var sessFpsSum = 0L
    private var sessFpsN = 0
    private var lastBoostPkg = ""
    private var lastBoostAt = 0L
    private var lastPing = "--"

    private var bubble: View? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var cross: View? = null
    private var hud: TextView? = null
    private var banner: View? = null
    private val dying = ArrayList<View>()
    private var topOff = 0
    private var transCount = 0
    private var flushAt = 0L
    private val bannerRm = Runnable { removeBanner() }

    // State and views used by bubble, overlays, floating window, and monitor panel.
    private var barAnim: ValueAnimator? = null
    private var filterV: View? = null
    private var gestL: View? = null
    private var gestR: View? = null
    private var floatWeb: WebView? = null
    private var floatV: View? = null
    private var replayOn = false

    private var infoTv: TextView? = null
    private var fpsTv: TextView? = null
    private var cpuTv: TextView? = null
    private var tempGraph: LineGraph? = null
    private var pingGraph: LineGraph? = null
    private var lastFps = "--"

    private var wrapV: View? = null
    private var wrapDX = 0f
    private var wrapDY = 0f

    private var subTv: TextView? = null
    private var ramTv: TextView? = null
    private var tempTv: TextView? = null
    private var pingTv: TextView? = null
    private var hzTv: TextView? = null

    private var offCount = 0
    private var nullCount = 0
    private var homes: Set<String>? = null
    private var fpsThread: HandlerThread? = null
    private var fpsH: Handler? = null
    private var opWatch: AppOpsManager.OnOpChangedListener? = null
    private val pinging = AtomicBoolean(false)
    private var hudFree = 0L
    private var hudT = 0f
    private var hudHz = ""
    private var pollN = 0
    private var lastBubbleTry = 0L
    private val envLock = Any()
    private var prevZen: String? = null
    private var prevHeads: String? = null
    private var appliedDnd = false
    private var appliedHeads = false
    private var lastBr = 0L
    private var guardAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            guard()
            updateStats()
            ui.postDelayed(this, 2000)
        }
    }

    private val pollTask = object : Runnable {
        override fun run() {
            val ovOk = Settings.canDrawOverlays(this@GameSpaceService)
            val p = if (ovOk) { try { tracker?.current() } catch (e: Throwable) { null } } else null
            pollN++
            val chk = pollN % 5 == 0
            // Kebenaran dasar lewat Shizuku: pastikan game memang masih app teratas.
            val top: String? = if (ovOk && curGame != null && pollN % 2 == 0) {
                try { Top.read() } catch (e: Throwable) { null }
            } else null
            ui.post { if (alive) { onFg(p, ovOk); onTop(top); watchdog(chk) } }
            poll?.postDelayed(this, if (Games.hasUsage(this@GameSpaceService)) 1000L else 2000L)
        }
    }

    private val fadeTask = Runnable {
        bubble?.animate()?.alpha(0.4f)?.setDuration(300)?.start()
    }

    // FPS dibaca tiap 1 dtk hanya saat panel/HUD terlihat. Tanpa data valid -> "--" (tidak ada angka palsu).
    private val fpsTask = object : Runnable {
        override fun run() {
            val pkg = curGame
            if (pkg != null && (panel != null || hud != null) && Sh.ready()) {
                val f = try { Fps.read(pkg) } catch (e: Throwable) { null }
                ui.post { applyFps(f) }
            } else if (lastFps != "--") {
                ui.post { applyFps(null) }
            }
            fpsH?.postDelayed(this, 1000)
        }
    }

    private fun applyFps(f: Int?) {
        if (f != null && curGame != null) { sessFpsSum += f; sessFpsN++ }
        lastFps = f?.toString() ?: "--"
        fpsTv?.text = lastFps
        renderHud()
    }

    private fun renderHud() {
        val h = hud ?: return
        h.text = "RAM ${hudFree}M  ${String.format(Locale.US, "%.0f", hudT)}°C  ${lastPing}ms  ${lastFps}fps  ${hudHz}Hz  " +
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    private fun watchOps() {
        try {
            val am = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val l = AppOpsManager.OnOpChangedListener { _, _ -> ui.post { if (alive) watchdog(true) } }
            am.startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, packageName, l)
            am.startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, packageName, l)
            opWatch = l
        } catch (e: Throwable) {}
    }

    private fun unwatchOps() {
        try {
            val l = opWatch ?: return
            (getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager).stopWatchingMode(l)
        } catch (e: Throwable) {}
        opWatch = null
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        try {
            startFg()
        } catch (e: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }
        GS.running = true
        if (!alive) {
            alive = true
            tracker = FgTracker(this)
            pollThread = HandlerThread("riff-poll").also { it.start() }
            poll = Handler(pollThread!!.looper)
            poll?.post(pollTask)
            fpsThread = HandlerThread("riff-fps").also { it.start() }
            fpsH = Handler(fpsThread!!.looper)
            fpsH?.post(fpsTask)
            watchOps()
        }
        reportState()
        return START_STICKY
    }

    // Layanan tetap hidup walau aplikasi dibersihkan dari recents.
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (Store.bool(this, "gs") && Settings.canDrawOverlays(this)) GS.scheduleRestart(this)
        super.onTaskRemoved(rootIntent)
    }

    private fun idleText(): String = when {
        !Settings.canDrawOverlays(this) -> "Izin 'Tampil di atas app lain' dicabut. Ketuk untuk memulihkan."
        Store.games(this).isEmpty() -> "Pilih minimal satu game di Optimez Riff."
        !Games.hasUsage(this) && !Sh.ready() -> "Akses penggunaan belum aktif. Game tidak dapat dideteksi."
        else -> "Siaga. Game Space muncul saat game pilihan dibuka."
    }

    private fun reportState() {
        val miss = GS.required(this)
        if (miss.isEmpty()) GS.clearMissing(this) else GS.notifyMissing(this, miss)
        if (curGame == null) notif(idleText())
    }

    // Dipanggil tiap 2 dtk: pastikan handle tetap terpasang, dan cek izin tiap ~10 dtk.
    private fun watchdog(checkPerms: Boolean) {
        if (curGame == null && anyOverlay()) purgeOverlays()
        if (checkPerms) {
            if (!Settings.canDrawOverlays(this)) { onPermLost(); return }
            val miss = GS.required(this)
            if (miss.isEmpty()) GS.clearMissing(this) else GS.notifyMissing(this, miss)
            if (curGame == null) notif(idleText())
        }
        val b = bubble
        if (curGame != null && (b == null || !b.isAttachedToWindow)) {
            val now = System.currentTimeMillis()
            if (now - lastBubbleTry > 6000L && Settings.canDrawOverlays(this)) {
                lastBubbleTry = now
                bubble = null
                bubbleLp = null
                addBubble()
            }
        }
    }

    private fun onPermLost() {
        if (curGame != null) exit(true)
        GS.notifyMissing(this, GS.required(this))
        notif(idleText())
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        hidePanel()
        ui.postDelayed({ snap() }, 400)
    }

    override fun onDestroy() {
        alive = false
        GS.running = false
        unwatchOps()
        poll?.removeCallbacksAndMessages(null)
        pollThread?.quitSafely()
        fpsH?.removeCallbacksAndMessages(null)
        fpsThread?.quitSafely()
        ui.removeCallbacksAndMessages(null)
        flushPlay()
        if (curGame != null) {
            curGame?.let { g -> try { saveSession(g) } catch (e: Throwable) {} }
            restoreEnv()
            Prof.end(this)
        }
        curGame = null
        panel?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        bubble?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        cross?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        hud?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        clearExtras()
        flushDying()
        removeBanner()
        panel = null; bubble = null; cross = null; hud = null
        super.onDestroy()
    }

    // ================= Notifikasi =================
    private fun buildNotif(text: String): Notification {
        val ch = "gamespace"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(ch, "Game Space", NotificationManager.IMPORTANCE_LOW)
            )
        }
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, ch) else Notification.Builder(this)
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return b.setContentTitle("Game Space")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun startFg() {
        val n = buildNotif("Siaga. Bubble muncul otomatis saat game dibuka.")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun notif(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(1, buildNotif(text))
    }

    // ================= Helpers =================
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun otype(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun toast(t: String) = ui.post { Toast.makeText(this, t, Toast.LENGTH_SHORT).show() }

    private fun rr(fill: Int, stroke: Int, r: Int): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun tv(t: String, sz: Float, col: Int, bold: Boolean = false, mono: Boolean = false): TextView {
        val x = TextView(this)
        x.text = t
        x.textSize = sz
        x.setTextColor(col)
        if (bold) x.typeface = Typeface.DEFAULT_BOLD
        if (mono) x.typeface = Typeface.MONOSPACE
        return x
    }

    private fun labelOf(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Throwable) { pkg }

    private fun backVal(v: String?, d: String): String =
        if (v != null && v.matches(Regex("\\d+"))) v else d

    // ================= Deteksi game =================
    private fun imePackage(): String = try {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore("/") ?: ""
    } catch (e: Throwable) { "" }

    // Paket sementara (bayangan sistem, keyboard, dialog izin) tidak dianggap meninggalkan game.
    private fun isTransient(pkg: String): Boolean =
        pkg == "com.android.systemui" || pkg == "android" ||
            pkg.contains("permissioncontroller") || pkg == imePackage()

    private fun homePackages(): Set<String> {
        homes?.let { return it }
        val s = HashSet<String>()
        try {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            @Suppress("DEPRECATION")
            for (ri in packageManager.queryIntentActivities(i, 0)) s.add(ri.activityInfo.packageName)
        } catch (e: Throwable) {}
        homes = s
        return s
    }

    private fun isHome(pkg: String): Boolean = pkg in homePackages() || pkg.contains("launcher")

    private fun screenActive(): Boolean = try {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        pm.isInteractive && !km.isKeyguardLocked
    } catch (e: Throwable) { true }

    // pkg: null = tidak ada data, "" = tidak ada app di depan (mis. layar mati).
    private fun onFg(pkg: String?, ovOk: Boolean) {
        if (!ovOk) {
            if (curGame != null) onPermLost()
            return
        }
        if (!screenActive()) {
            if (curGame != null) exit(true)
            return
        }
        if (pkg == null) {
            if (curGame != null && ++nullCount >= 6) { nullCount = 0; exit(true) }
            return
        }
        nullCount = 0
        if (curGame != null && System.currentTimeMillis() - flushAt >= 30_000L) flushPlay()
        if (pkg.isNotEmpty() && pkg in Store.games(this)) {
            offCount = 0
            transCount = 0
            if (curGame != pkg) enter(pkg)
            return
        }
        if (curGame == null) return
        if (pkg.isNotEmpty() && isTransient(pkg)) {
            // Bayangan sistem / keyboard hanya sementara. Bila bertahan lama berarti game sudah ditinggalkan.
            if (++transCount >= 8) { transCount = 0; exit() }
            return
        }
        transCount = 0
        // Kembali ke home / recents: overlay langsung hilang.
        if (pkg.isNotEmpty() && isHome(pkg)) {
            offCount = 0
            exit()
            return
        }
        // Lainnya: tutup bila bertahan >= 2 siklus agar tidak berkedip.
        offCount++
        if (offCount >= 2) {
            offCount = 0
            exit()
        }
    }

    private fun enter(pkg: String) {
        if (curGame != null) exit()
        curGame = pkg
        curName = labelOf(pkg)
        sessionStart = System.currentTimeMillis()
        flushAt = sessionStart
        val bn = batNow()
        sessBat0 = bn.first
        sessMaxT = bn.second
        sessFpsSum = 0L
        sessFpsN = 0
        val gp = Prof.forGame(this, pkg)
        if (gp in 0..3) {
            Prof.begin(this, gp)
            Store.log(this, "PROFIL " + Prof.names[gp] + " " + curName)
        }
        topOff = 0
        transCount = 0
        offCount = 0
        nullCount = 0
        lastFps = "--"
        Fps.reset()
        applyGesture(Store.bool(this, "g_gest"))
        addBubble()
        applyFilter(Store.int(this, "g_filter", 0))
        applyCross(Store.bool(this, "cross"))
        applyHud(Store.bool(this, "g_hud"))
        applyEnv()
        showBanner("GAME SPACE AKTIF", curName)
        notif("Bermain: $curName")
        ui.removeCallbacks(tick)
        ui.post(tick)
        if (Store.bool(this, "g_auto", true)) autoBoost(pkg)
    }

    private fun exit(silent: Boolean = false) {
        flushPlay()
        val mins = (System.currentTimeMillis() - sessionStart) / 60000
        curGame?.let { g -> try { saveSession(g) } catch (e: Throwable) {} }
        Prof.end(this)
        curGame = null
        topOff = 0
        transCount = 0
        offCount = 0
        purgeOverlays()
        restoreEnv()
        ui.removeCallbacks(tick)
        notif(idleText())
        lastFps = "--"
        if (!silent) toast(String.format(Locale.US, "Game Space ditutup. Sesi %d menit  •  suhu puncak %.0f°C", mins, sessMaxT))
        // Jaring pengaman: bila ada overlay yang tertinggal karena balapan, bersihkan lagi sesaat kemudian.
        ui.postDelayed({ if (alive && curGame == null) purgeOverlays() }, 600)
    }

    // Bersihkan SEMUA overlay (handle, panel, banner, crosshair, HUD, filter, kunci gestur, jendela).
    private fun purgeOverlays() {
        hidePanel()
        flushDying()
        removeBubble()
        removeBanner()
        applyCross(false)
        applyHud(false)
        clearExtras()
    }

    private fun flushDying() {
        for (v in ArrayList(dying)) { try { wm.removeView(v) } catch (e: Throwable) {} }
        dying.clear()
    }

    private fun anyOverlay(): Boolean =
        bubble != null || panel != null || cross != null || hud != null || banner != null ||
            filterV != null || gestL != null || gestR != null || floatV != null || dying.isNotEmpty()

    // Pemeriksa silang: app teratas menurut sistem bukan game, dan bukan paket sementara -> tutup.
    private fun onTop(top: String?) {
        val g = curGame ?: return
        if (top == null) return
        if (top == g || top in Store.games(this)) { topOff = 0; return }
        if (isTransient(top)) return
        if (++topOff >= 2) { topOff = 0; exit() }
    }

    private fun flushPlay() {
        val g = curGame ?: return
        val now = System.currentTimeMillis()
        val secs = (now - flushAt) / 1000
        if (secs > 0L) { Play.add(this, g, secs); flushAt = now }
        val bt = batNow().second
        if (bt > sessMaxT) sessMaxT = bt
    }

    // Baca baterai: (persen, suhu C). Persen -1 bila tidak terbaca.
    private fun batNow(): Pair<Int, Float> {
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = b?.getIntExtra("level", -1) ?: -1
        val sc = b?.getIntExtra("scale", 100) ?: 100
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        return Pair(if (lvl >= 0 && sc > 0) lvl * 100 / sc else -1, t)
    }

    private fun saveSession(g: String) {
        val secs = (System.currentTimeMillis() - sessionStart) / 1000
        val now = batNow()
        if (now.second > sessMaxT) sessMaxT = now.second
        val drop = if (sessBat0 >= 0 && now.first >= 0) sessBat0 - now.first else 0
        val fps = if (sessFpsN > 0) (sessFpsSum / sessFpsN).toInt() else 0
        Sess.save(this, g, curName, secs, drop.coerceAtLeast(0), sessMaxT, fps)
    }

    private fun removeBanner() {
        ui.removeCallbacks(bannerRm)
        banner?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        banner = null
    }

    // Banner kecil di atas layar saat game terdeteksi. Hilang sendiri; ikut dibersihkan saat keluar game.
    private fun showBanner(title: String, sub: String) {
        val g = curGame ?: return
        removeBanner()
        val box = LinearLayout(this)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL
        box.setPadding(dp(12), dp(9), dp(18), dp(9))
        box.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#F2111115"), Color.parseColor("#F22A0C14"))
        ).apply {
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), RED)
        }
        val ic = ImageView(this)
        try { ic.setImageDrawable(packageManager.getApplicationIcon(g)) } catch (e: Throwable) { ic.setImageResource(R.drawable.ic_logo) }
        box.addView(ic, LinearLayout.LayoutParams(dp(30), dp(30)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(10), 0, 0, 0)
        col.addView(tv(title, 11f, Color.WHITE, bold = true))
        col.addView(tv(sub, 9f, DIM, mono = true))
        box.addView(col)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(26)
        }
        try { wm.addView(box, lp) } catch (e: Throwable) { return }
        banner = box
        box.alpha = 0f
        box.translationY = -dp(40).toFloat()
        box.animate().alpha(1f).translationY(0f).setDuration(300).setInterpolator(OvershootInterpolator(1.1f)).start()
        ui.postDelayed({ banner?.animate()?.alpha(0f)?.translationY(-dp(18).toFloat())?.setDuration(240)?.start() }, 2300)
        ui.postDelayed(bannerRm, 2700)
    }

    private fun autoBoost(pkg: String) {
        val now = System.currentTimeMillis()
        if (pkg == lastBoostPkg && now - lastBoostAt < 90_000) return
        lastBoostPkg = pkg
        lastBoostAt = now
        if (!Sh.ready()) return
        thread {
            val gp = Prof.forGame(this, pkg)
            val mode = if (gp in 0..3) Prof.mode[gp] else Store.int(this, "mode", 1)
            val r = Act.clean(this, mode, setOf(pkg))
            Act.gameMode(pkg)
            Store.log(this, "AUTO-BOOST $curName")
            if (r != null) toast("Game Space: RAM ${r.first} → ${r.second} MB")
        }
    }

    // ================= Lingkungan game (DND, popup, layar) =================
    private fun applyEnv() {
        val calls = Store.bool(this, "g_calls")
        val dnd = Store.bool(this, "g_dnd")
        val zen = if (calls) "2" else if (dnd) "1" else null
        val heads = Store.bool(this, "g_heads", true)
        thread {
            synchronized(envLock) {
                if (!Sh.ready()) return@thread
                if (zen != null) {
                    if (prevZen == null) prevZen = Sh.run("settings get global zen_mode").second
                    Sh.ok("settings put global zen_mode $zen")
                    appliedDnd = true
                } else if (appliedDnd) {
                    Sh.ok("settings put global zen_mode " + backVal(prevZen, "0"))
                    appliedDnd = false
                }
                if (heads && !appliedHeads) {
                    if (prevHeads == null) prevHeads = Sh.run("settings get global heads_up_notifications_enabled").second
                    Sh.ok("settings put global heads_up_notifications_enabled 0")
                    appliedHeads = true
                } else if (!heads && appliedHeads) {
                    Sh.ok("settings put global heads_up_notifications_enabled " + backVal(prevHeads, "1"))
                    appliedHeads = false
                }
            }
        }
        ui.post { applyAwake() }
    }

    private fun restoreEnv() {
        thread {
            synchronized(envLock) {
                if (!Sh.ready()) return@thread
                if (appliedDnd) {
                    Sh.ok("settings put global zen_mode " + backVal(prevZen, "0"))
                    appliedDnd = false
                }
                if (appliedHeads) {
                    Sh.ok("settings put global heads_up_notifications_enabled " + backVal(prevHeads, "1"))
                    appliedHeads = false
                }
                prevZen = null
                prevHeads = null
            }
        }
    }

    private fun applyAwake() {
        val lp = bubbleLp ?: return
        val v = bubble ?: return
        val f = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        lp.flags = if (Store.bool(this, "g_awake")) lp.flags or f else lp.flags and f.inv()
        try { wm.updateViewLayout(v, lp) } catch (e: Throwable) {}
    }

    // ================= Bottom swipe handle (ROG-style) =================
    // Handle ditempatkan di tengah bawah agar tidak bertabrakan dengan gesture navigation.
    private fun addBubble() {
        if (bubble != null) return
        val handle = HandleView(this, RED)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(12)
        }
        var downY = 0f
        var downX = 0f
        var opened = false
        handle.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ui.removeCallbacks(fadeTask)
                    downY = e.rawY
                    downX = e.rawX
                    opened = false
                    v.animate().alpha(1f).setDuration(80).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.rawY - downY
                    if (!opened && dy < -dp(18)) {
                        opened = true
                        showPanel()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dy = e.rawY - downY
                    val dx = e.rawX - downX
                    if (!opened && kotlin.math.abs(dy) < dp(12) && kotlin.math.abs(dx) < dp(24)) showPanel()
                    ui.postDelayed(fadeTask, 3000)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    ui.postDelayed(fadeTask, 3000)
                    true
                }
                else -> true
            }
        }
        try {
            wm.addView(handle, lp)
            bubble = handle
            bubbleLp = lp
            handle.alpha = 0f
            handle.translationY = dp(20).toFloat()
            handle.animate().alpha(1f).translationY(0f).setDuration(280)
                .setInterpolator(OvershootInterpolator(1.2f)).start()
        } catch (e: Throwable) {
            bubble = null
            bubbleLp = null
            notif("Handle Game Space gagal ditampilkan: ${e.message ?: "izin overlay / sistem"}")
            return
        }
        applyAwake()
        ui.postDelayed(fadeTask, 4000)
    }

    // Handle bawah tidak perlu animasi melebar atau snap ke sisi layar.
    private fun bubbleExpand(open: Boolean) {
        bubble?.animate()?.alpha(if (open) 1f else 0.55f)?.setDuration(120)?.start()
    }

    private fun snap(rawX: Float? = null) {
        // Posisi handle selalu di tengah bawah agar terpisah dari area navigasi gestur.
        val lp = bubbleLp ?: return
        val v = bubble ?: return
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.x = 0
        lp.y = dp(12)
        try { wm.updateViewLayout(v, lp) } catch (e: Throwable) {}
    }

    private fun removeBubble() {
        ui.removeCallbacks(fadeTask)
        barAnim?.cancel()
        bubble?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        bubble = null
        bubbleLp = null
    }

    // ================= Filter layar, kunci gestur, jendela mengambang =================
    private fun applyFilter(mode: Int) {
        filterV?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        filterV = null
        if (mode == 0 || curGame == null) return
        val v = View(this)
        v.setBackgroundColor(if (mode == 1) Color.parseColor("#2AFF8A1E") else Color.parseColor("#2A1E78FF"))
        val lp = WindowManager.LayoutParams(
            -1, -1, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(v, lp)
        filterV = v
    }

    private fun applyGesture(on: Boolean) {
        gestL?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        gestR?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        gestL = null; gestR = null
        if (!on || curGame == null) return
        fun strip(g: Int): View {
            val v = View(this)
            v.setOnTouchListener { _, _ -> true }
            val lp = WindowManager.LayoutParams(
                dp(14), -1, otype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            lp.gravity = g or Gravity.TOP
            wm.addView(v, lp)
            return v
        }
        gestL = strip(Gravity.START)
        gestR = strip(Gravity.END)
        if (bubble != null) { removeBubble(); addBubble() }
    }

    private fun closeFloat() {
        floatWeb?.let { try { it.stopLoading(); it.destroy() } catch (e: Throwable) {} }
        floatWeb = null
        floatV?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
        floatV = null
    }

    @Suppress("SetJavaScriptEnabled")
    private fun toggleFloat() {
        if (floatV != null) { closeFloat(); return }
        hidePanel()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = ch(Color.parseColor("#F5050506"), RED, 10)
        root.setPadding(dp(2), dp(2), dp(2), dp(2))

        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.loadUrl("https://www.google.com")
        floatWeb = web

        val lp = WindowManager.LayoutParams(
            dp(300), dp(230), otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = dp(60); lp.y = dp(70)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        val title = tv("  RIFFEX7 WINDOW", 9f, RED, bold = true, mono = true)
        title.gravity = Gravity.CENTER_VERTICAL
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        title.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (ox + e.rawX - sx).toInt(); lp.y = (oy + e.rawY - sy).toInt()
                    try { wm.updateViewLayout(root, lp) } catch (ex: Throwable) {}
                }
            }
            true
        }
        bar.addView(title, LinearLayout.LayoutParams(0, -1, 1f))
        fun barBtn(t: String, click: () -> Unit) {
            val b = tv(t, 13f, Color.WHITE, bold = true)
            b.gravity = Gravity.CENTER
            b.setOnClickListener { click() }
            bar.addView(b, LinearLayout.LayoutParams(dp(38), -1))
        }
        barBtn("G") { web.loadUrl("https://www.google.com") }
        barBtn("▶") { web.loadUrl("https://m.youtube.com") }
        barBtn("✕") { closeFloat() }

        root.addView(bar, LinearLayout.LayoutParams(-1, dp(32)))
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        wm.addView(root, lp)
        floatV = root
    }

    private fun clearExtras() {
        applyFilter(0)
        applyGesture(false)
        closeFloat()
        if (replayOn) {
            replayOn = false
            thread { Rep.stop() }
        }
    }

    // ================= Crosshair & HUD =================
    private fun applyCross(on: Boolean) {
        if (on && cross == null && curGame != null) {
            val s = dp(40)
            val v = Cross(this)
            val lp = WindowManager.LayoutParams(
                s, s, otype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.CENTER }
            wm.addView(v, lp)
            cross = v
        }
        if (!on) {
            cross?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
            cross = null
        }
    }

    private fun applyHud(on: Boolean) {
        if (on && hud == null && curGame != null) {
            val t = tv("", 10f, Color.WHITE, mono = true)
            t.setPadding(dp(10), dp(4), dp(10), dp(4))
            t.background = rr(Color.parseColor("#AA000000"), 0, 10)
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, otype(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = Store.int(this@GameSpaceService, "hud_x", 0)
                y = Store.int(this@GameSpaceService, "hud_y", dp(6))
            }
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
            t.setOnTouchListener { view, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; true }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = ox + (e.rawX - sx).toInt()
                        lp.y = (oy + (e.rawY - sy).toInt()).coerceAtLeast(0)
                        try { wm.updateViewLayout(view, lp) } catch (_: Throwable) {}
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        Store.setInt(this, "hud_x", lp.x); Store.setInt(this, "hud_y", lp.y); true
                    }
                    else -> true
                }
            }
            wm.addView(t, lp)
            hud = t
        }
        if (!on) {
            hud?.let { try { wm.removeView(it) } catch (e: Throwable) {} }
            hud = null
        }
    }

    // ================= Panel (gaya ROG) =================
    private fun ch(fill: Int, stroke: Int, cut: Int = 8) =
        Chamfer(fill, stroke, dp(cut).toFloat(), dp(1).toFloat())

    private inner class Tile(icon: String, name: String, click: (Tile) -> Unit) {
        val sub = tv("", 8f, DIM, mono = true)
        val view = LinearLayout(this@GameSpaceService)
        var onLong: ((Tile) -> Unit)? = null

        init {
            val ic = tv(icon, 19f, Color.WHITE)
            ic.gravity = Gravity.CENTER
            val nm = tv(name, 9f, Color.WHITE, bold = true)
            nm.gravity = Gravity.CENTER
            nm.maxLines = 1
            nm.ellipsize = TextUtils.TruncateAt.END
            sub.gravity = Gravity.CENTER
            sub.maxLines = 1
            view.orientation = LinearLayout.VERTICAL
            view.gravity = Gravity.CENTER
            view.setPadding(dp(2), dp(10), dp(2), dp(8))
            view.addView(ic)
            view.addView(nm)
            view.addView(sub)
            on(false)
            view.setOnClickListener {
                it.animate().scaleX(0.93f).scaleY(0.93f).setDuration(60).withEndAction {
                    it.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                }.start()
                click(this)
            }
            view.setOnLongClickListener {
                val f = onLong
                if (f != null) f(this)
                f != null
            }
        }

        fun on(b: Boolean) {
            view.background = if (b) ch(Color.parseColor("#33FF2D2D"), RED) else ch(TILE, LINE)
            sub.setTextColor(if (b) RED else DIM)
        }

        fun text(s: String) { sub.text = s }
    }

    private fun needSh(): Boolean {
        if (Sh.ready()) return false
        toast("Butuh Shizuku aktif")
        return true
    }

    private fun info(t: String) = ui.post { infoTv?.text = t }

    private fun section(t: String): TextView {
        val x = tv("▍ $t", 9f, RED, bold = true, mono = true)
        x.letterSpacing = 0.18f
        x.setPadding(dp(2), dp(14), 0, dp(6))
        return x
    }

    private fun slider(icon: String, mx: Int, cur: Int, onChange: (Int, Boolean) -> Unit): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(tv(icon, 16f, Color.WHITE), LinearLayout.LayoutParams(dp(28), -2))
        val sb = SeekBar(this)
        sb.max = mx
        sb.progress = cur.coerceIn(0, mx)
        sb.progressTintList = ColorStateList.valueOf(RED)
        sb.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        sb.progressBackgroundTintList = ColorStateList.valueOf(LINE)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) onChange(p, false) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { onChange(s?.progress ?: 0, true) }
        })
        row.addView(sb, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    private fun setBrightness(v: Int, force: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastBr < 250) return
        lastBr = now
        if (!Sh.ready()) { if (force) toast("Kecerahan butuh Shizuku"); return }
        thread {
            Sh.run("settings put system screen_brightness_mode 0; settings put system screen_brightness ${v.coerceAtLeast(1)}")
        }
    }

    private fun grid(tiles: List<Tile>, cols: Int): LinearLayout {
        val g = LinearLayout(this)
        g.orientation = LinearLayout.VERTICAL
        tiles.chunked(cols).forEach { rowTiles ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            rowTiles.forEach {
                row.addView(it.view, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            repeat(cols - rowTiles.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            }
            g.addView(row)
        }
        return g
    }

    @Suppress("DEPRECATION")
    private fun maxHz(): Int {
        val m = wm.defaultDisplay.supportedModes.maxOfOrNull { it.refreshRate } ?: return 0
        val r = Math.round(m)
        return if (r > 61) r else 0
    }

    // Profil game: satu sistem untuk aplikasi dan panel (HEMAT / SEIMBANG / PERFORMA / TURBO).
    // Dipasang sekarang, disimpan sebagai profil game ini, dan dikembalikan otomatis saat keluar game.
    private fun applyGameProf(pkg: String, idx: Int) {
        info("Menerapkan profil ${Prof.names[idx]}...")
        thread {
            Prof.setForGame(this, pkg, idx)
            Prof.begin(this, idx)
            if (idx == 3 && maxHz() > 0) Act.hz(this, maxHz())
            if (idx >= 1) Act.clean(this, Prof.mode[idx], setOf(pkg))
            val gm = if (idx == 3) Act.gameMode(pkg) else Sh.ok("cmd game set --mode standard $pkg")
            Store.log(this, "PROFIL ${Prof.names[idx]} $curName")
            info("PROFIL ${Prof.names[idx]} aktif" + if (idx == 3 && !gm) " (Game Mode tidak didukung HP ini)" else "")
        }
    }

    // Pelindung suhu + pencatat suhu puncak sesi. Jalan tiap 2 dtk selama game aktif, tanpa perlu panel dibuka.
    private fun guard() {
        val g = curGame ?: return
        val t = batNow().second
        if (t > sessMaxT) sessMaxT = t
        if (!Store.bool(this, "g_guard", true) || t < 44f) return
        val now = System.currentTimeMillis()
        if (now - guardAt < 180_000L) return
        guardAt = now
        val gp = Prof.forGame(this, g)
        val cur = (if (gp >= 0) gp else Store.int(this, "prof", 1)).coerceIn(0, 3)
        if (cur >= 2 && Sh.ready()) {
            Prof.begin(this, 1)
            Store.log(this, "PELINDUNG SUHU " + String.format(Locale.US, "%.0f", t) + "C -> SEIMBANG")
            showBanner(String.format(Locale.US, "BATERAI PANAS %.0f°C", t), "Profil diturunkan sementara ke SEIMBANG")
        } else {
            showBanner(String.format(Locale.US, "BATERAI PANAS %.0f°C", t), "Istirahatkan HP sebentar")
        }
    }

    private fun lagCheck(done: (String) -> Unit) {
        thread {
            val ps = ArrayList<Int>()
            var lost = 0
            repeat(6) {
                val r = Act.ping().toIntOrNull()
                if (r == null) lost++ else ps.add(r)
                Thread.sleep(350)
            }
            val avg = if (ps.isEmpty()) 0 else ps.sum() / ps.size
            val mx = ps.maxOrNull() ?: 0
            val mn = ps.minOrNull() ?: 0
            @Suppress("DEPRECATION")
            val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
            val free = Act.freeMb(this)
            val verdict = when {
                lost >= 2 || avg > 120 -> "JARINGAN BERMASALAH"
                mx - mn > 80 -> "JARINGAN TIDAK STABIL"
                t >= 43f -> "HP PANAS, KINERJA BISA TURUN"
                free < 600 -> "RAM RENDAH, COBA BOOST"
                else -> "AMAN"
            }
            done(String.format(Locale.US, "TCP %dms (%d-%d)  %.1f°C  RAM %dMB  >>  %s", avg, mn, mx, t, free, verdict))
        }
    }

    private fun showPanel() {
        val pkg = curGame ?: return
        if (panel != null) return
        val dm = resources.displayMetrics
        val land = dm.widthPixels > dm.heightPixels
        val right = Store.int(this, "bs", 1) != 0

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#66000000"))
        root.setOnClickListener { hidePanel() }

        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(16), dp(22), dp(16), dp(if (land) 16 else 30))

        // ---- Header ----
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val ic = ImageView(this)
        try { ic.setImageDrawable(packageManager.getApplicationIcon(pkg)) } catch (e: Throwable) { ic.setImageResource(R.drawable.ic_logo) }
        head.addView(ic, LinearLayout.LayoutParams(dp(40), dp(40)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), 0, dp(8), 0)
        val nm = tv(curName, 15f, Color.WHITE, bold = true)
        nm.maxLines = 1
        nm.ellipsize = TextUtils.TruncateAt.END
        col.addView(nm)
        val st = tv("", 10f, DIM, mono = true)
        col.addView(st)
        subTv = st
        head.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val close = tv("✕", 18f, Color.WHITE)
        close.setPadding(dp(12), dp(6), dp(4), dp(6))
        close.setOnClickListener { hidePanel() }
        head.addView(close)
        body.addView(head)

        // ---- Monitor ----
        body.addView(section("MONITOR"))
        fun cell(name: String, graph: LineGraph?): Pair<View, TextView> {
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.setPadding(dp(10), dp(8), dp(10), dp(8))
            c.background = ch(TILE, LINE)
            c.addView(tv(name, 8f, DIM, mono = true))
            val v = tv("--", 15f, Color.WHITE, bold = true, mono = true)
            c.addView(v)
            if (graph != null) c.addView(graph, LinearLayout.LayoutParams(-1, dp(26)).apply { topMargin = dp(4) })
            return Pair(c, v)
        }
        fun cellRow(vararg cells: View): LinearLayout {
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            cells.forEach { r.addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }) }
            return r
        }
        val cRam = cell("RAM FREE", null)
        val cFps = cell("FPS", null)
        val cHz = cell("DISPLAY", null)
        val tg = LineGraph(this); val pg = LineGraph(this)
        val cTemp = cell("TEMP", tg)
        val cPing = cell("PING", pg)
        ramTv = cRam.second; fpsTv = cFps.second; hzTv = cHz.second
        tempTv = cTemp.second; pingTv = cPing.second
        tempGraph = tg; pingGraph = pg
        fpsTv?.text = lastFps
        body.addView(cellRow(cRam.first, cFps.first, cHz.first))
        body.addView(cellRow(cTemp.first, cPing.first))
        val cpu = tv("", 10f, DIM, mono = true)
        cpu.setPadding(dp(4), dp(4), 0, 0)
        cpu.visibility = View.GONE
        cpuTv = cpu
        body.addView(cpu)

        // ---- Profil game (satu sistem dengan aplikasi) ----
        body.addView(section("PROFIL GAME"))
        val perfRow = LinearLayout(this)
        perfRow.orientation = LinearLayout.HORIZONTAL
        val perfBtns = ArrayList<TextView>()
        val gpCur = Prof.forGame(this, pkg)
        val curMode = (if (gpCur >= 0) gpCur else Store.int(this, "prof", 1)).coerceIn(0, 3)
        val perfDescTv = tv(Prof.desc[curMode], 10f, DIM, mono = true)
        perfDescTv.setPadding(dp(4), dp(6), dp(4), 0)
        fun paintPerf(sel: Int) {
            perfBtns.forEachIndexed { i, b ->
                val on = i == sel
                b.setTextColor(if (on) Color.WHITE else DIM)
                b.background = if (on) ch(Color.parseColor("#5C1414"), RED) else ch(TILE, LINE)
            }
            perfDescTv.text = Prof.desc[sel]
        }
        Prof.names.forEachIndexed { i, n ->
            val b = tv(n, 10f, DIM, bold = true, mono = true)
            b.gravity = Gravity.CENTER
            b.setPadding(0, dp(12), 0, dp(12))
            b.setOnClickListener {
                if (needSh()) return@setOnClickListener
                paintPerf(i)
                applyGameProf(pkg, i)
            }
            perfBtns.add(b)
            perfRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        paintPerf(curMode)
        body.addView(perfRow)
        body.addView(perfDescTv)

        // ---- Toggle cepat ----
        fun toggleTile(icon: String, name: String, key: String, def: Boolean, after: (Boolean) -> Unit): Tile {
            val t = Tile(icon, name) { x ->
                val on = !Store.bool(this, key, def)
                Store.setBool(this, key, on)
                x.on(on); x.text(if (on) "ON" else "OFF")
                after(on)
            }
            val cur = Store.bool(this, key, def)
            t.on(cur); t.text(if (cur) "ON" else "OFF")
            return t
        }
        val dndT = toggleTile("☾", "JANGAN GANGGU", "g_dnd", false) { applyEnv() }
        val popT = toggleTile("✉", "BLOK POPUP", "g_heads", true) { applyEnv() }
        val callT = toggleTile("☎", "BLOK PANGGILAN", "g_calls", false) { applyEnv() }
        val gestT = toggleTile("▣", "KUNCI GESTUR", "g_gest", false) { applyGesture(it) }
        val awakeT = toggleTile("☀", "LAYAR NYALA", "g_awake", false) { applyEnv() }
        val crossT = toggleTile("✛", "CROSSHAIR", "cross", false) { applyCross(it) }
        val hudT = toggleTile("▤", "HUD", "g_hud", false) { applyHud(it) }
        val guardT = toggleTile("♨", "PELINDUNG SUHU", "g_guard", true) { }
        val filNames = listOf("OFF", "HANGAT", "DINGIN")
        val filT = Tile("◐", "FILTER") { t ->
            val nx = (Store.int(this, "g_filter", 0) + 1) % 3
            Store.setInt(this, "g_filter", nx)
            applyFilter(nx)
            t.on(nx > 0); t.text(filNames[nx])
        }
        val fv = Store.int(this, "g_filter", 0).coerceIn(0, 2)
        filT.on(fv > 0); filT.text(filNames[fv])

        val cols = if (land) 3 else 4
        body.addView(section("TOGGLE CEPAT"))
        body.addView(grid(listOf(dndT, popT, callT, gestT, awakeT, crossT, filT, hudT, guardT), cols))

        // ---- Alat ----
        val boostT = Tile("↯", "BOOST RAM") boost@{ t ->
            if (needSh()) return@boost
            t.text("...")
            thread {
                val r = Act.clean(this, Store.int(this, "mode", 1), setOf(pkg))
                Store.log(this, "BOOST (game space)")
                ui.post {
                    t.text("TAP")
                    toast(if (r != null) "RAM ${r.first} → ${r.second} MB" else "Gagal")
                }
            }
        }
        boostT.text("TAP")

        val shotT = Tile("◎", "SCREENSHOT") shot@{ _ ->
            if (needSh()) return@shot
            hidePanel()
            thread {
                Thread.sleep(600)
                toast(if (Act.shot()) "Tersimpan di Pictures/OptimezRiff" else "Gagal")
            }
        }
        shotT.text("TAP")

        val recT = Tile("●", "REKAM") rec@{ t ->
            if (needSh()) return@rec
            thread {
                if (Act.recording()) {
                    Act.recStop()
                    ui.post { t.text("SIAP"); t.on(false); toast("Tersimpan di Movies/OptimezRiff") }
                } else {
                    val ok = Act.recStart()
                    ui.post { t.text(if (ok) "REC" else "GAGAL"); t.on(ok); if (ok) hidePanel() }
                }
            }
        }
        recT.text("SIAP")
        if (Sh.ready()) thread {
            val r = Act.recording()
            ui.post { recT.on(r); recT.text(if (r) "REC" else "SIAP") }
        }

        val repT = Tile("↺", "REPLAY 30s") rep@{ t ->
            if (needSh()) return@rep
            thread {
                if (!replayOn) {
                    val ok = Rep.start()
                    replayOn = ok
                    ui.post {
                        t.on(ok); t.text(if (ok) "BUFFER" else "GAGAL")
                        if (ok) toast("Replay aktif. Tap lagi untuk simpan 30 detik terakhir, tahan untuk stop.")
                    }
                } else {
                    ui.post { t.text("MENYIMPAN") }
                    val ok = Rep.save()
                    if (ok) Rep.start() else replayOn = false
                    ui.post {
                        t.on(replayOn); t.text(if (replayOn) "BUFFER" else "GAGAL")
                        toast(if (ok) "Klip tersimpan di Movies/OptimezRiff" else "Belum ada klip")
                    }
                }
            }
        }
        repT.onLong = { t ->
            thread {
                Rep.stop()
                replayOn = false
                ui.post { t.on(false); t.text("OFF"); toast("Replay dihentikan") }
            }
        }
        repT.on(replayOn); repT.text(if (replayOn) "BUFFER" else "OFF")

        val winT = Tile("❐", "JENDELA") { _ -> toggleFloat() }
        winT.text("TAP")

        val lagT = Tile("≋", "LAG-CHECK") lag@{ t ->
            t.text("...")
            info("Mengukur 2 detik...")
            lagCheck { res ->
                ui.post { t.text("TAP"); infoTv?.text = res }
            }
        }
        lagT.text("TAP")

        body.addView(section("ALAT"))
        body.addView(grid(listOf(boostT, shotT, recT, repT, winT, lagT), cols))
        val infoT = tv("", 10f, Color.parseColor("#C9C9D2"), mono = true)
        infoT.setPadding(dp(4), dp(6), dp(4), 0)
        infoTv = infoT
        body.addView(infoT)

        // ---- Slider ----
        body.addView(section("KONTROL"))
        val br = try { Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) } catch (e: Throwable) { 128 }
        body.addView(slider("☀", 255, br) { v, force -> setBrightness(v, force) })
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vmax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        body.addView(slider("♪", vmax, am.getStreamVolume(AudioManager.STREAM_MUSIC)) { v, _ ->
            try { am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0) } catch (e: Throwable) {}
        })

        // ---- Bungkus ----
        val scroll: ScrollView = if (land) ScrollView(this) else MaxHeightScroll(this, (dm.heightPixels * 0.8f).toInt())
        scroll.isVerticalScrollBarEnabled = false
        scroll.isClickable = true
        scroll.addView(body, FrameLayout.LayoutParams(-1, -2))

        val wrap = if (land) RogFrame(this, right, !right, !right, right)
        else RogFrame(this, true, true, false, false)
        wrap.isClickable = true
        wrap.addView(scroll, FrameLayout.LayoutParams(-1, if (land) -1 else -2))

        val pw = minOf(dp(390), (dm.widthPixels * 0.5f).toInt())
        val lpCard = if (land) {
            FrameLayout.LayoutParams(pw, -1, if (right) Gravity.END else Gravity.START)
        } else {
            FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        }
        root.addView(wrap, lpCard)

        val lp = WindowManager.LayoutParams(
            -1, -1, otype(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(root, lp)
        panel = root
        wrapV = wrap
        if (land) { wrapDX = (if (right) pw else -pw).toFloat(); wrapDY = 0f }
        else { wrapDX = 0f; wrapDY = dm.heightPixels * 0.6f }

        root.alpha = 0f
        wrap.translationX = wrapDX
        wrap.translationY = wrapDY
        root.animate().alpha(1f).setDuration(200).start()
        wrap.animate().translationX(0f).translationY(0f).setDuration(260)
            .setInterpolator(OvershootInterpolator(0.5f)).start()

        updateStats()
    }

    private fun hidePanel() {
        val p = panel ?: return
        val w = wrapV
        panel = null
        wrapV = null
        subTv = null; ramTv = null; tempTv = null; pingTv = null; hzTv = null
        fpsTv = null; cpuTv = null; tempGraph = null; pingGraph = null; infoTv = null
        if (curGame == null) {
            // Keluar dari game: hapus langsung, tanpa menunggu animasi (animasi yang dibatalkan tidak memanggil endAction).
            p.animate().cancel()
            try { wm.removeView(p) } catch (e: Throwable) {}
            return
        }
        dying.add(p)
        val rm = Runnable {
            if (dying.remove(p)) { try { wm.removeView(p) } catch (e: Throwable) {} }
        }
        p.animate().alpha(0f).setDuration(160).withEndAction(rm).start()
        ui.postDelayed(rm, 450)
        w?.animate()?.translationX(wrapDX)?.translationY(wrapDY)?.setDuration(160)?.start()
    }

    @Suppress("DEPRECATION")
    private fun updateStats() {
        if (panel == null && hud == null) return   // tidak ada yang ditampilkan -> tidak perlu bekerja
        val free = Act.freeMb(this)
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = (b?.getIntExtra("temperature", 0) ?: 0) / 10f
        val lvl = b?.getIntExtra("level", -1) ?: -1
        val sc = b?.getIntExtra("scale", 100) ?: 100
        val pct = if (lvl >= 0 && sc > 0) lvl * 100 / sc else 0
        val hzs = String.format(Locale.US, "%.0f", wm.defaultDisplay.refreshRate)
        val secs = (System.currentTimeMillis() - sessionStart) / 1000
        val sess = String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)

        ramTv?.text = "$free MB"
        tempTv?.text = String.format(Locale.US, "%.1f°C", t)
        tempTv?.setTextColor(if (t >= 43f) RED else if (t >= 38f) Color.parseColor("#FFA93B") else Color.WHITE)
        tempGraph?.push(t)
        hzTv?.text = "$hzs Hz"
        subTv?.text = "SESI $sess  •  BAT $pct%"
        hudFree = free
        hudT = t
        hudHz = hzs
        renderHud()

        val wantCpu = panel != null
        if (pinging.compareAndSet(false, true)) {
            thread {
                try {
                    val ms = Act.ping()
                    val cpu = if (wantCpu) Cpu.maxMhz() else null
                    ui.post {
                        lastPing = ms
                        pingTv?.text = "$ms ms"
                        ms.toIntOrNull()?.let { pingGraph?.push(it.toFloat()) }
                        renderHud()
                        val cv = cpuTv
                        if (cv != null) {
                            if (cpu != null) {
                                cv.text = String.format(Locale.US, "CPU  %.2f GHz", cpu / 1000f)
                                cv.visibility = View.VISIBLE
                            } else {
                                cv.visibility = View.GONE
                            }
                        }
                    }
                } finally {
                    pinging.set(false)
                }
            }
        }
    }
}
