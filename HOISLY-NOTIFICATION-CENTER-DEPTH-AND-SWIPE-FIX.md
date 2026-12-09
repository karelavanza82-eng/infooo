# HOISLY patch - Notification Center: depth effect manual + fix glitch swipe-up + scroll notif + wallpaper tutup (versi tetap 2.2.1)

Status: ditulis & ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions lalu tes. versionName tetap 2.2.1 (20105). Semua angka tuning gestur (pullGain, threshold, fling,
stiffness, CLOSE_GAIN_BOOST, dll) TIDAK diubah.

## A. Depth effect Notification Center (manual)
- Hoisly TIDAK menghapus background. Kamu hapus background wallpaper NC sendiri (aplikasi lain), simpan PNG transparan dengan
  proporsi sama dengan wallpaper, lalu pilih di Pengaturan > Notification Center > "Pilih PNG transparan". Hoisly cuma menampung PNG itu.
- BARU `lockscreen/NotificationCenterSubject.kt`: simpan PNG di file privat (`notification_center_subject.png`), terpisah dari
  `LockSubjectLayer` (depth Lock Screen). PNG tanpa area transparan (JPEG / screenshot) ditolak dengan pesan jelas.
- Cara tampil sama seperti lockscreen: PNG di depan jam (jam lewat di belakang objek), hanya saat panel terbuka penuh, hilang begitu ditarik ke atas.
- Aturan pilih layer (`rememberNotificationCenterSubject`):
  1. Ada PNG NC sendiri -> dipakai.
  2. Tidak ada, dan NC memakai wallpaper Home/Lock -> pakai PNG depth Lock Screen (perilaku lama, masih sejajar).
  3. Tidak ada, tapi NC punya wallpaper sendiri -> tanpa depth effect (PNG Lock Screen tidak akan pas dengan wallpaper NC).
- Memasang wallpaper NC baru, "Pakai wallpaper Home lagi", dan reset NC otomatis menghapus PNG NC lama (sudah tidak sejajar).
- Tes unit: `NotificationCenterSubjectTest` (deteksi transparansi).

## B. Fix glitch: panel loncat / goyang / snap balik saat digeser ke atas setelah jari dilepas
Penyebab: gestur tutup (`notificationCenterClose`) dipasang SETELAH `graphicsLayer { translationY }`, jadi posisi jari dibaca di
koordinat panel yang ikut bergerak -> feedback loop; dengan gain tutup 1.2 x 1.5 = 1.8 (>1) loop overshoot. Kalau jari masih
nempel yang jalan handler Home (koordinat layar, stabil), makanya tidak glitch.
- Handler tutup dipindah ke `Box` luar (tidak ikut translasi); `BoxWithConstraints` ber-graphicsLayer di dalamnya.
- `dragTo(value, sticky)`: gestur tutup memakai `sticky = false` (dead-zone 3% cuma bikin lompat saat keluar).

## C. Fix notifikasi tidak bisa di-scroll
Penyebab: gestur tutup meng-consume swipe ke atas di Initial pass, LazyColumn tidak pernah menerimanya.
- Baru `NcFeedGuard`: sentuhan yang mulai di dalam daftar notif yang masih bisa scroll ke atas = milik daftar.
  Gestur tutup ambil alih kalau daftar sudah mentok / tidak bisa scroll / sentuhan di luar daftar.
- `LockFeed` diberi `listState` dari `NotificationCenterContent`.
- Tumpukan "N more notifications" (collapsed) memang tidak bisa di-scroll: ketuk dulu supaya terbuka.

## D. Saat ditutup (swipe up): wallpaper panel dihilangkan, pakai wallpaper di belakang
- Kalau "Wallpaper tetap saat menutup" (backdrop) aktif dan panel ada di atas Home, wallpaper Notification Center sudah digambar
  DI BELAKANG panel. Jadi begitu panel mulai menutup, wallpaper milik panel langsung dimatikan (tanpa fade); yang naik hanya
  isinya (jam, notif, kontrol) di atas wallpaper belakang. Tidak ada lagi ujung bawah melengkung dari wallpaper panel.
- Di atas aplikasi lain (tidak ada backdrop) perilaku lama tetap: wallpaper ikut naik seperti tirai.
- Kalau backdrop dimatikan di pengaturan, perilaku lama juga tetap.

## File
BARU  lockscreen/NotificationCenterSubject.kt, test/.../NotificationCenterSubjectTest.kt, HOISLY-NOTIFICATION-CENTER-DEPTH-AND-SWIPE-FIX.md
UBAH  lockscreen/NotificationCenter.kt, lockscreen/NotificationCenterPreferences.kt (reset), ui/settings/NotificationCenterSettingsScreen.kt
(Home dan overlay semua-aplikasi memakai composable yang sama, jadi keduanya ikut.)

## Cara pasang
Ekstrak zip di akar proyek (folder yang berisi `app/`), timpa file yang sama. Atau: `patch -p1 < hoisly-2.2.1-nc-depth-and-swipe-fix.diff`.
