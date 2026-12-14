# OptimezRiff — v13.0 ASCENDANT

## Pembaruan utama: Backup & Pemulihan
- Ekspor seluruh preferensi lokal OptimezRiff (termasuk daftar game, profil, preferensi UI, dan riwayat yang tersimpan) menjadi file JSON melalui Android Storage Access Framework.
- Pulihkan data dari file backup dengan konfirmasi terlebih dahulu.
- Validasi format, identitas paket aplikasi, ukuran file, tipe data, dan nama key sebelum data diterapkan.
- Tidak meminta izin penyimpanan luas; pengguna memilih sendiri lokasi file melalui pemilih dokumen Android.

## Dipertahankan
- Fitur Game Space, profil game, monitor, Ouroboros, diagnostik, terminal, dan pemulihan preferensi dari V12.

## Versi
- versionCode 19
- versionName 13.0

## Batasan pengujian
- Source code diperbarui dan struktur ZIP diperiksa.
- APK belum dikompilasi atau diuji pada perangkat. Build Android Studio/CI tetap diperlukan.
