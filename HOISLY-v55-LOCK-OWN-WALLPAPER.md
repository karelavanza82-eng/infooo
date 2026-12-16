# v55 - Wallpaper lockscreen sendiri + wallpaper tidak ikut swipe
1. Wallpaper khusus Lock Screen (LockScreenOwnWallpaper.kt): dipilih di Pengaturan Lockscreen > "Wallpaper lockscreen sendiri",
   disimpan di file privat app, terpisah dari Home/Sistem dan Notification Center. Belum dipilih = ikut wallpaper sistem. Ada tombol hapus.
   Dipakai hanya di LockScreenRoot (rememberLockScreenWallpaper); di-preload saat layar mati.
2. Swipe ke atas untuk buka: wallpaper tetap diam. Zoom wallpaper saat exit dihapus dan pelat kaca lensa (yang membelokkan wallpaper di bawah sheet) dimatikan (`if (false && glassK > 0f)`).
Belum di-build; jalankan Actions / ./gradlew :app:assembleDebug.
