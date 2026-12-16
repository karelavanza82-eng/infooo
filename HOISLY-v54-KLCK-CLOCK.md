# v54 - Jam besar lockscreen: gaya preset KLCK (iOS 26 beta2 by Alan)
Hanya jam besar di lock screen (GlassClock dipanggil dengan klck = true). Tanggal, musik, widget, Bold Clock Big, Notification Center tidak berubah.
- Jam: format 24 jam, dua digit (01:55, 13:05)
- Warna: gradasi pastel palet preset (7FA8FF -> 9CC6FF -> A4EAFE); kalau warna jam dipilih sendiri, dipakai gradasi dari warna itu
- Blur: wallpaper di dalam digit di-blur (KLCK_BLUR_DP = 14, API 31+)
- Sorot tepi: rim putih tajam (kuat kiri-atas, lembut kanan-bawah) + glow tipis di dalam tepi + garis tipis luar; tanpa bevel gelap / bayangan
Atur: KlckTop/KlckMid/KlckBottom, KLCK_BLUR_DP, lebar rim (1.7.dp) di LockScreenClock.kt. Belum di-build; jalankan Actions / ./gradlew :app:assembleDebug.
