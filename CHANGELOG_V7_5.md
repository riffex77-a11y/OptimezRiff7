# OptimezRiff Game Space — v7.5 (overlay, animasi, statistik)

## Perbaikan bug: overlay tertinggal setelah keluar game
Penyebab yang ditemukan dan diperbaiki:
1. Panel ditutup lewat animasi fade dengan withEndAction. Bila animasi dibatalkan/ditimpa, view TIDAK dihapus dan
   tertinggal di layar. Sekarang: keluar game = hapus langsung; selain itu dihapus oleh endAction atau timer cadangan,
   dan dicatat di daftar `dying` agar onDestroy/purge ikut membersihkan.
2. SystemUI dianggap "sementara" tanpa batas waktu, jadi Recents berbasis SystemUI tidak pernah menutup overlay.
   Sekarang paket sementara yang bertahan >= 8 siklus dianggap meninggalkan game.
3. FgTracker lama memakai satu pasang waktu foreground/background global sehingga bisa salah baca. Kini status
   dihitung per paket (RESUMED lebih baru dari PAUSED/STOPPED/DESTROYED) dan hasil "" bila tidak ada yang di depan.
4. Pemeriksa silang lewat Shizuku (`dumpsys activity`): bila app teratas menurut sistem bukan game, overlay ditutup
   (2 kali berturut-turut agar tidak berkedip).
5. Jaring pengaman: `purgeOverlays()` menghapus handle, panel, banner, crosshair, HUD, filter, kunci gestur, jendela;
   dijalankan saat keluar, 600 ms sesudahnya, dan oleh watchdog bila ada overlay tersisa saat tidak sedang main.

## Overlay baru
- Handle baru (HandleView): pil bercahaya, kilau bergerak, tepi berdenyut, panah naik bergoyang, muncul dengan
  animasi naik + overshoot.
- Banner "GAME SPACE AKTIF" dengan ikon game, meluncur dari atas lalu hilang sendiri (tidak tersisa saat keluar).
- Panel muncul dengan sedikit overshoot.

## Aplikasi
- Kartu AKTIVITAS BERMAIN: waktu main hari ini, grafik batang 7 hari beranimasi, game terbanyak hari ini.
  Waktu dicatat nyata (flush tiap 30 dtk dan saat keluar game).
- Animasi masuk berurutan (cascade) pada tab GAME; digerakkan waktu nyata, jalan walau Animation Scale OFF.

## Teknis
- Baru: Visuals.kt (HandleView, WeekBars, Fx). Extras.kt: Play. Util.kt: Top, FgTracker baru.
- versionCode 12, versionName 7.5. Belum dikompilasi di sini (tidak ada kotlinc); build lewat GitHub Actions.
