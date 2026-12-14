# OptimezRiff Game Space — v10.0 "NOVA"

Update terbesar sejauh ini: 3 tab jadi 5 tab, dua halaman baru, profil per game, laporan sesi, tema AMOLED, dan splash animasi.

## Baru
- **Tab MONITOR** — grafik live (60 detik terakhir) untuk RAM, CPU, suhu baterai, ping, dan baterai.
  Tiap kartu menampilkan nilai sekarang plus MIN / RATA / MAKS. Hanya berjalan saat tab terbuka (hemat baterai).
- **SARAN PINTAR** — aturan berbasis kondisi nyata (RAM, suhu, baterai, penyimpanan, Shizuku, Game Space) dengan penanda hijau / kuning / merah.
- **Tab PROFIL** — level & XP dengan cincin animasi dan latar aurora, streak harian, total waktu main, jumlah optimasi,
  grafik 7 hari, 8 lencana heksagon, dan game teratas.
  XP = 2 per menit main + 20 per OPTIMIZE NOW + 10 per sesi. Rank: ROOKIE > SCOUT > RAIDER > VETERAN > ELITE > CHAMPION > LEGEND > MYTHIC.
- **PROFIL PER GAME** — di kartu game (di bawah nama game) pilih AUTO / HEMAT / SEIMBANG / PERFORMA / TURBO untuk game itu.
  Refresh rate dan sentuhan dipasang saat game dibuka lalu dikembalikan ke nilai sebelumnya saat keluar.
- **LAPORAN SESI** — tiap sesi game dicatat otomatis: durasi, suhu puncak, baterai terpakai, rata-rata FPS (bila HUD/panel dibuka). Tampil di tab MONITOR.
- **MODE AMOLED** (Setelan > Tampilan) — hitam pekat murni.
- **SPLASH NOVA** — naga dan bola energi saat aplikasi dibuka (sekali per proses).

## Teknis
- File baru: `Ui.kt` (palet, helper, Aurora, LevelRing, BadgeView), `Monitor.kt` (Spark, Insight, MonitorPage), `Stats.kt` (Prof, Sess, Rank, PlayerPage).
- `GameSpaceService`: pencatat sesi (`saveSession`, `batNow`) dan pemasangan / pemulihan profil per game.
- `Extras.kt`: `Play.add` juga menyimpan total waktu main seumur hidup (`life_secs`).
- `MainActivity`: 5 tab, palet jadi `var` (AMOLED), splash, baris profil per game, penghitung optimasi (`opt_cnt`).
- versionCode 16, versionName 10.0.

## Catatan
Belum dikompilasi di sini (tidak ada kotlinc / jaringan). Build lewat GitHub Actions; bila ada error kompilasi, kirim lognya.
