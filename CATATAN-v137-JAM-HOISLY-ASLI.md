# v137 - Font jam kembali ke font jam bawaan Hoisly (v129l)
- `res/font/hoisly_lock_clock.ttf` (SF Pro variable) dihapus, diganti `hoisly_lock_clock.otf` asli dari Hoisly v129l (nama resource sama, jadi lockscreen, Notification Center, AOD, thumbnail ikut).
- `isVariableClockFont()` = false: logika tarik wght/wdth SF Pro (fitVariableClock dll) tidak aktif, jam kembali memakai jalur lama seperti v129l (kotak dibekukan saat drag).
- Perbaikan v134-v136 lain (aaClip nonzero, titik dua bulat, swipe notifikasi, dll) tetap ada.
- Belum dikompilasi/dites di HP.
