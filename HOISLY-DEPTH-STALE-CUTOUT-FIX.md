# Patch: depth effect "Aktif" tapi tidak berfungsi
- Penyebab: potongan objek (lock_subject_layer.png) hanya dibuat jika file belum ada. Kalau file lama tersisa
  (wallpaper diganti lewat sistem, hasil ML Kit kosong/salah), Depth tampil "Aktif" tapi layer tidak cocok dan tidak pernah dibuat ulang.
- LockScreenSubjectLayer.kt: layer kini menyimpan sidik jari wallpaper (lock_subject_layer.key). isCurrent() membandingkannya;
  PNG manual ditandai "manual" dan tidak ditimpa. generate() memakai buildLayer(): skala ke ukuran wallpaper, SubjectSolidify.close(),
  alpha dipadatkan, dan gagal dengan pesan jelas bila objek kosong (<0,4%) atau menutupi >93% layar.
- LockScreenRoot.kt: efek depth membuat ulang potongan bila file tidak ada ATAU bukan milik wallpaper saat ini.
- Belum dibuild di sini (tanpa jaringan): jalankan gradle/CI. Setelah update, matikan lalu nyalakan lagi Depth Effect
  (tahan jam > ketuk tile) agar potongan dibuat ulang.
