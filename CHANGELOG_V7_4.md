# OptimezRiff Game Space — v7.4 (Skor Performa)

## Baru di layar utama (tab GAME)
- Kartu KESIAPAN BERMAIN: cincin skor 0-100 beranimasi (warna merah > kuning > hijau, cahaya + titik orbit).
  Skor nyata dari RAM bebas (45%), suhu baterai (35%), ruang penyimpanan (20%); faktor yang tidak terbaca
  dibuang dan bobotnya dinormalkan. Label PRIMA / BAGUS / CUKUP / BERAT + saran singkat + peringatan suhu tinggi.
- Setelah OPTIMIZE NOW tampil selisih skor (naik / turun) di kartu yang sama.
- Animasi digerakkan waktu nyata, tetap jalan saat Animation Scale OFF.

## OPTIMIZE NOW kini 6 langkah
1-4 tetap. 5: Game Mode Performance game terpilih (Android 12+, Shizuku).
6: Refresh Rate & Sentuhan: menerapkan pilihan Hz dan profil sentuhan yang tersimpan.
Ringkasan menjadi "x/6 fitur penuh".

## Perbaikan
- Junk Cleaner tidak lagi melaporkan 0 saat diskstats memakai data lama.

## Teknis
- GameHome.kt: ScoreRing. MainActivity.kt: buildScoreCard, updateScore. Optimizer.kt: konstanta G, P.
- versionCode 11, versionName 7.4. Belum dikompilasi di sini (tidak ada kotlinc); build lewat GitHub Actions.
