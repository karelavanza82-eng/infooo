# CC tidak hitam dulu + warna icon pack APK

## 1. Control Center: tile hitam lalu berubah
Penyebab: sebelum screenshot pertama masuk, tile digambar dengan warna fallback gelap (0xFF26262A, alpha 0.86),
palette awal mode gelap (luminance default 0.15), dan stand-in backdrop 0xFF17181C alpha 0.92.
- ShadePanel: fallback glass jadi veil terang 0x59FFFFFF.
- ShadePanel: stand-in backdrop mengikuti terang/gelap, alpha 0.70 (sebelumnya selalu gelap 0.92).
- ShadeBackdrop: luminance wallpaper dihitung di prepareProvisional dan dipasang di showProvisional,
  jadi warna teks/tile benar sejak frame pertama.

## 2. Warna icon pack APK
- Baru: ui/icon/PackColor.kt (hue, saturasi, kecerahan, tint duotone + kekuatan).
- Icon hitam jadi kaca berwarna, glyph putih tetap putih (tint 100%). Tint 0% = asli.
- Settings > Icons > Warna icon pack (muncul saat memakai icon pack APK).
- Ikut tersimpan di settings, Reset, dan cache key icon.

Belum dikompilasi (tidak ada jaringan Gradle). Jalankan build GitHub Actions dulu.

## Update: warna berlaku ke SEMUA icon
Selama icon pack APK dipilih, warna dipakai di IconLoader.loadForPack pada hasil akhir semua icon:
icon dari pack, aplikasi yang tidak ada di pack (icon aslinya), dan icon yang diganti satu per satu
(Edit icon pack / custom icon).
