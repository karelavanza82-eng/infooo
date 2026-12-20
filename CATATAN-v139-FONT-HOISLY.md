# v139 - Font Hoisly berdiri sendiri + animasi jam naik (tanpa diperas)
Belum dikompilasi / dites di HP (tidak ada Gradle/Android di sini). Build: `./gradlew :app:assembleDebug`.

## 1. Animasi jam lockscreen saat daftar notifikasi di-swipe naik
- Sebelumnya jam DIPERAS (scaleY turun 58%) dan memudar sebagian, jadi terlihat seperti "terhapus" di video.
- Sekarang (LockScreenRoot.kt): ukuran dan bentuk jam tetap 100%, jam IKUT NAIK sejauh yang sama dengan daftar notifikasi
  (feedGrowPx), lalu fade out bersih (alpha = 1 - 1.35 x spread, sama dengan tanggal). Tanggal juga naik dengan jarak yang sama.
- Notification Center tidak diubah (sudah naik + fade tanpa diperas).

## 2. Dua font untuk SEMUA teks Hoisly
- `iOS_Bold_Font_TANN.ttf`  -> res/font/ios_bold_tann.ttf (sudah ada, identik)
- `SFUIText-Bold.ttf`       -> res/font/sfui_text_bold.ttf (BARU, juga di keyboard/src/main/res/font)
- Pusat: `ui/theme/HoislyFonts.kt` (Compose: `HoislyFonts.Tann/SfUi`, `HoislyTypefaces` untuk Canvas/Paint, `HoislyFontScope`)
  dan `keyboard/.../view/HoislyKbFonts.kt` untuk keyboard.
- `HoislyFontScope` membungkus SEMUA root Compose (Activity, Shade/Control Center, Recents, Notification Center, Island,
  lockscreen), jadi Text/TextField/tombol/dialog tanpa font sendiri otomatis memakai font Hoisly, bukan font bawaan HP.
- Diganti: Pengaturan (Glasmio typography), Control Center (Op.Body/Display), status bar (jam, baterai, jaringan, VPN),
  badge ikon, ikon kalender, kolom ketik (BasicTextField), judul folder, island (Inter/System), keyboard (saran, menu,
  clipboard, terjemah, emoji picker, loupe, pilihan Key Font), tema XML (android:fontFamily).
- Font lama yang tidak dipakai dihapus: inter_*.ttf, ios_sf_regular/medium.ttf.

## Yang sengaja TIDAK diubah
- Angka jam besar (gaya KLCK / pilihan font jam: hoisly_lock_clock, rothe, disclaimer, hy, antonio, bebas, sf, sfpro compressed)
  tetap karena itu desain wajah jam, bukan teks biasa.
- Emoji (font emoji), font impor pengguna untuk keyboard/island (pilihan manual).
- Teks yang digambar sistem Android (judul notifikasi sistem, Toast) tidak bisa diganti font oleh aplikasi.
- Kedua font hanya punya satu potongan (Bold), jadi semua teks tampil tebal.
