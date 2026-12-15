package com.optimezriff.app;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.pm.PackageManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;

public class OverlayService extends Service {
    static final int RED = 0xFFFF0A3C, AMBER = 0xFFFFB02E, CYAN = 0xFF22D3EE, GREY = 0xFF8A93AB, WHITE = 0xFFE8ECF6;
    WindowManager wm;
    TextView tv;
    GradientDrawable bg;
    WindowManager.LayoutParams lp;
    Handler h = new Handler(Looper.getMainLooper());
    volatile long ping = -1;
    boolean alive = true;
    String game = "";
    String fg = "";
    boolean seen = false, shown = true;
    int miss = 0, n = 0;
    long usageFrom = 0, awaySince = 0;
    int skin = 0, size = 1, alpha = 100, hudColor = RED;
    static OverlayService inst;
    int sx, sy;
    float dx, dy;
    long start = System.currentTimeMillis();
    Runnable tick = new Runnable() {
        public void run() {
            if (!alive) return;
            watch();
            if (shown && (n++ % 7) == 0) { update(); probe(); }
            boolean idle = !shown && awaySince > 0 && System.currentTimeMillis() - awaySince > 30000;
            h.postDelayed(this, idle ? 1500 : 400);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        game = i != null && i.getStringExtra("pkg") != null ? i.getStringExtra("pkg") : "";
        skin = i != null ? i.getIntExtra("skin", 0) : 0;
        size = i != null ? i.getIntExtra("size", 1) : 1;
        alpha = i != null ? Math.max(30, Math.min(100, i.getIntExtra("alpha", 100))) : 100;
        hudColor = i != null ? i.getIntExtra("hudColor", RED) : RED;
        start = System.currentTimeMillis();
        usageFrom = start - 5000; fg = ""; seen = false; miss = 0; awaySince = 0;
        setShown(true);
        applyStyle();
        update();
        return START_NOT_STICKY;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        tv = new TextView(this);
        tv.setTextColor(WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(22, 10, 22, 10);
        bg = new GradientDrawable();
        bg.setColor(0xE6050507);
        bg.setCornerRadius(8);
        bg.setStroke(2, CYAN);
        tv.setBackground(bg);
        lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 24; lp.y = 60;
        // Geser dengan jari ke mana saja; ketuk dua kali untuk kembali ke posisi awal
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) { resetPos(); return true; }
        });
        tv.setOnTouchListener((v, e) -> {
            gd.onTouchEvent(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    sx = lp.x; sy = lp.y; dx = e.getRawX(); dy = e.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    lp.x = skin == 2 ? 0 : sx + (int) (e.getRawX() - dx);
                    lp.y = sy + (int) (e.getRawY() - dy);
                    clampPos();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    savePos();
                    return true;
            }
            return false;
        });
        inst = this;
        try { wm.addView(tv, lp); } catch (Exception e) { stopSelf(); return; }
        h.post(tick);
    }

    // Skin: 0 = Minimal, 1 = HUD, 2 = Bar
    void applyStyle() {
        if (lp == null || tv == null) return;
        boolean bar = skin == 2, hud = skin == 1;
        lp.width = bar ? WindowManager.LayoutParams.MATCH_PARENT : WindowManager.LayoutParams.WRAP_CONTENT;
        loadPos();
        tv.setGravity(bar ? Gravity.CENTER : Gravity.START);
        tv.setTypeface(hud ? Typeface.MONOSPACE : Typeface.DEFAULT, Typeface.BOLD);
        float k = size == 0 ? 0.85f : size == 2 ? 1.25f : 1f;
        tv.setTextSize((hud ? 10.5f : 11f) * k);
        tv.setPadding((int) ((hud ? 28 : 22) * k), (int) ((hud ? 18 : 10) * k), (int) ((hud ? 28 : 22) * k), (int) ((hud ? 18 : 10) * k));
        tv.setAlpha(alpha / 100f);
        bg.setCornerRadius(bar ? 0 : 8);
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    SharedPreferences pr() { return getSharedPreferences("opz", MODE_PRIVATE); }

    void loadPos() {
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = skin == 2 ? 0 : pr().getInt("ovx", 24);
        lp.y = pr().getInt("ovy", 60);
    }

    void savePos() { pr().edit().putInt("ovx", lp.x).putInt("ovy", lp.y).apply(); }

    void resetPos() {
        pr().edit().remove("ovx").remove("ovy").apply();
        loadPos();
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    // Jaga overlay tetap di dalam layar (juga setelah layar diputar)
    void clampPos() {
        if (lp == null || tv == null) return;
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int mx = Math.max(0, dm.widthPixels - Math.max(tv.getWidth(), 1));
        int my = Math.max(0, dm.heightPixels - Math.max(tv.getHeight(), 1));
        lp.x = skin == 2 ? 0 : Math.min(Math.max(lp.x, 0), mx);
        lp.y = Math.min(Math.max(lp.y, 0), my);
        try { wm.updateViewLayout(tv, lp); } catch (Exception e) { }
    }

    void add(SpannableStringBuilder sb, String k, String v, int c, boolean nl) {
        int a = sb.length();
        sb.append(k);
        sb.setSpan(new ForegroundColorSpan(GREY), a, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int b = sb.length();
        sb.append(v);
        sb.setSpan(new ForegroundColorSpan(c), b, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (nl) sb.append("\n");
    }

    void update() {
        if (tv == null) return;
        clampPos();
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = -1; float t = 0;
        if (b != null) {
            int lv = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), sc = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            pct = lv * 100 / sc;
            t = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        }
        long mins = (System.currentTimeMillis() - start) / 60000;
        float gb = mi.availMem / 1073741824f;
        int state = t >= 42 ? RED : t >= 38 ? AMBER : CYAN;   // warna tepi ikut kondisi (Aura)
        bg.setStroke(2, hudColor != 0 ? hudColor : state);
        String pg = ping > 0 ? ping + "ms" : "-";
        if (skin == 1) {
            SpannableStringBuilder sb = new SpannableStringBuilder();
            add(sb, "PING ", ping > 0 ? ping + " ms" : "--", ping >= 100 ? RED : ping >= 50 ? AMBER : hudColor, true);
            add(sb, "RAM  ", String.format(Locale.US, "%.1f GB", gb), hudColor, true);
            add(sb, "SUHU ", String.format(Locale.US, "%.0f\u00B0C", t), t >= 42 ? RED : t >= 38 ? AMBER : hudColor, true);
            add(sb, "BATT ", pct + "%", hudColor, true);
            add(sb, "MAIN ", mins + " mnt", hudColor, false);
            tv.setTextColor(WHITE);
            tv.setText(sb);
        } else if (skin == 2) {
            tv.setTextColor(WHITE);
            tv.setText(String.format(Locale.US, "PING %s  |  RAM %.1fG  |  %.0f\u00B0C  |  %d%%  |  %dm", pg, gb, t, pct, mins));
        } else {
            tv.setTextColor(t >= 42 ? RED : hudColor);
            tv.setText(String.format(Locale.US, "PING %s   RAM %.1fG   %.0f\u00B0C   %d%%   %dm", pg, gb, t, pct, mins));
        }
    }

    boolean hasUsage() {
        try {
            AppOpsManager a = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            int m = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
            return m == AppOpsManager.MODE_ALLOWED
                || (m == AppOpsManager.MODE_DEFAULT && checkSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED);
        } catch (Throwable e) { return false; }
    }

    void setShown(boolean on) {
        shown = on;
        if (tv != null) tv.setVisibility(on ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    // Pantau aplikasi di layar: overlay disembunyikan begitu game ditinggalkan, dan dihentikan bila terlalu lama pergi
    void watch() {
        if (game.equals("__test__")) {   // pratinjau dari Game-Labs: berhenti sendiri setelah 12 detik
            if (System.currentTimeMillis() - start > 12000) stopSelf();
            return;
        }
        if (game.isEmpty() || !hasUsage()) return;
        try {
            UsageStatsManager u = (UsageStatsManager) getSystemService(USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            UsageEvents ev = u.queryEvents(usageFrom, now);
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e);
                int ty = e.getEventType();
                String pk = e.getPackageName();
                if (ty == UsageEvents.Event.MOVE_TO_FOREGROUND) fg = pk;
                else if (ty == UsageEvents.Event.MOVE_TO_BACKGROUND && pk != null && pk.equals(fg)) fg = "";
            }
            usageFrom = now - 1500;
            if (game.equals(fg)) {
                seen = true; miss = 0; awaySince = 0;
                if (!shown) { setShown(true); update(); }
            } else if (seen || now - start > 25000) {
                if (++miss >= 2) {
                    if (shown) setShown(false);
                    if (awaySince == 0) awaySince = now;
                    else if (now - awaySince > 180000) stopSelf();
                }
            }
        } catch (Throwable e) { }
    }

    void probe() {
        new Thread(() -> {
            try (Socket s = new Socket()) {
                long t = System.nanoTime();
                s.connect(new InetSocketAddress("8.8.8.8", 53), 1500);
                ping = (System.nanoTime() - t) / 1000000;
            } catch (Exception e) { ping = -1; }
        }).start();
    }

    @Override public void onDestroy() {
        alive = false;
        if (inst == this) inst = null;
        h.removeCallbacks(tick);
        try { wm.removeView(tv); } catch (Exception e) { }
        super.onDestroy();
    }

    // Ubin Quick Settings: OPTIMEZ sekali ketuk dari panel notifikasi, tanpa membuka aplikasi.
    public static class OptimezTile extends TileService {
        final Handler h = new Handler(Looper.getMainLooper());
        boolean busy = false;

        Icon bolt() {
            Bitmap bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFFFFFFFF);
            Path pa = new Path();
            pa.moveTo(52, 8); pa.lineTo(16, 56); pa.lineTo(40, 56); pa.lineTo(36, 88); pa.lineTo(72, 40); pa.lineTo(48, 40);
            pa.close();
            new Canvas(bm).drawPath(pa, p);
            return Icon.createWithBitmap(bm);
        }

        void set(int state, String label) {
            Tile t = getQsTile();
            if (t == null) return;
            t.setState(state);
            t.setLabel(label);
            t.setIcon(bolt());
            t.updateTile();
        }

        @Override public void onStartListening() { if (!busy) set(Tile.STATE_INACTIVE, "OPTIMEZ"); }

        @Override public void onClick() {
            if (busy) return;
            busy = true;
            set(Tile.STATE_ACTIVE, "Memproses...");
            final Context c = getApplicationContext();
            new Thread(() -> {
                String res;
                try { res = optimize(c); } catch (Throwable e) { res = "Gagal"; }
                final String r = res;
                h.post(() -> {
                    busy = false;
                    set(Tile.STATE_ACTIVE, r);
                    h.postDelayed(() -> { if (!busy) set(Tile.STATE_INACTIVE, "OPTIMEZ"); }, 4000);
                });
            }).start();
        }

        static String optimize(Context c) {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            long before = mi.availMem;
            for (ApplicationInfo a : c.getPackageManager().getInstalledApplications(0)) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(c.getPackageName())) continue;
                am.killBackgroundProcesses(a.packageName);
            }
            wipe(c.getCacheDir());
            wipe(c.getExternalCacheDir());
            trim(c);
            try { Thread.sleep(700); } catch (InterruptedException e) { }
            am.getMemoryInfo(mi);
            long mb = Math.max(0, (mi.availMem - before) >> 20);
            return "RAM +" + mb + " MB";
        }

        static void wipe(File d) {
            File[] k = d == null ? null : d.listFiles();
            if (k == null) return;
            for (File f : k) {
                if (f.isDirectory()) wipe(f);
                f.delete();
            }
        }

        static void trim(Context c) {
            if (Build.VERSION.SDK_INT < 26) return;
            File f = new File(c.getCacheDir(), "trim.tmp");
            try {
                StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
                long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
                long free = new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes();
                if (can - free < (16L << 20)) return;
                try (FileOutputStream o = new FileOutputStream(f)) {
                    sm.allocateBytes(o.getFD(), can - (8L << 20));
                }
            } catch (Exception e) {
            } finally { f.delete(); }
        }
    }
}
