# Jam baru (dari HoislyLockScreen)

Jam lockscreen Hoisly diganti dengan source jam terbaru.

File baru (app/src/main/java/com/hoisly/launcher/lockscreen/):
- ClockGlyph.kt        : glyph digit 0-9 sebagai path sendiri (bukan font)
- ClockGlassRelief.kt  : susunan HH:mm + material kaca silver (gradien, cahaya sudut, refleksi, rim, kilau)

File diubah:
- LockScreenClock.kt   : GlassClock, clockOutline, rememberClockInk memakai jam baru
                         bila font jam = default (hoisly_lock_clock). Font lain
                         (sf, rothe, disclaimer, hy) tetap memakai digit fontnya sendiri.

Tetap berfungsi: weight, stretch, warna tint, AOD, Notification Center, widget jam besar.
Pembiasan wallpaper tetap dari lensa Prismal (API 33+).

BELUM DIKOMPILASI: Gradle/Android SDK tidak ada di lingkungan ini. Build di Android Studio.

## Bayangan tepi lengkung Notification Center
NotificationCenter.kt (Box "Area the sheet has not reached yet"): bayangan tipis berlapis (4 lapis, jangkauan 1-9dp)
di sepanjang tepi bawah melengkung lembaran NC, hanya di sisi luar tepi, supaya terlihat tembus dan punya kedalaman.
Memudar saat lembaran hampir penuh terbuka.

## Penjaga lockscreen (HoislyLockGuard)
Selama lock Hoisly belum dilewati (swipe / PIN Hoisly), Recent apps, Home, dan aplikasi lain langsung
dikembalikan ke lockscreen tanpa delay.
- HoislyLockGuard.kt (baru): engage/release, shouldBounce, bounce.
- ScreenStateController.kt: engage saat SCREEN_ON sebelum lockscreen dibuka, release saat layar mati / USER_PRESENT, relaunch().
- LockScreenActivity.kt: release saat beginUnlockExit, lockOnTop di onResume/onPause, izin kamera aman.
- MainActivity.kt: onResume memantulkan Home ke lockscreen bila guard aktif.
- IslandService.kt (onWindowState): memantulkan jendela yang tidak boleh tampil.
Pengaman: dilepas bila layar mati, lockscreen gagal dibuka, atau >12 pantulan dalam 4 detik; panggilan telepon tidak ditutup.
Butuh service aksesibilitas Hoisly aktif. Bukan keamanan sistem: matikan paksa/reboot/safe mode tetap bisa keluar.
