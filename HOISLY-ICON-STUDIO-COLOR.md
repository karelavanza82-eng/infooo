# Hoisly: warna ikon ala Icon Studio (ganti warna tile hitam)

Cara pakai: tahan layar Home > Edit > **Warna ikon** > panel "Kustomisasi Ikon".
- Ikon palet: pilih warna preset. Slider hue + terang/gelap: warna bebas.
- Ikon pensil: deteksi warna otomatis dari wallpaper (live).

Perubahan:
- PackColor.kt: `recolorDarkTile` baru. Per piksel berdasarkan luminance, jadi tile hitam (gradient, glass, clear)
  diganti total ke warna pilihan, kilau/gradient asli tetap, glyph putih tetap. Fallback ke `recolorTile` lama.
- IconStyle.kt: `packColor` diaktifkan lagi (sebelumnya dipaksa None). Mode auto pakai `studioTint(wallpaper)`.
- IconLoader.kt: recolor berlaku untuk SEMUA ikon (pack APK, pack bawaan, ikon bawaan app), bukan hanya pack eksternal.
  Selalu bekerja di salinan bitmap.
- IconColorCustomizePanel.kt: judul, ikon palet + ikon pensil (auto), preset marun/teal dll.
- EditModeParts.kt + HomeOverlays.kt: menu "Warna ikon" di Edit, panel dibuka dari sana.

Belum dikompilasi (tidak ada Gradle/jaringan di sini): jalankan GitHub Actions dulu.
