# HOISLY patch 2026-12-09 - Notification Center (versi tetap 2.2.1)

Status: ditulis dan ditinjau manual, BELUM dikompilasi (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions seperti biasa lalu tes di HP. versionName tetap 2.2.1, versionCode tetap 20105.

## Fitur
Di Home, geser ke bawah dari area di dekat atas layar (area yang dikotaki merah di screenshot, di atas baris ikon
pertama) menarik "tirai" yang isinya salinan Lock Screen Hoisly: jam glass, tanggal, widget, musik, notifikasi
bertumpuk yang bisa di-scroll, pintasan, senter, kamera. Bedanya dengan Lock Screen: TIDAK ada PIN dan tidak ada
unlock (HP sudah terbuka). Geser ke atas atau tombol Back menutupnya. Ketuk ikon gembok juga menutup.

- Geser ke bawah DI LUAR area itu tetap membuka Search seperti biasa.
- Gaya glass mengikuti pengaturan global persis seperti Lock Screen: Frosted -> frosted, Liquid Glass -> liquid.
- Area bisa diatur di Pengaturan > Lock Screen > Notification Center: posisi dari atas (24..320 dp), tinggi
  (40..260 dp), saklar aktif/nonaktif, dan "garis bantu" (kotak merah tipis di Home, tidak menerima sentuhan).
- Nonaktif otomatis saat: mode edit, folder/menu/search terbuka, animasi buka-tutup app, animasi unlock, dan di halaman App Library.

## File
- BARU  lockscreen/NotificationCenter.kt : state (spring), gestur tarik/tutup, host, sheet, salinan isi lock screen.
- UBAH  lockscreen/LockScreenPreferences.kt : ncEnabled, ncZoneTopDp, ncZoneHeightDp, ncShowGuide (+ batas dan default).
- UBAH  ui/home/HomeScreen.kt : pengamat gestur di root (tidak memblokir sentuhan lain), host, garis bantu.
- UBAH  ui/settings/LockScreenSettingsScreen.kt : kartu pengaturan Notification Center.
- UBAH  test/.../LockScreenPreferencesTest.kt : tes default dan batas area.

## Tidak diubah
Lock Screen, PIN, animasi unlock, Control Center, status bar, Dynamic Island, semua fitur lain.
