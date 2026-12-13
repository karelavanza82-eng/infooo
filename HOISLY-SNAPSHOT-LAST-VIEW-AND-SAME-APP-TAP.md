# Patch: snapshot app = tampilan TERAKHIR, lebih cepat, tanpa batas app; tap app yang sama saat animasi

- `AppSnapshotStore`: gambar per-app sekarang SELALU diganti yang terbaru (dulu: gambar pertama dipakai terus, jadi buka lagi
  = halaman awal). Batas 6 app dihapus; hanya batas memori besar (140 MB, sekitar 60 gambar) yang membuang app paling lama tak
  dipakai. `seal()`: saat app keluar, gambar dari 0,65 dtk terakhir (animasi shrink sistem) dibuang, gambar bersih terbaru
  disimpan (1 per app agar memori kecil).
- `ShadeService`: ambil gambar tiap 0,4 dtk (dulu 1 dtk), burst 0,34 dtk, gambar pertama 0,12 dtk setelah app tampil (dulu 0,2).
  Gambar pertama langsung disimpan; setelah itu hanya gambar yang stabil (sama dgn sebelumnya) dan > 0,9 dtk setelah app tampil
  yang menimpa (splash/animasi buka app tidak menimpa halaman terakhir).
- `MainActivity.launch`: tap saat animasi buka masih jalan (juga setelah app distart di belakang) selalu diterima, termasuk
  app yang SAMA; animasi diulang dari tap terakhir.
- Versi tetap 2.2.1. Belum di-build di sini (tidak ada Gradle/jaringan): build lewat GitHub Actions.
