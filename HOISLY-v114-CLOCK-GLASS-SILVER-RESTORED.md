# Mode jam Kaca dan Silver dikembalikan

- LockScreenClock.kt: glassV2 (kaca bening mengikuti font, titik dua oval) hanya aktif di mode Kaca; mode Silver memakai relief silver (lensa Prismal + ClockGlassRelief).
- LockClockFontPanel.kt: chip "Kaca" dan "Silver" kembali di panel Font & Color (lockscreen dan Notification Center).
- Default tetap "glass". BELUM dikompilasi, build lewat CI/Android Studio.
- Warna pilihan di mode Kaca: selubung diberi batas bawah 0,70 saat warna dipilih, supaya warna terlihat jelas (LockScreenClock.kt).
- ScreenStateController.kt: PRELAUNCH_DELAY_MS 50 -> 20 ms (lockscreen aktif lebih cepat saat layar mati).
