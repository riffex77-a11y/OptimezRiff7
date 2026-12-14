# OptimezRiff Game Space — v7.2 (layar utama baru)

Semua perubahan ada di layar utama Game Space (tab GAME). Tidak ada halaman baru; navigasi,
izin, opsi bermain, daftar PILIH GAME, tab BOOST/REKAM/TERMINAL/SETELAN tidak diubah.

## Layar utama (urutan dari atas)
1. Header GAME SPACE + pill status (AKTIF / NONAKTIF / IZIN KURANG / SETUP).
2. Carousel game pilihan
   - Geser mulus, snap ke tengah, kartu terpilih membesar (scale) dan bercahaya merah.
   - Ketuk kartu di samping untuk memusatkannya. Indikator titik dan penghitung 01 / 05.
   - Tombol PLAY membuka game terpilih langsung. Pilihan terakhir diingat.
   - Isi carousel = game yang diaktifkan di daftar PILIH GAME (berubah langsung saat saklar diubah).
3. OPTIMIZE NOW (animasi scanning + progres nyata)
   - Junk Cleaner: ukur cache (nyata), bersihkan cache app ini + trim cache semua app (Shizuku), hitung selisih.
   - Log Buffer 64 KB: logcat -G 64K lalu diverifikasi dengan logcat -g (Shizuku).
   - Animation Scale OFF: window/transisi/animator = 0, diverifikasi dengan membaca Settings.
   - Optimasi background: hentikan proses latar app pihak ketiga; game terpilih dilindungi.
     Tanpa Shizuku memakai killBackgroundProcesses (terbatas).
   - Progres naik hanya saat langkah benar-benar selesai. Status per fitur: OK / sebagian / dilewati / gagal.
   - Hasil terakhir disimpan dan masuk riwayat aktivitas.
4. Status perangkat: FPS (SurfaceFlinger, butuh Shizuku), RAM bebas, suhu baterai, penyimpanan.
   "--" bila tidak didukung. Pembaruan tiap 2 dtk hanya saat tab GAME tampil.

## Teknis
- File baru: GameHome.kt (ikon garis, carousel, tombol scanning, tile), Optimizer.kt (engine optimasi).
- Animasi baru digerakkan oleh waktu/posisi gulir, bukan ValueAnimator, jadi tetap jalan
  setelah Animation Scale diset OFF.
- Izin baru di manifest: KILL_BACKGROUND_PROCESSES (izin biasa, otomatis diberikan).
- Fps.read dibuat @Synchronized (dipakai bersama layanan).
- versionCode 9, versionName 7.2.
