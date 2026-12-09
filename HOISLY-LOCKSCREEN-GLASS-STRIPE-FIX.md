# Lock Screen: fix garis hijau (glass membaca wallpaper dengan skala salah)

Penyebab: wallpaper lockscreen dimuat 2x lebih kecil dari layar (`LOCK_WALLPAPER_DOWNSCALE = 2`), tapi `GlassSource`
dibuat dengan `sharpDownscale = 1`. Shader kaca lalu membaca bitmap dengan koordinat layar penuh, keluar dari tepi
bitmap, dan piksel tepi "ditarik" jadi garis-garis. Slider Pembiasan hanya mematikan bevel di tepi; isi kaca tetap
membaca bitmap itu, jadi pembiasan OFF tidak menolong.

Perubahan:
- `LockScreenWallpaper.kt`: konstanta `LOCK_WALLPAPER_DOWNSCALE`, dipakai saat memuat wallpaper.
- `LockScreenRoot.kt`: `sharpDownscale` dan `downscale` memakai konstanta itu (juga benar untuk mode Frosted).
- `LockScreenRoot.kt`: plat kaca layar-penuh dihapus, jadi wallpaper lockscreen = wallpaper Home persis.
- `LockScreenClock.kt`: angka jam digambar sebagai kaca (isi putih memudar ke bawah + bevel dalam + garis tipis luar).

Belum dibuild/diuji di lingkungan ini (tidak ada Gradle/jaringan); tolong build lewat GitHub Actions / Android Studio.

## Swipe up: sudut bawah melengkung + kaca terlihat
- `ElasticUnlockShape.kt`: fungsi baru `liftedSheetShape(bottomRadiusPx)` = tepi bawah lurus, dua sudut bawah membulat.
- `LockScreenRoot.kt`: radius sudut naik mengikuti tarikan (maks 48dp); sheet diberi lapisan kaca tipis (veil) dan garis tepi
  yang lebih terang di bawah/sudut saat ditarik.

## Swipe up: bayangan hitam di pinggir + kaca lebih terasa + jam kaca tanpa outline
- `LockScreenRoot.kt`: `shadowElevation`/ambient/spot shadow pada sheet DIHAPUS. Sheet itu transparan, jadi bayangan Android
  tembus ke bagian dalam dan terlihat sebagai pita gelap di kiri/kanan. Bayangan sekarang digambar renderer kaca di LUAR bentuk saja.
- `LockScreenRoot.kt`: saat ditarik ke atas muncul "plat kaca" (di bawah sheet UI) memakai renderer Liquid/Frosted yang sama,
  refraksi dipaksa maksimum -> tepi bawah melengkung jadi lensa pembesar. Plat memudar masuk sesuai tarikan, hilang saat lepas.
- `LockScreenRoot.kt`: garis tepi sheet dibuat tipis & samar (alpha 0.03-0.30), gradient gelap atas/bawah memudar saat plat kaca tampil.
- `LockScreenClock.kt`: outline dihapus (stroke bevel 3dp + hairline luar). Angka = slab kaca penuh: isi putih bergradasi,
  cahaya lembut dari tepi ke dalam (tanpa garis keras), kilau diagonal. Rim/refraksi kotak pembungkus dimatikan di jam.
Belum dibuild; build lewat Android Studio / GitHub Actions.
