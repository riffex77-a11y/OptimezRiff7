# OptimezRiff 15.0 — ROG Game Space Evolution

## Fokus produk
- Halaman GAME tetap menjadi halaman utama dan pusat pengalaman Game Space.
- Navigasi diringkas menjadi GAME, MONITOR, PROFIL, DEVICE, dan SETELAN.
- Terminal shell generik beserta fitur import/eksekusi `.sh` dihapus dari UI agar produk lebih fokus pada gaming dan mengurangi risiko menjalankan perintah berprivilege secara tidak sengaja.
- Palet visual diperbarui ke navy/graphite gelap dengan aksen merah gaming yang lebih hidup.

## Perbaikan teknis
- Pembacaan frekuensi CPU kini mendeteksi semua direktori `cpuN`; tidak lagi membatasi pemeriksaan sampai 12 core.
- Label monitor diperjelas: CPU CLOCK adalah frekuensi, bukan utilisasi CPU; NETWORK LATENCY adalah tes koneksi TCP ke 1.1.1.1:53, bukan ping server game.
- Mode optimasi tanpa Shizuku tidak lagi mengirim permintaan penghentian ke seluruh aplikasi pihak ketiga. Android dibiarkan mengelola proses latar.
- Perintah global `am kill-all` dihapus. Mode Shizuku tetap membatasi target pada proses cached pihak ketiga yang lolos filter proteksi.
- Versi aplikasi dinaikkan ke 15.0 / versionCode 21 tanpa mengubah application ID atau format preferensi lokal.

## Validasi
- Struktur source dan perubahan statis diperiksa.
- APK belum dikompilasi dan belum diuji pada perangkat karena Gradle/Android SDK tidak tersedia di lingkungan ini. Build CI/Android Studio dan pengujian perangkat nyata wajib dilakukan sebelum rilis.
