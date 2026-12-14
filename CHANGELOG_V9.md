# OptimezRiff Game Space — v9.0 (desain ulang)

## Halaman GAME dirombak
Urutan: carousel + PLAY > kartu hero > status perangkat > opsi saat bermain > LANJUTAN (dilipat) > pilih game > riwayat.

- Kartu hero gabungan: skor kesiapan + naga + OPTIMIZE NOW + profil dalam satu kartu.
  Kartu skor terpisah dihapus; skor tampil di tengah bola naga (angka menghitung naik, cincin berwarna hijau / kuning / merah).
  Saat optimasi: naga makin cepat, api, percikan naik dari bola, cincin = progres nyata, selesai = SIAP + kilatan.
- Baru: PROFIL performa 1 ketukan (HEMAT / SEIMBANG / PERFORMA / TURBO) yang mengatur mode pembersihan,
  refresh rate, dan sentuhan sekaligus. Menggantikan chip Mode yang lama.
- Opsi saat bermain kini grid tile 2 kolom (8 opsi) yang menyala dengan warna aksen, menggantikan 7 baris saklar.
  Baru: BLOK PANGGILAN tersedia di aplikasi (sebelumnya hanya di overlay).
- LANJUTAN (dilipat, default tertutup): refresh rate manual, sentuhan manual, Optimasi App, Bersihkan Cache, Kembalikan ke Normal.
- Kartu STATUS GAME SPACE otomatis disembunyikan saat semuanya normal (status tetap tampil di pil atas);
  muncul lagi hanya bila perlu tindakan.

## Setelan
- Warna aksen jadi 8: Merah, Biru, Hijau, Ungu, Oranye, Cyan, Pink, Kuning.
- "Terapkan otomatis" pindah ke Setelan (bagian OTOMATIS).

## Terminal
- Chip perintah cepat: RAM, BATERAI, MODEL, LAYAR, APP DEPAN, PROSES.

## Dihapus
Kartu skor terpisah, chip Mode, 7 baris saklar opsi, kartu Penyetelan dan Alat sebagai kartu terbuka di beranda.

## Teknis
Dragon.kt: skor, warna skor, percikan api. MainActivity.kt: buildOptimizeCard (hero), toggleTile, applyProfile, buildAdvCard.
versionCode 15, versionName 9.0. Belum dikompilasi di sini (tidak ada kotlinc); build lewat GitHub Actions.
