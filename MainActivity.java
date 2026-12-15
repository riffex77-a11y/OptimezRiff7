package com.optimezriff.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.storage.StorageManager;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.view.Display;
import java.util.ArrayList;
import java.util.List;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.PowerManager;
import android.os.BatteryManager;
import android.provider.Settings;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.util.Locale;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.json.JSONArray;
import rikka.shizuku.Shizuku;
import org.json.JSONObject;

public class MainActivity extends Activity {
    WebView web;
    String pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        pending = getIntent().getStringExtra("pkg");
        getWindow().setStatusBarColor(0xFF050507);
        getWindow().setNavigationBarColor(0xFF050507);
        web = new WebView(this);
        web.setBackgroundColor(0xFF050507);
        web.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String p = i.getStringExtra("pkg");
        // pkg datang dari intent (Activity ini exported): hanya terima nama paket valid, cegah injeksi JS
        if (p != null && p.matches("[A-Za-z0-9_.]{1,255}")) js("openGame('" + p + "')");
    }

    @Override protected void onPause() {
        super.onPause();
        stopBoot();
        web.onPause();
        web.pauseTimers();
    }

    @Override protected void onResume() {
        super.onResume();
        web.resumeTimers();
        web.onResume();
        web.evaluateJavascript("if(window.back)back()", null);
    }

    @Override protected void onDestroy() {
        stopBoot();
        super.onDestroy();
    }

    // ===== Suara pembuka bergaya ROG (disintesis, tanpa file audio) =====
    AudioTrack bootTrack;

    AudioTrack xTrack;

    synchronized void stopX() {
        if (xTrack == null) return;
        try { xTrack.setVolume(0f); xTrack.stop(); } catch (Throwable e) { }
        try { xTrack.release(); } catch (Throwable e) { }
        xTrack = null;
    }

    // Suara Mode X: ON = lonjakan daya + hantaman + akor merah, OFF = penurunan daya
    static short[] synthX(int sr, boolean on) {
        final double TAU = Math.PI * 2;
        double dur = on ? 1.7 : 0.95, H = 0.42;        // H = momen hantaman (ON)
        int n = (int) (sr * dur);
        float[] o = new float[n];
        java.util.Random rnd = new java.util.Random(on ? 11 : 12);
        double pSw = 0, lp = 0;
        double[] cf = {110, 165, 220, 330};
        double[] cp = new double[cf.length];
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (on) {
                if (t < H) {
                    double u = t / H;
                    // tiga ketukan "engage" cepat
                    for (int k = 0; k < 3; k++) {
                        double d = t - 0.07 * k;
                        if (d >= 0 && d < 0.05) v += 0.14 * Math.exp(-d * 40) * (Math.sin(TAU * 660 * d) > 0 ? 1 : -1);
                    }
                    // sapuan naik + desir
                    double f = 120 * Math.pow(12, u);
                    pSw += TAU * f / sr;
                    double saw = 2 * ((pSw / TAU) % 1.0) - 1;
                    v += 0.20 * u * (0.6 * saw + 0.4 * Math.sin(pSw));
                    lp += (0.05 + 0.5 * u) * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.45 * u * u * lp;
                } else {
                    double d = t - H;
                    double fb = 36 + 52 * Math.exp(-d * 10);
                    v += 0.9 * Math.exp(-d * 3.6) * Math.sin(TAU * fb * d);
                    if (d < 0.025) v += 0.4 * (1 - d / 0.025) * (rnd.nextDouble() * 2 - 1);
                    for (int k = 0; k < cf.length; k++) {
                        cp[k] += TAU * cf[k] / sr;
                        double sw = 2 * ((cp[k] / TAU) % 1.0) - 1;
                        v += 0.09 * Math.exp(-d * 2.2) * (0.55 * Math.sin(cp[k]) + 0.45 * sw * Math.exp(-d * 3));
                    }
                    // dua blip logam khas ROG, lalu denting
                    double[] bt = {0.06, 0.14}, bfq = {1175, 1568};
                    for (int k = 0; k < 2; k++) {
                        double bd = d - bt[k];
                        if (bd >= 0 && bd < 0.1) v += 0.13 * Math.exp(-bd * 26) * (Math.sin(TAU * bfq[k] * bd) > 0 ? 1 : -1);
                    }
                    v += 0.09 * Math.exp(-d * 3.2) * Math.sin(TAU * 2093 * d);
                }
            } else {
                double u = t / 0.55;
                if (u < 1) {
                    double f = 900 * Math.pow(0.1, u);
                    pSw += TAU * f / sr;
                    double saw = 2 * ((pSw / TAU) % 1.0) - 1;
                    v += 0.22 * (1 - u) * (0.5 * saw + 0.5 * Math.sin(pSw));
                    lp += (0.4 - 0.35 * u) * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.25 * (1 - u) * lp;
                }
                double d = t - 0.5;
                if (d >= 0) {
                    v += 0.55 * Math.exp(-d * 9) * Math.sin(TAU * (30 + 25 * Math.exp(-d * 14)) * d);
                    if (d < 0.02) v += 0.2 * (1 - d / 0.02) * (rnd.nextDouble() * 2 - 1);
                }
            }
            o[i] = (float) Math.tanh(v * 1.25);
        }
        short[] out = new short[n];
        int fade = sr / 20;
        for (int i = 0; i < n; i++) {
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (o[i] * g * 0.82f * 32767);
        }
        return out;
    }

    // Suara notifikasi ROG: dua blip logam naik (normal) atau dua dengung rendah (peringatan)
    static short[] synthN(int sr, boolean warn) {
        final double TAU = Math.PI * 2;
        int n = (int) (sr * 0.6);
        short[] out = new short[n];
        java.util.Random rnd = new java.util.Random(5);
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (!warn) {
                double[] st = {0, 0.09}, fq = {1175, 1568};
                for (int k = 0; k < 2; k++) {
                    double d = t - st[k];
                    if (d >= 0 && d < 0.3) v += 0.30 * Math.exp(-d * 14) * (0.55 * (Math.sin(TAU * fq[k] * d) > 0 ? 1 : -1) + 0.45 * Math.sin(TAU * fq[k] * 2 * d));
                }
                if (t < 0.12) v += 0.18 * (1 - t / 0.12) * (rnd.nextDouble() * 2 - 1);
                if (t >= 0.09) v += 0.12 * Math.exp(-(t - 0.09) * 9) * Math.sin(TAU * 2349 * (t - 0.09));
            } else {
                double[] st = {0, 0.14};
                for (int k = 0; k < 2; k++) {
                    double d = t - st[k];
                    if (d >= 0 && d < 0.3) {
                        double saw = 2 * ((220 * d) % 1.0) - 1;
                        v += 0.34 * Math.exp(-d * 12) * (0.6 * saw + 0.4 * (Math.sin(TAU * 392 * d) > 0 ? 1 : -1));
                    }
                }
            }
            float g = i > n - sr / 25 ? (n - i) / (float) (sr / 25) : 1f;
            out[i] = (short) (Math.tanh(v * 1.2) * g * 0.8 * 32767);
        }
        return out;
    }

    // Suara hapus: sapuan turun logam + retakan glitch + dentuman rendah (all = lebih panjang dan berat)
    static short[] synthD(int sr, boolean all) {
        final double TAU = Math.PI * 2;
        int n = (int) (sr * (all ? 0.85 : 0.42));
        short[] out = new short[n];
        java.util.Random rnd = new java.util.Random(all ? 21 : 22);
        double ph = 0, lp = 0, sw = all ? 0.34 : 0.18;
        int bursts = all ? 4 : 2;
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (t < sw) {
                double u = t / sw, f = (all ? 1800 : 1500) * Math.pow(0.16, u);
                ph += TAU * f / sr;
                v += 0.26 * (1 - u) * (0.55 * (Math.sin(ph) > 0 ? 1 : -1) + 0.45 * Math.sin(ph * 0.5));
            }
            for (int k = 0; k < bursts; k++) {
                double d = t - (0.03 + k * (all ? 0.09 : 0.06));
                if (d >= 0 && d < 0.03) {
                    lp += 0.6 * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.22 * (1 - d / 0.03) * (Math.round(lp * 3) / 3.0);
                }
            }
            double bd = t - (all ? 0.30 : 0.12);
            if (bd >= 0) {
                double fb = (all ? 30 : 48) + (all ? 26 : 30) * Math.exp(-bd * 14);
                v += (all ? 0.85 : 0.6) * Math.exp(-bd * (all ? 4.2 : 9)) * Math.sin(TAU * fb * bd);
                if (bd < 0.02) v += 0.25 * (1 - bd / 0.02) * (rnd.nextDouble() * 2 - 1);
            }
            int fade = sr / 25;
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (Math.tanh(v * 1.25) * g * 0.8 * 32767);
        }
        return out;
    }

    synchronized void stopBoot() {
        stopX();
        if (bootTrack == null) return;
        try { bootTrack.setVolume(0f); bootTrack.stop(); } catch (Throwable e) { }
        try { bootTrack.release(); } catch (Throwable e) { }
        bootTrack = null;
    }

    static short[] synthBoot(int sr) {
        final double TAU = Math.PI * 2, T = 1.85;          // T = momen "hantaman" saat bilah muat penuh
        int n = (int) (sr * 3.0);
        float[] o = new float[n];
        java.util.Random rnd = new java.util.Random(7);
        double pSub = 0, pSw = 0, lp = 0;
        double[] bf = {392, 466, 587, 698, 880};            // nada tiap bilah equalizer
        double[] cf = {220, 330, 440, 660};                 // akor penutup
        double[] cp = new double[cf.length];
        float glitch = 0; int gl = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) sr, v = 0;
            if (t < T) {
                double u = t / T;
                // dengung rendah yang naik
                pSub += TAU * (38 + 62 * u) / sr;
                v += 0.34 * Math.pow(u, 1.4) * Math.sin(pSub);
                // desir angin yang makin terang
                if (t > 0.25) {
                    double a = 0.015 + 0.55 * u * u;
                    lp += a * ((rnd.nextDouble() * 2 - 1) - lp);
                    v += 0.9 * Math.pow((t - 0.25) / (T - 0.25), 2) * lp;
                }
                // sapuan naik (riser)
                if (t > 0.5) {
                    double f = 170 * Math.pow(10, (t - 0.5) / 1.35 * 1.0);
                    pSw += TAU * Math.min(f, 2400) / sr;
                    double ph = (pSw / TAU) % 1.0;
                    double saw = 2 * ph - 1;
                    double e = (t - 0.5) / (T - 0.5);
                    v += 0.10 * e * (0.6 * saw + 0.4 * Math.sin(pSw));
                }
                // bilah equalizer: lima bunyi "tung" naik
                for (int k = 0; k < 5; k++) {
                    double st = 0.10 + 0.10 * k, d = t - st;
                    if (d >= 0 && d < 0.14) {
                        double env = Math.exp(-d * 24);
                        double sq = Math.sin(TAU * bf[k] * d) > 0 ? 1 : -1;
                        v += 0.11 * env * (0.55 * sq + 0.45 * Math.sin(TAU * bf[k] * 2 * d));
                    }
                }
                // glitch: retakan derau pendek mengikuti teks merah-cyan
                if (t > 0.18 && t < 1.2) {
                    if (gl <= 0) {
                        gl = (int) (sr * (0.012 + rnd.nextDouble() * 0.02));
                        glitch = rnd.nextInt(5) == 0 ? 0.16f : 0f;
                        if (rnd.nextInt(9) == 0) gl += (int) (sr * 0.06);
                    }
                    gl--;
                    if (glitch > 0) v += glitch * (Math.round((rnd.nextDouble() * 2 - 1) * 3) / 3.0);
                }
            } else {
                double d = t - T;
                // hantaman: boom rendah + klik + akor + denting tinggi
                double fb = 34 + 46 * Math.exp(-d * 9);
                v += 0.85 * Math.exp(-d * 3.2) * Math.sin(TAU * fb * d);
                if (d < 0.03) v += 0.35 * (1 - d / 0.03) * (rnd.nextDouble() * 2 - 1);
                for (int k = 0; k < cf.length; k++) {
                    cp[k] += TAU * cf[k] / sr;
                    double saw = 2 * ((cp[k] / TAU) % 1.0) - 1;
                    v += 0.07 * Math.exp(-d * 2.4) * (0.5 * Math.sin(cp[k]) + 0.5 * saw * Math.exp(-d * 3));
                }
                v += 0.10 * Math.exp(-d * 4.5) * Math.sin(TAU * 1760 * d);
                v += 0.05 * Math.exp(-d * 3.5) * Math.sin(TAU * 2637 * d);
            }
            o[i] = (float) Math.tanh(v * 1.25);
        }
        short[] out = new short[n];
        int fade = sr / 10;
        for (int i = 0; i < n; i++) {
            float g = i > n - fade ? (n - i) / (float) fade : 1f;
            out[i] = (short) (o[i] * g * 0.82f * 32767);
        }
        return out;
    }

    void js(String code) { runOnUiThread(() -> web.evaluateJavascript(code, null)); }

    class Bridge {
        @JavascriptInterface public String stats() {
            try {
                ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
                int n = Runtime.getRuntime().availableProcessors();
                long cur = 0, max = 0;
                for (int i = 0; i < n; i++) {
                    String base = "/sys/devices/system/cpu/cpu" + i + "/cpufreq/";
                    cur = Math.max(cur, readL(base + "scaling_cur_freq"));
                    max = Math.max(max, readL(base + "cpuinfo_max_freq"));
                }
                JSONObject o = new JSONObject();
                o.put("ramT", mi.totalMem); o.put("ramA", mi.availMem);
                o.put("stT", sf.getTotalBytes()); o.put("stF", sf.getAvailableBytes());
                o.put("cpu", cur); o.put("cpuMax", max); o.put("cores", n);
                o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        long readL(String p) {
            try (BufferedReader r = new BufferedReader(new FileReader(p))) {
                return Long.parseLong(r.readLine().trim());
            } catch (Exception e) { return -1; }
        }

        @JavascriptInterface public void apps() {
            new Thread(() -> {
                try {
                    PackageManager pm = getPackageManager();
                    Intent i = new Intent(Intent.ACTION_MAIN);
                    i.addCategory(Intent.CATEGORY_LAUNCHER);
                    JSONArray arr = new JSONArray();
                    for (ResolveInfo r : pm.queryIntentActivities(i, 0)) {
                        String pkg = r.activityInfo.packageName;
                        if (pkg.equals(getPackageName())) continue;
                        JSONObject o = new JSONObject();
                        o.put("p", pkg);
                        o.put("n", r.loadLabel(pm).toString());
                        o.put("i", icon(r.loadIcon(pm)));
                        arr.put(o);
                    }
                    js("onApps(" + arr + ")");
                } catch (Exception e) { js("onApps([])"); }
            }).start();
        }

        String icon(Drawable d) {
            int sz = 72;
            Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
            d.setBounds(0, 0, sz, sz);
            d.draw(new Canvas(bm));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.PNG, 100, bo);
            bm.recycle();
            return "data:image/png;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        }

        @JavascriptInterface public boolean launch(String pkg) {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        }

        int killBg() {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            int n = 0;
            for (ApplicationInfo a : getPackageManager().getInstalledApplications(0)) {
                if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || a.packageName.equals(getPackageName())) continue;
                am.killBackgroundProcesses(a.packageName);
                n++;
            }
            return n;
        }

        @JavascriptInterface public int clean() { return killBg(); }

        // ===== SHIZUKU =====
        int shzState() {
            try {
                if (!Shizuku.pingBinder()) return 0;
                return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ? 2 : 1;
            } catch (Throwable t) { return 0; }
        }

        @JavascriptInterface public int shz() { return shzState(); }

        @JavascriptInterface public void shzAsk() {
            try {
                if (Shizuku.pingBinder()) {
                    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(77);
                    return;
                }
            } catch (Throwable t) { }
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"));
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }

        @JavascriptInterface public void shzGrant() {
            new Thread(() -> {
                JSONArray r = new JSONArray();
                try {
                    if (shzState() == 2) {
                        String p = getPackageName();
                        String[][] c = {
                            {"WRITE_SECURE_SETTINGS", "pm grant " + p + " android.permission.WRITE_SECURE_SETTINGS"},
                            {"SYSTEM_ALERT_WINDOW", "appops set " + p + " SYSTEM_ALERT_WINDOW allow"},
                            {"WRITE_SETTINGS", "appops set " + p + " WRITE_SETTINGS allow"},
                            {"DND", "cmd notification allow_dnd " + p},
                            {"USAGE_STATS", "appops set " + p + " GET_USAGE_STATS allow"}};
                        for (String[] x : c) {
                            Sh s = run(x[1]);
                            r.put(st(x[0], s.rc == 0, s.out.trim()));
                        }
                    }
                    JSONObject o = new JSONObject();
                    o.put("r", r);
                    js("onShz(" + o + ")");
                } catch (Exception e) { js("onShz({\"r\":[]})"); }
            }).start();
        }

        // ===== OPTIMEZ =====
        class Sh { int rc = -1; String out = ""; }

        // Jalankan perintah shell: lewat Shizuku bila siap, kalau tidak sebagai aplikasi biasa
        Sh run(String line) {
            Sh r = new Sh();
            try {
                Process p;
                if (shzState() == 2) {
                    java.lang.reflect.Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
                    m.setAccessible(true);
                    p = (Process) m.invoke(null, new Object[]{new String[]{"sh", "-c", line + " 2>&1"}, null, null});
                } else {
                    p = new ProcessBuilder("sh", "-c", line + " 2>&1").start();
                }
                StringBuilder sb = new StringBuilder();
                try (InputStream in = p.getInputStream()) {
                    byte[] b = new byte[512]; int k;
                    while ((k = in.read(b)) > 0) sb.append(new String(b, 0, k));
                }
                r.rc = p.waitFor();
                r.out = sb.toString();
                p.destroy();
            } catch (Throwable e) { r.out = String.valueOf(e.getMessage()); }
            return r;
        }

        JSONObject st(String k, boolean ok, String d) throws Exception {
            JSONObject o = new JSONObject();
            o.put("k", k); o.put("ok", ok); o.put("d", d);
            return o;
        }

        SharedPreferences pr() { return getSharedPreferences("opz", MODE_PRIVATE); }

        void remember(String k, float cur) {
            if (!pr().contains(k)) pr().edit().putFloat(k, cur).apply();
        }

        long freeBytes() { return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes(); }

        long wipe(File d) {
            long n = 0;
            File[] k = d == null ? null : d.listFiles();
            if (k == null) return 0;
            for (File c : k) {
                if (c.isDirectory()) n += wipe(c); else n += c.length();
                c.delete();
            }
            return n;
        }

        // Tanpa Shizuku (Android 8+): meminta ruang besar membuat sistem membuang cache semua aplikasi
        boolean trimSystemCache() {
            if (Build.VERSION.SDK_INT < 26) return false;
            File f = new File(getCacheDir(), "trim.tmp");
            try {
                StorageManager sm = (StorageManager) getSystemService(Context.STORAGE_SERVICE);
                long can = sm.getAllocatableBytes(StorageManager.UUID_DEFAULT);
                long free = freeBytes();
                if (can - free < (16L << 20)) return true;
                try (FileOutputStream o = new FileOutputStream(f)) {
                    sm.allocateBytes(o.getFD(), can - (8L << 20));
                }
                return true;
            } catch (Exception e) { return false; }
            finally { f.delete(); }
        }

        JSONObject junk() throws Exception {
            long before = freeBytes();
            wipe(getCacheDir());
            wipe(getExternalCacheDir());
            boolean sys = shzState() == 2 ? run("pm trim-caches 999G").rc == 0 : trimSystemCache();
            try { Thread.sleep(400); } catch (InterruptedException e) { }
            long freed = Math.max(0, freeBytes() - before);
            String d = freed > 1048576 ? (freed / 1048576) + " MB sampah dibersihkan" : "Sudah bersih";
            if (!sys) d += " (cache aplikasi lain tidak terjangkau)";
            JSONObject o = st("opJunk", true, d);
            o.put("freed", freed);
            return o;
        }

        JSONObject bg() throws Exception {
            int n = killBg();
            if (shzState() == 2) run("am kill-all");
            JSONObject o = st("opBg", true, n + " aplikasi latar ditutup");
            o.put("n", n);
            return o;
        }

        String[] ANIM = {Settings.Global.WINDOW_ANIMATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE, Settings.Global.ANIMATOR_DURATION_SCALE};

        boolean putAnim(String k, float v) {
            if (shzState() == 2) run("settings put global " + k + " " + v);
            else {
                try { Settings.Global.putFloat(getContentResolver(), k, v); } catch (SecurityException e) { return false; }
            }
            return Settings.Global.getFloat(getContentResolver(), k, -1f) == v;
        }

        JSONObject anim() throws Exception {
            boolean ok = true;
            for (String k : ANIM) {
                remember("a_" + k, Settings.Global.getFloat(getContentResolver(), k, 1f));
                ok &= putAnim(k, 0f);
            }
            return st("opAnim", ok, ok ? "Animasi jendela, transisi, dan animator = 0x" : "Butuh Shizuku agar animasi bisa dimatikan");
        }

        boolean restoreAnim() {
            boolean ok = true;
            for (String k : ANIM) {
                float cur = Settings.Global.getFloat(getContentResolver(), k, 1f);
                if (pr().contains("a_" + k)) ok &= putAnim(k, pr().getFloat("a_" + k, 1f));
                else if (cur == 0f) ok &= putAnim(k, 1f);   // tersisa 0x tapi nilai asal tidak tercatat
                pr().edit().remove("a_" + k).apply();
            }
            return ok;
        }

        boolean logIs(String kb) {
            String o = run("logcat -g").out.toLowerCase(Locale.US);
            return o.contains("ring buffer is " + kb + " kib") || o.contains("ring buffer is " + kb + "kb");
        }

        JSONObject logBuf() throws Exception {
            run("logcat -G 64K");
            boolean ok = logIs("64");
            return st("opLog", ok, ok ? "Buffer log = 64K" : "Butuh Shizuku agar buffer log bisa diubah");
        }

        boolean on(JSONObject c, String k) { return c.optBoolean(k, false) || c.optInt(k, 0) != 0; }

        @JavascriptInterface public void optimez(String cfg) {
            new Thread(() -> {
                try {
                    JSONObject c = new JSONObject(cfg);
                    ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
                    ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                    am.getMemoryInfo(mi);
                    long ramB = mi.availMem;
                    JSONArray r = new JSONArray();
                    if (on(c, "opJunk")) r.put(junk());
                    if (on(c, "opBg")) r.put(bg());
                    if (on(c, "opAnim")) r.put(anim());
                    if (on(c, "opLog")) r.put(logBuf());
                    try { Thread.sleep(700); } catch (InterruptedException e) { }
                    am.getMemoryInfo(mi);
                    JSONObject o = new JSONObject();
                    o.put("r", r); o.put("ramB", ramB); o.put("ramA", mi.availMem);
                    js("onOptimez(" + o + ")");
                } catch (Exception e) { js("onOptimez({\"r\":[],\"err\":1})"); }
            }).start();
        }

        @JavascriptInterface public void normal(String cfg) {
            new Thread(() -> {
                try {
                    JSONObject c = new JSONObject(cfg);
                    JSONArray r = new JSONArray();
                    if (on(c, "opAnim")) r.put(st("opAnim", restoreAnim(), "Skala animasi dikembalikan"));
                    if (on(c, "opLog")) {
                        if (logIs("64")) run("logcat -G 256K");
                        r.put(st("opLog", !logIs("64"), "Buffer log kembali 256K"));
                    }
                    JSONObject o = new JSONObject();
                    o.put("r", r);
                    js("onNormal(" + o + ")");
                } catch (Exception e) { js("onNormal({\"r\":[]})"); }
            }).start();
        }

        // Game Mode (Android 12+), upaya terbaik lewat Shizuku
        @JavascriptInterface public void gameMode(String pkg, boolean on) {
            if (shzState() != 2 || !pkg.matches("[A-Za-z0-9_.]+")) return;
            new Thread(() -> {
                if (on) {
                    Sh r = run("cmd game set --mode performance " + pkg);
                    if (r.rc != 0 || r.out.toLowerCase(Locale.US).contains("unknown")) run("cmd game mode performance " + pkg);
                } else run("cmd game reset " + pkg);
            }).start();
        }

        @JavascriptInterface public void bootSound() {
            new Thread(() -> {
                try {
                    final int sr = 22050;
                    short[] pcm = synthBoot(sr);
                    AudioTrack tr = new AudioTrack(
                        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                        new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                        pcm.length * 2, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
                    tr.write(pcm, 0, pcm.length);
                    synchronized (MainActivity.this) {
                        if (isFinishing() || isDestroyed()) { tr.release(); return; }
                        stopBoot();
                        bootTrack = tr;
                        tr.play();
                    }
                } catch (Throwable e) { }
            }).start();
        }

        @JavascriptInterface public void bootStop() { stopBoot(); }

        void playX(short[] pcm, int sr) {
            try {
                AudioTrack tr = new AudioTrack(
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                    pcm.length * 2, AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE);
                tr.write(pcm, 0, pcm.length);
                synchronized (MainActivity.this) {
                    if (isFinishing() || isDestroyed()) { tr.release(); return; }
                    stopX();
                    xTrack = tr;
                    tr.play();
                }
            } catch (Throwable e) { }
        }

        @JavascriptInterface public void xSound(boolean on) {
            new Thread(() -> playX(synthX(22050, on), 22050)).start();
        }

        @JavascriptInterface public void notifSound(boolean warn) {
            new Thread(() -> playX(synthN(22050, warn), 22050)).start();
        }

        @JavascriptInterface public void delSound(boolean all) {
            new Thread(() -> playX(synthD(22050, all), 22050)).start();
        }

        @JavascriptInterface public void tick() {
            runOnUiThread(() -> web.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY));
        }

        long[] lastCpu = null;

        // Beban CPU dari /proc/stat (butuh Shizuku di Android 8+). -1 = tidak tersedia, -2 = sampel pertama
        @JavascriptInterface public void cpu() {
            new Thread(() -> {
                int pct = -1;
                try {
                    String line = null;
                    try (BufferedReader r = new BufferedReader(new FileReader("/proc/stat"))) { line = r.readLine(); } catch (Exception e) { }
                    if ((line == null || !line.startsWith("cpu")) && shzState() == 2) line = run("head -n 1 /proc/stat").out.trim();
                    if (line != null && line.startsWith("cpu")) {
                        String[] p = line.split("\\s+");
                        long idle = 0, total = 0;
                        for (int i = 1; i < p.length && i < 9; i++) {
                            long v = Long.parseLong(p[i]);
                            total += v;
                            if (i == 4 || i == 5) idle += v;
                        }
                        synchronized (Bridge.this) {
                            if (lastCpu == null || total <= lastCpu[1]) pct = -2;
                            else pct = (int) Math.round(100.0 * ((total - lastCpu[1]) - (idle - lastCpu[0])) / (total - lastCpu[1]));
                            lastCpu = new long[]{idle, total};
                        }
                    }
                } catch (Exception e) { }
                js("onCpu(" + pct + ")");
            }).start();
        }

        @JavascriptInterface public void ping() {
            new Thread(() -> {
                long ms = -1;
                try (Socket s = new Socket()) {
                    long t = System.nanoTime();
                    s.connect(new InetSocketAddress("8.8.8.8", 53), 2000);
                    ms = (System.nanoTime() - t) / 1000000;
                } catch (Exception e) { }
                js("onPing(" + ms + ")");
            }).start();
        }

        @JavascriptInterface public String battery() {
            try {
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                JSONObject o = new JSONObject();
                o.put("pct", b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / b.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
                o.put("temp", b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0);
                o.put("chg", b.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING);
                o.put("v", b.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0));
                o.put("hl", b.getIntExtra(BatteryManager.EXTRA_HEALTH, 0));
                try {
                    BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
                    int ua = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                    if (ua != Integer.MIN_VALUE) {
                        int a = Math.abs(ua);
                        o.put("ma", a > 20000 ? a / 1000 : a);
                    }
                } catch (Throwable e) { }
                int th = -1;
                if (Build.VERSION.SDK_INT >= 29) {
                    try { th = ((PowerManager) getSystemService(POWER_SERVICE)).getCurrentThermalStatus(); } catch (Throwable e) { }
                }
                o.put("th", th);
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }

        // ===== v2.0: jaringan, clipboard =====
        @JavascriptInterface public String netInfo() {
            JSONObject o = new JSONObject();
            try {
                ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
                NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
                String t = "none";
                if (nc != null) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) t = "wifi";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) t = "cell";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) t = "eth";
                    else t = "other";
                }
                o.put("t", t);
                if (t.equals("wifi")) {
                    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                    WifiInfo wi = wm.getConnectionInfo();
                    if (wi != null) { o.put("rssi", wi.getRssi()); o.put("link", wi.getLinkSpeed()); }
                }
            } catch (Throwable e) { }
            return o.toString();
        }

        @JavascriptInterface public void pingTest(String host, int port, int count) {
            final String h = host == null ? "" : host;
            final int pt = port > 0 && port < 65536 ? port : 53;
            final int n = Math.max(1, Math.min(count, 30));
            if (!h.matches("[A-Za-z0-9.\\-]+")) { js("onPingTest(null)"); return; }
            new Thread(() -> {
                long min = Long.MAX_VALUE, max = 0, sum = 0, prev = -1, jsum = 0;
                int ok = 0, jn = 0;
                for (int k = 0; k < n; k++) {
                    try (Socket s = new Socket()) {
                        long t = System.nanoTime();
                        s.connect(new InetSocketAddress(h, pt), 1500);
                        long ms = (System.nanoTime() - t) / 1000000;
                        ok++; sum += ms; min = Math.min(min, ms); max = Math.max(max, ms);
                        if (prev >= 0) { jsum += Math.abs(ms - prev); jn++; }
                        prev = ms;
                    } catch (Exception e) { }
                    try { Thread.sleep(150); } catch (InterruptedException e) { }
                }
                try {
                    JSONObject o = new JSONObject();
                    o.put("n", n); o.put("ok", ok);
                    o.put("avg", ok > 0 ? sum / ok : -1);
                    o.put("min", ok > 0 ? min : -1);
                    o.put("max", ok > 0 ? max : -1);
                    o.put("jit", jn > 0 ? jsum / jn : 0);
                    o.put("loss", (n - ok) * 100 / n);
                    js("onPingTest(" + o + ")");
                } catch (Exception e) { js("onPingTest(null)"); }
            }).start();
        }

        @JavascriptInterface public void copy(String text) {
            runOnUiThread(() -> {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("OptimezRiff", text));
                } catch (Exception e) { }
            });
        }

        @JavascriptInterface public String paste() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                ClipData d = cm.getPrimaryClip();
                if (d != null && d.getItemCount() > 0) {
                    CharSequence c = d.getItemAt(0).coerceToText(MainActivity.this);
                    return c == null ? "" : c.toString();
                }
            } catch (Exception e) { }
            return "";
        }

        @JavascriptInterface public boolean canOverlay() { return Settings.canDrawOverlays(MainActivity.this); }
        @JavascriptInterface public void askOverlay() {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public void overlay(boolean on, int skin, String pkg, int size, int alpha, int hudColor) {
            Intent i = new Intent(MainActivity.this, OverlayService.class).putExtra("skin", skin).putExtra("pkg", pkg == null ? "" : pkg)
                .putExtra("size", size).putExtra("alpha", alpha).putExtra("hudColor", hudColor);
            if (on) { if (Settings.canDrawOverlays(MainActivity.this)) startService(i); }
            else stopService(i);
        }

        @JavascriptInterface public void ovReset() {
            pr().edit().remove("ovx").remove("ovy").apply();
            final OverlayService o = OverlayService.inst;
            if (o != null) o.h.post(o::resetPos);
        }

        @JavascriptInterface public boolean hasUsage() {
            try {
                AppOpsManager a = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
                int m = a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
                return m == AppOpsManager.MODE_ALLOWED
                    || (m == AppOpsManager.MODE_DEFAULT && checkSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED);
            } catch (Throwable e) { return false; }
        }
        @JavascriptInterface public void askUsage() {
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + getPackageName()));
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Exception e) { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        }

        @JavascriptInterface public boolean hasDnd() {
            return ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).isNotificationPolicyAccessGranted();
        }
        @JavascriptInterface public void askDnd() {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public void dnd(boolean on) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm.isNotificationPolicyAccessGranted())
                nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
        }

        @JavascriptInterface public boolean hasSecure() {
            return checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
        }
        @JavascriptInterface public boolean setDns(String host) {
            try {
                if (host == null || host.isEmpty()) {
                    Settings.Global.putString(getContentResolver(), "private_dns_mode", "opportunistic");
                } else {
                    Settings.Global.putString(getContentResolver(), "private_dns_specifier", host);
                    Settings.Global.putString(getContentResolver(), "private_dns_mode", "hostname");
                }
                return true;
            } catch (Exception e) { return false; }
        }
        @JavascriptInterface public void dnsTest() {
            new Thread(() -> {
                String[][] d = {{"Google", "8.8.8.8", "dns.google"}, {"Cloudflare", "1.1.1.1", "one.one.one.one"},
                    {"Quad9", "9.9.9.9", "dns.quad9.net"}, {"AdGuard", "94.140.14.14", "dns.adguard.com"}};
                JSONArray arr = new JSONArray();
                for (String[] x : d) {
                    long sum = 0; int ok = 0;
                    for (int k = 0; k < 3; k++) {
                        try (Socket s = new Socket()) {
                            long t = System.nanoTime();
                            s.connect(new InetSocketAddress(x[1], 53), 2000);
                            sum += (System.nanoTime() - t) / 1000000; ok++;
                        } catch (Exception e) { }
                    }
                    try {
                        JSONObject o = new JSONObject();
                        o.put("n", x[0]); o.put("h", x[2]); o.put("ms", ok > 0 ? sum / ok : -1);
                        arr.put(o);
                    } catch (Exception e) { }
                }
                js("onDns(" + arr + ")");
            }).start();
        }

        @JavascriptInterface public String getBright() {
            try {
                JSONObject o = new JSONObject();
                o.put("v", Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128));
                o.put("m", Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 1));
                return o.toString();
            } catch (Exception e) { return "{}"; }
        }
        @JavascriptInterface public void setBright(int v, int m) {
            try {
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, m);
                Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, v);
            } catch (Exception e) { }
        }

        @JavascriptInterface public String pending() {
            String p = pending; pending = null; return p == null ? "" : p;
        }

        @JavascriptInterface public void shortcuts(String json) {
            if (Build.VERSION.SDK_INT < 25) return;
            try {
                ShortcutManager sm = getSystemService(ShortcutManager.class);
                JSONArray a = new JSONArray(json);
                PackageManager pm = getPackageManager();
                List<ShortcutInfo> l = new ArrayList<>();
                for (int i = 0; i < a.length() && i < 4; i++) {
                    JSONObject o = a.getJSONObject(i);
                    String p = o.getString("p");
                    Intent in = new Intent(MainActivity.this, MainActivity.class).setAction(Intent.ACTION_VIEW).putExtra("pkg", p);
                    Drawable d = pm.getApplicationIcon(p);
                    Bitmap bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(new Canvas(bm));
                    l.add(new ShortcutInfo.Builder(MainActivity.this, p).setShortLabel(o.getString("n"))
                        .setIcon(Icon.createWithBitmap(bm)).setIntent(in).build());
                }
                sm.setDynamicShortcuts(l);
            } catch (Exception e) { }
        }

        @JavascriptInterface public float maxHz() {
            float m = 60;
            try {
                for (Display.Mode x : getWindowManager().getDefaultDisplay().getSupportedModes()) m = Math.max(m, x.getRefreshRate());
            } catch (Exception e) { }
            return m;
        }
        @JavascriptInterface public boolean canWrite() { return Settings.System.canWrite(MainActivity.this); }
        @JavascriptInterface public void askWrite() {
            startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        @JavascriptInterface public boolean setHz(float min, float peak) {
            try {
                Settings.System.putFloat(getContentResolver(), "min_refresh_rate", min);
                Settings.System.putFloat(getContentResolver(), "peak_refresh_rate", peak);
                return true;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
    }
}
