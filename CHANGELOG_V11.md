# OptimezRiff Game Space — v11.0 "OUROBOROS"

## Animasi
- **Naga diganti ular Ouroboros** (`Snake.kt`, menggantikan `Dragon.kt`), meniru video referensi: cincin tertutup, **kepala membuka rahang dan menggigit ekornya sendiri** (ekor menyempit masuk ke mulut), sisik kisi putih terus mengalir memutar ke arah kepala, taring, mata menyala, lidah bercabang menjulur ke dalam cincin.
- Badan ular = indikator progres. Bagian dari kepala yang menyala mengikuti progres OPTIMIZE NOW atau skor kesiapan; ada titik cahaya di ujung progres. Sisik merayap pelan sepanjang badan, makin cepat saat optimasi berjalan.
- Dipakai di layar GAME (kartu KESIAPAN BERMAIN) dan splash. Lencana "NAGA" di tab PROFIL jadi "ULAR".

## Game Space (overlay saat main)
- **Tiga sistem profil digabung jadi satu.** Dulu ada profil global, profil per game, dan "PERFORMANCE MODE" di panel (STANDAR / DINAMIS / X-MODE) yang mengubah pengaturan global dan tidak dikembalikan saat keluar game. Kini panel memakai profil yang sama dengan aplikasi (HEMAT / SEIMBANG / PERFORMA / TURBO): disimpan sebagai profil game itu dan otomatis dikembalikan saat keluar. Deskripsi profil dipusatkan di `Prof`.
- **AUTO-BOOST** memakai mode pembersihan dari profil game itu, bukan nilai global.
- **PELINDUNG SUHU** (baru, saklar di panel dan di tab GAME, default ON): bila suhu baterai >= 44°C dan profil PERFORMA/TURBO, profil diturunkan sementara ke SEIMBANG dan muncul banner. Tidak mengubah pilihan tersimpan; jeda 3 menit antar pemicu.
- **Suhu puncak sesi sekarang akurat.** Sebelumnya hanya dibaca saat sesi berakhir (dan HUD/panel harus terbuka); kini dicatat tiap 2 detik selama game aktif.
- Toast keluar game menampilkan suhu puncak. Kartu game di tab GAME menampilkan sesi terakhir (durasi dan suhu puncak).

## Tambah game lewat sistem HP
- Daftar panjang "PILIH GAME" beserta kolom cari dihapus. Gantinya **GAME SAYA**:
  - **+ TAMBAH GAME** membuka pemilih aplikasi bawaan Android (`ACTION_PICK_ACTIVITY`). Bila ROM tidak punya pemilih itu, muncul dialog daftar aplikasi dari PackageManager.
  - **DETEKSI OTOMATIS** menambah semua aplikasi yang ditandai sistem sebagai game.
  - Tombol ✕ di tiap baris untuk menghapus. Karusel kosong juga bisa diketuk untuk menambah.
- Nama dan ikon dibaca langsung dari PackageManager; game yang sudah di-uninstall dilewati.

## Fitur sama digabung
- Tombol OPTIMIZE NOW dan ikon naga/ular dulu sama-sama memicu optimasi. Kini hanya tombol yang memicu; ular hanya menampilkan progres dan skor.
- **BERSIHKAN CACHE** dihapus karena OPTIMIZE NOW sudah menjalankan trim cache (Junk Cleaner).
- **Terapkan otomatis** dan **Game Space otomatis** digabung jadi satu saklar di Setelan.
- Grid 6 kartu di tab GAME (RAM, suhu, baterai, ping, penyimpanan) menduplikasi tab MONITOR. Tersisa kartu FPS (khusus game terpilih); skor kesiapan tetap menampilkan RAM / suhu / disk.
- Kartu status Game Space tidak lagi muncul bersama banner "izin dicabut" (isinya sama).
- Kode mati dibuang: `toggleGs`, `gsSw`, `toggleAuto`, `pingOnce`, `cleanCache`, `filterGames`.

## Teknis
- `Games.resolve()` baru di `Util.kt`. versionCode 17, versionName 11.0.
- Belum dikompilasi di sini (tidak ada kotlinc / jaringan). Build lewat GitHub Actions; bila ada error kompilasi, kirim lognya.
