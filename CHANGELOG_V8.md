# OptimezRiff Game Space — v8.0 (satu halaman, lebih simpel)

## Penggabungan
- Tab BOOST dan GAME digabung menjadi satu halaman GAME. Lingkaran BOOST dihapus karena OPTIMIZE NOW
  sudah mencakup semua langkahnya (animasi, log, sentuhan, refresh rate, RAM, cache) plus Game Mode dan pemindaian.
- Tab REKAM dihapus; Screenshot dan Rekam Layar pindah ke kartu AKSES CEPAT.
- Navigasi bawah kini 3 tab: GAME, TERMINAL, SETELAN.
- Status perangkat yang dobel (RAM, suhu, Hz, ping) disatukan menjadi satu grid 6 kartu.
- Mode (RINGAN / SEIMBANG / AGRESIF) pindah ke dalam kartu OPTIMIZE NOW.
- Refresh rate, sentuhan, dan "Terapkan otomatis" disatukan di kartu PENYETELAN.
- OPTIMASI APP, BERSIHKAN CACHE, dan KEMBALIKAN KE NORMAL di kartu AKSES CEPAT.

## Urutan halaman GAME
Carousel + PLAY > Kesiapan > OPTIMIZE NOW (+ mode) > Status perangkat > Penyetelan > Akses cepat >
Aktivitas bermain > Status Game Space / izin > Opsi saat bermain > Pilih game > Riwayat.

## Fitur baru
- Kartu BATERAI (persen, mengisi / memakai baterai, tegangan).
- Kartu PING dengan indikator warna (hijau < 60 ms, kuning < 120 ms, merah di atasnya).
- Optimasi saat PLAY: saklar baru di Opsi saat bermain; bila aktif, PLAY menjalankan OPTIMIZE NOW dulu
  lalu membuka game (butuh Shizuku; tanpa Shizuku game langsung dibuka).
- Bagian Opsi saat bermain, Pilih game, dan Riwayat bisa dilipat; status buka/tutup diingat.
- Getar halus saat OPTIMIZE NOW selesai.
- Tombol Rekam berubah merah dan bertuliskan "STOP REKAM" saat merekam; status disinkronkan otomatis.

## Teknis
- MainActivity.kt: buildBoostPage, buildRecordPage, doBoost, miniCard dihapus; baru buildTuneCard, buildQuickCard,
  collapsible, launchGame. Indeks tab bergeser (GAME = 0).
- Widgets.kt (BoostView) dan Act.boost tidak dipakai lagi di layar tetapi dibiarkan agar tidak mengubah file lain.
- versionCode 13, versionName 8.0. Belum dikompilasi di sini (tidak ada kotlinc); build lewat GitHub Actions.
