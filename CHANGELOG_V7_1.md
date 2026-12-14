# OptimezRiff Game Space — v7.1 (perbaikan bug)

1. Overlay hilang saat keluar game
   - Kembali ke home / recents: overlay langsung hilang (tanpa tunggu).
   - Layar mati / terkunci: overlay hilang; tidak muncul lagi di atas layar kunci.
   - App lain di depan: hilang setelah ~2 dtk (anti-kedip). Bayangan sistem, keyboard, dialog izin diabaikan.
   - FgTracker kini mengenali "tidak ada app di depan" lewat event MOVE_TO_BACKGROUND.
2. Penjelasan & tombol izin disembunyikan bila sudah diizinkan, muncul lagi otomatis bila dicabut
   (tab GAME dan halaman pengenalan).
3. Pemeriksaan izin otomatis: aplikasi tiap 2 dtk; layanan lewat AppOps listener (instan) + cek berkala.
   Layanan tidak lagi berhenti saat izin overlay dicabut: ia menunggu dan aktif sendiri begitu izin pulih.
4. FPS: dihitung dari selang waktu frame nyata SurfaceFlinger (jendela 1 dtk), dibaca tiap 1 dtk.
   Memilih layer yang benar-benar aktif. Data basi/tidak valid => "--" (tidak ada angka lama atau tebakan).
   Butuh Shizuku.
5. Stabilitas & ringan:
   - Pembaruan statistik berhenti total bila panel/HUD tidak tampil.
   - Ping tidak menumpuk, CPU via shell dibatasi 1x / 6 dtk, FPS di thread terpisah.
   - Animasi denyut panel dibatasi ~20 fps.
Desain dan fitur lain tidak diubah.
