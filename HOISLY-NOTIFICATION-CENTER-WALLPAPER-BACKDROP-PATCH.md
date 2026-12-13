# HOISLY patch - Notification Center: wallpaper sendiri, latar saat menutup, jam naik/turun, semua aplikasi

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions lalu tes.

## 1. Saat panel digeser ke atas: wallpaper dulu, baru aplikasi (spring)
- `NotificationCenterState`: ada `backdropAlpha`. Begitu panel yang sudah terbuka penuh mulai ditutup (geser / Back),
  wallpaper Notification Center tampil penuh DI BELAKANG panel. Home tidak kelihatan lagi.
- Setelah panel benar-benar habis di atas, wallpaper memudar (300 ms) dan baru saat itu ikon / widget / dock main
  animasi pegas (sama seperti setelah buka PIN). Sebelumnya spring dimulai saat panel baru mulai menutup.
- `dismiss()` baru = tutup langsung tanpa animasi / spring (layar mati, app lain naik, kamera). Dipakai menggantikan `dragTo(0f)` di tempat-tempat itu.
- Saklar: Pengaturan > Notification Center > "Wallpaper tetap saat menutup". Di atas aplikasi lain (bukan Home) backdrop
  tidak dipakai (hanya terlihat di Home).

## 2. Wallpaper sendiri untuk Notification Center
- BARU `lockscreen/NotificationCenterWallpaper.kt`: pilih gambar, dipotong sesuai rasio layar, disimpan di file privat aplikasi.
  TIDAK mengubah wallpaper Home / Lock Screen. Kalau belum dipilih, tetap pakai wallpaper sistem.
- Dipakai untuk panel, glass (frosted / liquid) dan backdrop di atas.
- Pengaturan: Notification Center > "Wallpaper Notification Center" (+ "Pakai wallpaper Home lagi").

## 3. Posisi jam naik / turun
- Slider dipindah ke atas halaman pengaturan Notification Center: "Posisi jam (naik / turun)", rentang -90..120 dp.
  Nilai negatif menarik jam + tanggal + daftar notifikasi ke atas. Tidak perlu menyentuh jam.

## 4. Semua aplikasi (ShadeService)
- Strip tipis dibuat awalnya NOT_TOUCHABLE dan baru dibuka oleh `updateNcStrip()`, tapi flag hanya diubah kalau view sudah
  `isAttachedToWindow` - tepat setelah `addView` belum, jadi strip bisa tetap tidak menerima sentuhan sampai ada kejadian lain.
  Sekarang dievaluasi ulang saat view terpasang, dan guard itu dihapus.
- Strip diberi `fitInsetsTypes = 0` seperti overlay lain.
- Jendela panel sekarang tetap tampil selama backdrop (tembus sentuhan).

## File
BARU  lockscreen/NotificationCenterWallpaper.kt, HOISLY-NOTIFICATION-CENTER-WALLPAPER-BACKDROP-PATCH.md
UBAH  lockscreen/NotificationCenter.kt, lockscreen/NotificationCenterPreferences.kt, controlcenter/ShadeService.kt,
      ui/settings/NotificationCenterSettingsScreen.kt, test/.../NotificationCenterPreferencesTest.kt

## Perbaikan lanjutan (tarik kadang gagal, tutup harus full, spring harus selalu ada)
- Tarik ke bawah kadang tidak jalan: (1) Home memblokir tarikan selama animasi spring (+/- 1 dtk setelah menutup) -> blokir dihapus;
  (2) deteksi terlalu ketat (gerakan pertama sedikit miring dianggap batal) -> sekarang miring masih diterima, batal hanya kalau
  ke atas / jelas ke samping. Berlaku di Home dan di strip semua-aplikasi.
- Tutup: swipe kecil cukup. Gestur tutup dipindah ke Initial pass (tidak dimakan daftar notifikasi / tombol), panel ikut jari 1.5x
  lebih cepat saat menutup, ambang tutup ~7% layar (sebelumnya ~22%), flick >160 dp/dtk langsung menutup.
- Spring tidak lagi bergantung cara membuka / apakah jari masih menempel: setiap tarikan >= 50% layar (atau yang sempat terbuka
  penuh) memicu spring saat panel selesai menutup. Di semua-aplikasi, kondisi "Home di depan" memakai app yang di depan SAAT
  tarikan dimulai (bukan topPkg yang bisa tercemar jendela overlay sendiri).

## Spring selalu berefek
- Home: `homeSpring.collectLatest` (sebelumnya `collect` + guard `unlockRunning` membuang sinyal kalau spring sebelumnya masih jalan).
- ShadeService: sinyal spring selalu dikirim (tidak lagi bergantung tebakan `ncFrontPkg == packageName`).
- Syarat tarikan turun jadi >= 15% layar (sebelumnya 50%).

## Panel kedip / bergetar saat sudah terbuka
- Saat panel terbuka penuh dan jari masih menempel, getar jari beberapa piksel dibaca sebagai tarikan kecil sehingga panel naik-turun.
  Sekarang "terbuka penuh" menempel: jari harus bergerak > 3% layar dulu sebelum panel mulai turun/naik.
- Gestur tutup baru mulai setelah jari bergerak ke atas > 14 dp (sebelumnya hanya touch slop ~8 dp).
- Pembulatan sudut bawah panel tidak lagi terlalu sensitif terhadap pergeseran kecil (faktor 14 -> 6).
