# v48.3 – Control Center aktif putih + warna tile icon pack

## Control Center
- Tile aktif (bulat, pill, Focus list, konektivitas, zoom) = kaca PUTIH. Tidak lagi ikut slider "glass opacity"
  (dulu alpha putih dikali skala global, jadi abu-abu/gelap). Parameter baru `solidTint` di `Modifier.glass`.
- Tombol konektivitas aktif (Wi-Fi, Bluetooth, dll.) sekarang putih + glyph berwarna, bukan lingkaran biru/hijau.
- `glassShine` dirombak mengikuti foto referensi iOS 26: rim terang tegas (kuat di kiri-atas & kanan-bawah),
  pita pembiasan di dalam rim, garis gelap tipis di bawahnya (efek kaca tebal), pantulan specular melengkung di atas.

## Icon pack (APK)
- Pewarnaan sekarang HANYA ke tile/kotak latar icon. Glyph (abu-abu bawaan pack) tidak berubah.
- Warna tile diambil per icon dari sampel pojok/tepi, lalu semua piksel yang dekat warna itu diganti tint penuh
  (bukan lagi duotone yang menggelapkan tint jadi 12%). Tile kaca transparan dibuat solid supaya warna terlihat.
- Icon tanpa tile (glyph polos / bentuk bulat) tidak diubah.

Belum dikompilasi di sini (tidak ada akses Gradle). Jalankan GitHub Actions / build sebelum install.

## v48.5
- Tile icon pack: warna tile = cluster warna dominan icon (bukan sampel pojok), jadi tile kaca/transparan juga berubah.
  Ambang glyph diperketat supaya logo tidak ikut berwarna. Icon tanpa tile/full-art tidak disentuh.
- Control Center: hapus pita/garis gelap tambahan; kembali ke SATU rim tipis + frosted. Edge renderer dimatikan di shade
  supaya tidak dobel garis.

## v48.6
- Pewarnaan icon DIHAPUS: menu "Customize" di edit mode dan panel warna icon dicabut, warna icon pack (tile) dimatikan.
  Icon pack tampil dengan warna aslinya. Control Center tidak berubah.
