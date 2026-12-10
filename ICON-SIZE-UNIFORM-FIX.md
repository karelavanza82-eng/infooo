# Hoisly: ukuran ikon seragam (icon size uniform fix)

## Masalah
Sebagian ikon tampak lebih besar dari yang lain di grid yang sama (mis. Black Android, Basara 2,
Melolo, Manajer MT, Base44, Hiosly dan folder ±195 px vs ChatGPT, Shizuku, CapCut, DANA, Picsart ±182 px).

Penyebab: semua ikon yang digambar launcher (adaptive, legacy, custom) selalu memenuhi kotak ikon penuh,
tetapi gambar dari icon pack biasanya punya margin transparan ±3% di tiap sisi. Hasilnya ikon dari
pack terlihat ±7% lebih kecil dari ikon aplikasi yang tidak ada di pack (fallback ke ikon bawaan app).

## Perbaikan
- `IconPixels.kt`: `marginTileBounds()` mencari kotak tile sebenarnya (ikon solid atau kaca
  translusen) dan hanya mengembalikan nilai kalau ikon itu tile persegi yang punya margin.
  Glyph tanpa latar, ikon bulat, dan ikon yang sudah penuh tidak disentuh.
- `IconLoader.kt`:
  - `fillTile()` memotong margin lalu memperbesar tile sampai memenuhi kotak ikon (skala 1.02 supaya
    rim antialias dan sudut bawaan terpotong oleh bentuk squircle Hoisly).
  - `renderIconPack()` menggambar drawable pack 2x lebih besar dulu (maks 1024 px) lalu diperkecil,
    supaya hasil setelah diperbesar tetap tajam.
  - `finish()` memanggil `fillTile()` untuk semua jalur (pack, adaptive, legacy, custom icon dari pack),
    jadi ukuran visual semua ikon sama di Home, Dock, Folder, Pencarian dan Library.
- `IconPixelsTest.kt`: test untuk tile ber-margin, tile kaca translusen, tile yang sudah penuh,
  serta glyph dan ikon bulat.

## Belum diverifikasi
Belum dikompilasi atau dijalankan di sini (tidak ada jaringan untuk Gradle). Jalankan GitHub Actions
(ci.yml) dulu. Ikon dengan tile yang sengaja kecil di dalam kanvas (di bawah 60% lebar) tidak diperbesar.
