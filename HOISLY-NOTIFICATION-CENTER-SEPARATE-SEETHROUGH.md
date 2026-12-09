# HOISLY - Notification Center dirombak (tembus dulu + pengaturan terpisah) + QR baru

Status: ditulis dan ditinjau manual, BELUM dikompilasi (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions seperti biasa lalu tes di HP. Versi tetap 2.2.1.

## 1. Tembus dulu saat ditarik (lockscreen/NotificationCenter.kt)
- Sebelumnya: sheet punya latar hitam + wallpaper langsung tergambar sejak piksel pertama.
- Sekarang: sheet tidak punya latar. Saat ditarik, wallpaper + gradasi tidak digambar sama sekali, Home tetap
  kelihatan menembus; hanya isi (notifikasi, widget, musik, tombol bawah) yang ikut turun.
- Wallpaper baru fade-in (280 ms) setelah sheet sampai di bawah (fraction >= 0.995). Begitu jari menarik ke atas
  lagi, wallpaper hilang cepat (110 ms) sehingga menutupnya juga tembus.
- Glass (frosted/liquid) selama fase tembus memakai glass datar tembus (tanpa sampling wallpaper) supaya potongan
  wallpaper tidak muncul di dalam panel; sampling normal kembali bersamaan dengan wallpaper.
- Bisa dimatikan: Pengaturan > Notification Center > "Tembus saat ditarik" (OFF = perilaku lama: wallpaper langsung).

## 2. Pengaturan Notification Center terpisah dari Lock Screen
- BARU lockscreen/NotificationCenterPreferences.kt: file SharedPreferences sendiri ("hoisly_notification_center").
  Isi: tembus saat ditarik, preset, gaya/font/tint/kecerahan/posisi jam, tanggal, widget, musik, notifikasi, gaya
  notifikasi, hello, pintasan. Pertama kali dibaca, diisi dari tampilan Lock Screen saat itu (tampilan tidak berubah),
  setelah itu keduanya berdiri sendiri.
- BARU ui/settings/NotificationCenterSettingsScreen.kt + rute SettingsRoute.NotificationCenter + baris menu di
  Pengaturan utama dan di pencarian pengaturan.
- Kartu Notification Center dipindah dari halaman Lock Screen ke halaman baru. Saklar aktif + area geser + garis
  bantu tetap disimpan di LockScreenPreferences (dibaca HomeScreen), tapi diedit dari halaman baru.
- Lock Screen asli tidak diubah sama sekali.

## 3. QR traktir
- res/drawable-nodpi/qris_traktir.png menggantikan qris_traktir.jpg (nama resource sama: R.drawable.qris_traktir).
- Dipotong persis dari QRIS yang dikirim (hanya kotak QR + margin putih), rasio 1:1 (CoffeeCard aspectRatio(1f)).
- Sudah diuji dibaca dekoder QR: Muhamadkarrel, Komputer (NMID ID1026655861494).

## File
BARU  lockscreen/NotificationCenterPreferences.kt, ui/settings/NotificationCenterSettingsScreen.kt,
      test/.../NotificationCenterPreferencesTest.kt, res/drawable-nodpi/qris_traktir.png
UBAH  lockscreen/NotificationCenter.kt, ui/settings/{SettingsApp,MainSettingsScreen,LockScreenSettingsScreen,CoffeeCard}.kt
HAPUS res/drawable-nodpi/qris_traktir.jpg
