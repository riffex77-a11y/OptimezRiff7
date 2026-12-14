# OptimezRiff Game Space — v7.3

## Perbaikan bug
- Junk Cleaner: angka "dibersihkan" kini tidak salah 0 bila `dumpsys diskstats` memakai data lama;
  dipakai nilai terbesar antara selisih ukur dan cache app ini yang pasti terhapus.

## Fitur baru
- OPTIMIZE NOW kini punya langkah ke-5: Game Mode Performance untuk game terpilih di carousel
  (`cmd game set --mode performance`, Android 12+, butuh Shizuku). Status OK / dilewati / gagal
  ditampilkan seperti fitur lain; ringkasan menjadi "x/5 fitur penuh".

## Teknis
- Optimizer.G ditambahkan, bobot progres disesuaikan. versionCode 10, versionName 7.3.
- Belum dikompilasi di lingkungan ini (tidak ada kotlinc); build lewat GitHub Actions.
