# OptimezRiff Game Space — v7.0 (stabilitas & izin)

## Bug "kadang muncul, kadang hilang"
- Penyebab 1: Game Space langsung ditutup tiap ada aplikasi non-game di depan (bayangan sistem, keyboard,
  dialog izin). Sekarang paket sementara diabaikan dan penutupan butuh >= 2 siklus (~4 dtk).
- Penyebab 2: handle yang terlepas dari layar tidak dipasang ulang. Ada watchdog 2 dtk yang memasang ulang.
- Penyebab 3: overlay tambahan (kunci gestur, filter layar, jendela, replay) tidak dibersihkan / tidak dipasang
  saat masuk-keluar game. Sekarang dipasang di `enter()` dan dibersihkan di `exit()` / `onDestroy()`.
- Penyebab 4: layanan berhenti diam-diam saat izin dicabut. Sekarang ada pemberitahuan + banner.

## Perubahan sesuai permintaan
1. Stabilitas Game Space (di atas).
2. Halaman pengenalan saat pertama kali membuka aplikasi (fungsi Game Space + daftar izin).
3. Status konfigurasi disimpan (`gs_setup`, `gs`); aktif otomatis, tidak perlu mengulang.
4. Tombol "Aktifkan Game Space" di tab GAME diganti kartu status. Tombol hanya muncul bila perlu
   (belum dikonfigurasi, izin kurang, atau sengaja dinonaktifkan dari Setelan).
5. Pemeriksaan izin otomatis (layanan tiap ~10 dtk, aplikasi tiap 4 dtk). Bila dicabut: pemberitahuan,
   banner dengan langkah pemulihan, dan layanan hidup lagi sendiri begitu izin dipulihkan.
6. Tahan restart: BOOT_COMPLETED + MY_PACKAGE_REPLACED, START_STICKY, restart terjadwal saat aplikasi
   dibersihkan dari recents, dan pemulihan saat aplikasi dibuka kembali.

## File
- Baru: `GsCore.kt` (status izin, start/restart layanan, pemberitahuan pemulihan).
- Diubah: `GameSpaceService.kt`, `MainActivity.kt`, `BootReceiver.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`.
- Fitur lain tidak diubah.

## Catatan build
Seluruh kode Kotlin sudah lolos pemeriksaan kompilasi (kotlinc 1.9.24 terhadap android.jar API 34, dengan
stub Shizuku). Build Gradle/AGP penuh dan uji di perangkat belum dijalankan.
