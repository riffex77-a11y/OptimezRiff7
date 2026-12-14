# OptimezRiff 14.0 SINGULARITY — foundation release

## Arsitektur yang dipilih
- Hybrid: fitur dasar berjalan tanpa root; Shizuku bersifat opsional untuk fitur lanjutan yang memerlukan akses shell.
- Baseline kompatibilitas dipertahankan dari V13 (`minSdk 24`, `compileSdk 34`, `targetSdk 34`) agar perubahan awal tidak memutus dukungan perangkat lama. API 29+ thermal framework dipanggil secara kondisional.
- Package/application ID tetap `com.optimez.riff`.

## Implementasi pada tahap ini
- `SingularityCore`: telemetry read-only untuk RAM, baterai, suhu baterai, thermal status Android (API 29+), ruang penyimpanan, Android API, dan status Shizuku.
- Device tier classification berdasarkan total RAM yang berhasil dibaca.
- Recommendation engine berbasis ambang kondisi yang terukur; setiap saran menyertakan alasan dan tindakan manual yang aman.
- Ouroboros 3.0 initial policy: memilih label profil COOLING / BALANCED / PERFORMANCE READY berdasarkan telemetry; belum menerapkan perubahan sistem secara otomatis.
- Riwayat telemetry ringkas disimpan pada preferensi lokal dan ikut tercakup dalam backup V13 yang sudah ada.
- Halaman SINGULARITY ditambahkan sebagai tab baru. Sampling hanya berjalan saat tab terlihat dan berhenti saat pengguna berpindah tab.
- Identitas versi diperbarui ke 14.0 (versionCode 20); package name dipertahankan.

## Batasan yang disengaja
- Tidak mengklaim CPU/GPU frequency, FPS, frame time, battery health, atau suhu SoC bila API/sumber yang sah tidak tersedia.
- Tidak melakukan overclock, thermal-limit override, force-stop aplikasi, atau perubahan secure settings dari Singularity Core.
- Shizuku hanya ditampilkan sebagai kapabilitas yang tersedia; integrasi tindakan lanjutan memerlukan modul terpisah, pemeriksaan izin, konfirmasi, dan rollback.
- Game DNA, session analytics mendalam, predictive model, serta backup versioning lanjutan masih menjadi fase berikutnya.

## Verifikasi
- Source ZIP diekstrak dan struktur modul V13 diperiksa.
- Implementasi Kotlin dan integrasi tab ditambahkan.
- APK belum dikompilasi atau diuji: lingkungan pengerjaan tidak menyediakan Gradle/Android SDK. Build CI/Android Studio wajib dijalankan sebelum distribusi.
