# Mode jam Kaca dan Silver dikembalikan

- LockScreenClock.kt: glassV2 (kaca bening mengikuti font, titik dua oval) hanya aktif di mode Kaca; mode Silver memakai relief silver (lensa Prismal + ClockGlassRelief).
- LockClockFontPanel.kt: chip "Kaca" dan "Silver" kembali di panel Font & Color (lockscreen dan Notification Center).
- Default tetap "glass". BELUM dikompilasi, build lewat CI/Android Studio.
- Warna pilihan di mode Kaca: selubung diberi batas bawah 0,70 saat warna dipilih, supaya warna terlihat jelas (LockScreenClock.kt).
- ScreenStateController.kt: PRELAUNCH_DELAY_MS 50 -> 20 ms (lockscreen aktif lebih cepat saat layar mati).
- Mode Kaca: bila shader kaca gagal/tidak ada, selubung + warna pilihan tetap digambar (fallback) dan error dicatat di logcat tag LiquidClock.
- v116: jam HANYA Silver (mode Kaca, tombol Kaca/Silver, slider Transparansi/Tepi/Refraksi dihapus dari panel; clockLook dipaksa "silver").
- Slider gelap/terang: putih pilihan tidak lagi dianggap "default" (sebelumnya sisi kanan slider jadi gelap).
- Swipe unlock tanpa PIN: unlock sistem dimulai langsung bersamaan dengan slide (slide 220 -> 150 ms), bukan setelah slide.
- v117: warna jam = badan solid cerah (bukan overlay 50% di atas silver); putih jauh lebih cerah; abu-abu lebih terang; silver bawaan lebih cerah; label Gelap/Terang di slider.
- Thumbnail Hoisly 1 meniru lockscreen asli (jam real-time dengan font/ketebalan/warna/stretch, posisi widget turun ke posisi asli).
- Tanggal pakai font iOS Bold TANN (sama dengan font Dev widget).
