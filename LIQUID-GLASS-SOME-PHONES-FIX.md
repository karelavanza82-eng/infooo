# Liquid glass tidak muncul di beberapa HP (v8)
Belum diverifikasi build. Jalankan: ./gradlew assembleDebug testDebugUnitTest

Penyebab yang ditangani (semuanya di `WallpaperBlur.kt`), bukan soal izin:
1. Wallpaper tidak bisa dibaca (live/video wallpaper, pembatasan vendor) -> dulu glass diam-diam jadi Frosted datar.
   Sekarang backdrop dilukis dari warna wallpaper (WallpaperColors), jadi Liquid tetap jalan.
2. Wallpaper beresolusi besar di HP RAM kecil -> decode penuh bisa OOM lalu gagal. Sekarang di-decode maksimal 2048 px sisi terpanjang.
3. Bacaan "preview" dan "blur" terpisah dan bisa tidak sama di ROM tertentu -> sharp/body hilang. Sekarang `load()` membaca ulang sendiri bila preview kosong.
Diagnostik (Pengaturan > Antarmuka) kini menampilkan baris "Backdrop: real wallpaper / painted from wallpaper colours".
