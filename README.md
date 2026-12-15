# OptimezRiff v2.7.0
Game lobby dan monitor performa untuk Android.

## Baru di 2.7.0
- **Mode Hapus** di Perpustakaan Game (Lobi). Tekan **HAPUS**: tiap kartu game berubah jadi merah dengan tombol heksagon sampah. Ketuk untuk menghapus, kartu pecah glitch lalu menyusut keluar. **Hapus Semua** (dua ketukan untuk konfirmasi; saat kolom pencarian terisi jadi **Hapus Hasil**, hanya game yang tampil). Tekan **SELESAI** untuk keluar.
- **Batalkan (Undo)**: setiap hapus memunculkan bar ROG dengan garis hitung mundur 5 detik. Beberapa hapusan beruntun bisa dibatalkan sekaligus, lengkap dengan profil, favorit, dan jam main.
- **Suara hapus** bergaya ROG (sapuan turun, retakan glitch, dentuman; versi lebih berat untuk Hapus Semua), disintesis di aplikasi. Suara blip saat menambah game dan saat Batalkan.
- **Hapus dari ⚙** (profil game) memakai alur yang sama: animasi, suara, dan bisa dibatalkan.
- **Game baru** yang ditambahkan menyala sekilas di daftar.
- **Keamanan**: nama paket dari intent kini disaring sebelum diteruskan ke WebView (sebelumnya aplikasi lain bisa menyisipkan kode lewat shortcut/intent).

## Sebelumnya di 2.6.0
- **Overlay bisa digeser**: pengaturan Posisi Overlay dihapus. Saat di dalam game, geser overlay dengan jari ke mana saja; posisinya diingat untuk game berikutnya. Ketuk dua kali untuk mengembalikan ke posisi awal. Overlay tetap di dalam layar walau layar diputar. Hanya area overlay yang menangkap sentuhan, sisanya tetap diteruskan ke game.
- **Ukuran Overlay** (Kecil, Sedang, Besar) dan **Transparansi** (100, 80, 60, 40 persen) di Game-Labs.
- **Reset Posisi** dan **Coba Overlay** (kini 12 detik, cukup untuk mencoba menggeser) di Game-Labs.

## Sebelumnya di 2.5.0
- **Perbaikan tema aksen saat Mode X aktif**: Mode X tidak lagi memaksa warna merah. Tombol, bingkai, vinyet denyut, garis Aura, dan banner Mode X semuanya mengikuti tema aksen yang dipilih (sebelumnya hanya cincin Skor Perangkat yang berubah). Warna bawaan ROG Merah tetap tampil merah seperti biasa.
- **Overlay hilang lebih cepat saat keluar game**: pemantauan tiap 0,4 detik (sebelumnya 1,5 detik) dan disembunyikan setelah sekitar 0,8 detik (sebelumnya ±3 detik).
- **3 tema aksen baru**: Magenta, Zamrud, dan Violet.

## Sebelumnya di 2.4.2
- **Perizinan tidak muncul lagi bila sudah lengkap**: layar "Siapkan OptimezRiff" dilewati kalau izin Overlay, Jangan Ganggu, Ubah Setelan, dan Akses Penggunaan sudah aktif. Kalau layar itu muncul otomatis dan semua izin baru saja lengkap, layar menutup sendiri. Tombol "Periksa Izin Aplikasi" di Profil tetap bisa dipakai kapan saja.
- **Notifikasi ROG**: banner miring dengan ikon heksagon, efek kilau, teks glitch, dan garis hitung mundur, menggantikan toast untuk Kembalikan Normal dan Mode X. Cyan untuk normal, merah untuk Mode X, kuning bila ada yang belum berhasil. Dilengkapi suara blip logam singkat.
- Pesan "skala animasi, buffer log" saat mengembalikan normal dihapus, diganti banner singkat.

## Sebelumnya di 2.4.1
- **Suara Mode X** bergaya ROG. Saat dinyalakan: tiga ketukan cepat, sapuan naik, hantaman bass, akor berat, dua blip logam, lalu denting. Saat dimatikan: sapuan turun dan dentuman rendah. Disintesis di aplikasi, mengikuti volume media.

## Sebelumnya di 2.4.0
- **Dihapus dari setelan game**: Pengingat Istirahat dan Kecerahan Maksimal (juga dari Mode X dan dari overlay).
- **Tombol Kembalikan Normal** di Lobi, di samping status Shizuku. Selalu tampil. Mengembalikan skala animasi dan buffer log yang diubah OPTIMEZ (butuh Shizuku). Kalau Mode X sedang aktif, tombol ini mematikan Mode X sekalian beserta semua yang ia ubah. Nilai asli animasi dipulihkan, dan nilai lain yang tidak pernah diubah OPTIMEZ tidak disentuh.
- **Overlay monitor hilang saat keluar game**: overlay memantau aplikasi di layar dan menyembunyikan dirinya begitu game ditinggalkan (ke layar utama atau aplikasi lain), muncul lagi bila kembali ke game, dan berhenti sendiri setelah 3 menit pergi. Butuh izin baru **Akses Penggunaan**, yang diberikan otomatis lewat Shizuku (Izinkan Semua) atau manual di Pengaturan. Tanpa izin ini overlay baru hilang saat OptimezRiff dibuka kembali, dan aplikasi memberi tahu.

## Sebelumnya di 2.3.0
- **Suara pembuka** bergaya ROG: dengung rendah naik, lima nada "tung" tiap bilah equalizer, retakan glitch, sapuan naik, lalu hantaman bass dan denting saat bilah muat penuh. Disintesis langsung di aplikasi (tanpa file audio), mengikuti volume media. Ketuk layar pembuka untuk melewati, suara ikut berhenti.
- **Animasi pembuka wajib**: sakelar "Animasi Pembuka" di Game-Labs dihapus, animasi selalu tampil.
- **Mode X menyalakan semuanya**: di setiap game, semua opsi profil game otomatis aktif: OPTIMEZ Otomatis, Mode Game Performa, Jangan Ganggu, Overlay Monitor, Refresh Rate Maksimal, dan Pembersih RAM. Saat Mode X dinyalakan, Mode Game Performa juga langsung dipasang untuk semua game di Lobi (butuh Shizuku), dan Mode X memberi tahu izin apa yang belum aktif. Sheet profil game menampilkan semua sakelar menyala dan terkunci selama Mode X aktif.
- Perbaikan: selesai bermain tidak lagi mematikan DND, refresh rate, atau Mode Game yang masih dipegang Mode X.

## Sebelumnya di 2.2.0 (ROG lebih dalam)
- **Efek Aura**: garis cahaya RGB mengalir di tepi atas dan bawah layar. Cyan saat dingin, kuning saat hangat, merah saat panas atau RAM hampir penuh, putih cepat saat OPTIMEZ berjalan. Halo tombol OPTIMEZ dan tepi kartu ikut berubah warna. Bisa dimatikan di Game-Labs.
- **Mode X**: tombol besar di Lobi. Menyalakan OPTIMEZ penuh, Jangan Ganggu, refresh rate maksimal, dan layar tetap menyala (sesuai izin yang ada). Seluruh antarmuka berubah merah menyala dengan vinyet berdenyut. Saat game dibuka, Mode Game, overlay, dan DND ikut aktif. Matikan untuk mengembalikan semuanya.
- **Animasi pembuka** bergaya boot ROG: logo equalizer, teks glitch merah-cyan, garis pindai, dan bilah muat. Ketuk untuk melewati.
- **Skin Overlay**: Minimal, HUD (panel vertikal berlabel), dan Bar (strip tipis selebar layar). Warna tepi overlay ikut suhu seperti Aura. Pilih di Game-Labs.

## Sebelumnya di 2.1.0
**Tema ROG**
- Desain baru bergaya Republic of Gamers: hitam pekat, aksen merah, sudut bersudut miring, tombol jajargenjang, tombol game berbentuk heksagon, font kondensed, dan latar garis diagonal.
- Tema aksen default sekarang **ROG Merah** (pilihan lain: Aura, Toxic, Amber, Samudra).
- Overlay, ikon aplikasi, dan warna bilah sistem disesuaikan dengan tema.

**Dihapus**
- Kartu Target Hari Ini, Pengaturan Lanjutan, Preset untuk semua game, dan tombol "Lanjutkan" di Lobi.

## Sebelumnya di 2.0.0
**Ubin Quick Settings OPTIMEZ**
- Tambahkan ubin "OPTIMEZ" dari panel notifikasi (ikon pensil, Edit). Satu ketuk: tutup aplikasi latar, hapus cache, lalu tampilkan RAM yang berhasil dibebaskan, tanpa membuka aplikasi.

**Lobi**
- Pencarian game, urutan (Terakhir / Nama / Jam main), dan **favorit** (bintang). Game favorit selalu di atas dan jadi prioritas shortcut ikon aplikasi.
- Tiap kartu game menampilkan kapan terakhir dimainkan.

**Profil**
- **10 pencapaian** (Maraton, Seminggu Penuh, Ping Emas, dst).
- **Riwayat sesi** dan **riwayat OPTIMEZ** (RAM yang dibebaskan tiap run).
- **Cadangan data**: salin ke clipboard, pulihkan setelah instal ulang atau di HP lain.

**Game-Labs**
- **Uji Jaringan**: 12 sampel ping, jitter, packet loss, nilai kualitas, plus jenis jaringan, kekuatan sinyal Wi-Fi, dan kecepatan link.
- **Baterai & Suhu**: arus (mA), tegangan, kesehatan baterai, dan status termal sistem (Android 10+).

**Overlay**
- Menampilkan lama bermain, teks berubah merah saat suhu 42°C ke atas, dan posisinya bisa dipilih.

**Perbaikan**
- Shortcut ikon aplikasi tidak lagi berisiko crash di Android 7.0.
- Izin baru: ACCESS_NETWORK_STATE dan ACCESS_WIFI_STATE (untuk info jaringan).


## Baru di 1.8.0
- Panel real-time (CPU, RAM, Disk, Ping, Baterai, Suhu) menyatu di kartu OPTIMEZ: tombol di kiri, metrik di kanan. Daftar game jadi lebih terlihat.
- Hasil optimasi di bawah tombol (sampah, cache, ringkasan) dihapus. Ringkasan singkat muncul sebagai notifikasi.
- Hint satu baris: pemakaian RAM, saran OPTIMEZ, dan peringatan HP panas.
- Nilai ping dan suhu berwarna kuning atau merah saat tinggi. Baterai menampilkan ikon petir saat mengisi.
- Daftar game diurutkan dari yang terakhir dimainkan, dan seluruh kartu game bisa diketuk untuk membuka.
- Game-Labs: sakelar baru **Panel Real-time** dan **Getaran Halus**.
- Profil menampilkan spesifikasi perangkat (RAM, penyimpanan, CPU maks).

## Sebelumnya di 1.7.0
- Penjelasan OPTIMEZ diganti panel **Real-time** langsung di Lobi: CPU, RAM, penyimpanan, ping, baterai, dan suhu, diperbarui tiap 2 detik.
- Beban CPU (%) dibaca lewat Shizuku. Tanpa Shizuku, yang tampil kecepatan CPU bila sistem mengizinkan.
- Di bawah tombol ada saran singkat sesuai pemakaian RAM saat ini.
- Perbaikan: "Optimasi gagal dijalankan" (perintah dikirim sebagai angka 1, bukan true).
- Profil dirapikan: blok real-time pindah ke Lobi, sisanya jadi Statistik Bermain.
- Opsi "Bersihkan RAM" per game dihapus karena sudah tercakup di OPTIMEZ Otomatis.

## Sebelumnya di 1.6.0
- Perbaikan: tombol **OPTIMEZ** sekarang bisa ditekan (sebelumnya tertutup lapisan animasi).
- Animasi cincin berdenyut dan berputar saat OPTIMEZ berjalan, lalu kilatan hijau saat selesai.
- Penjelasan OPTIMEZ untuk HP ada tepat di bawah tombol, menggantikan baris "Sampah & cache · Aplikasi latar · Animasi 0 · Log 64K".
- Ringkasan hasil: RAM bebas, sampah dibuang, dan jumlah aplikasi ditutup.
- Desain baru yang lebih lembut dan mengalir: latar bergerak halus, transisi antar halaman, navigasi yang mengembang, daftar game yang muncul bertahap.
- Font memakai font bawaan HP (file .ttf dihapus, tidak perlu diunggah lagi).
- Getaran halus saat OPTIMEZ ditekan dan selesai.

## Sebelumnya di 1.5.0
- Integrasi **Shizuku**: satu izin untuk semuanya. Setelah Shizuku aktif dan OptimezRiff diizinkan, semua izin (overlay, Jangan Ganggu, ubah setelan, DNS) diberikan otomatis.
- Tombol **OPTIMEZ** di Lobi, tanpa pengaturan: hapus sampah/cache semua aplikasi, tutup aplikasi latar, skala animasi 0, buffer log 64K. Tombol **Kembalikan Normal** memulihkan nilai asli.
- Per game: **OPTIMEZ Otomatis** (jalan sebelum game dibuka) dan **Mode Game Performa** (Android 12+).

## Tanpa Shizuku
Hapus sampah (cache aplikasi sendiri dan trik sistem Android 8+) dan tutup aplikasi latar tetap jalan. Animasi, log, dan Mode Game butuh Shizuku.

## Build
Upload semua file ke root repo, boleh rata, workflow merapikan strukturnya otomatis.
Tab Actions > Build OptimezRiff APK > Run workflow > unduh APK dari Artifacts.
Build memerlukan internet untuk mengunduh library Shizuku (dev.rikka.shizuku:api dan provider 13.1.5).


## v2.8.0 — Customization Center
- RGB Aura: aktif/nonaktif dan pilihan kecepatan.
- Wallpaper aplikasi: Original, Aurora, Grid, Carbon, dan Midnight.
- Efek suara tombol dapat diaktifkan/nonaktifkan.
- Animasi antarmuka dapat diaktifkan/nonaktifkan.
- Warna HUD overlay dapat dipilih terpisah dari warna aksen aplikasi.
- Preferensi kustomisasi ikut disimpan di data aplikasi dan cadangan.
