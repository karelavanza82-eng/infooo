# Preset Hoisly: tampilan asli, wallpaper dan foto widget ikut berubah

## Yang diperbaiki
1. **Kartu preset menampilkan Home asli** (layout, ikon, widget, dock, kolom Cari) di atas wallpaper milik preset itu,
   sama seperti kartu "Home kamu sekarang". Gambar tiruan ("HOISLY WIDGET", ikon generik) dan label
   "Simpan ulang untuk foto asli" dihapus. Preset yang punya screenshot memakai screenshot itu; preset lama digambar
   langsung dari layout tersimpannya.
2. **Wallpaper ikut tersimpan dan ikut berubah.** Saat menyimpan, file asli wallpaper sistem disalin ke data preset
   (`home_setups/<id>.assets/wallpaper.img`). Saat "Terapkan", wallpaper itu dipasang lagi (`WallpaperManager.setStream`,
   layar utama). Live wallpaper dan wallpaper yang tidak bisa dibaca (izin foto) tidak bisa disalin; pesan status memberi tahu.
3. **Foto widget ikut berubah.** Penyebab: widget foto hanya memuat ulang kalau id atau stempel fotonya beda, padahal dua
   preset bisa punya id dan stempel sama dengan gambar berbeda. Sekarang ada `WidgetPhotos.generation` yang naik setiap kali
   preset mengganti file foto, dan `PhotoWidget` memakainya sebagai kunci.
4. **Tombol Terapkan** memakai kaca yang sama dengan tombol hapus (`glass(CircleShape)`), jadi mengikuti pengaturan
   glass Hoisly (Liquid / Frosted).

## Batasan
- Preset yang disimpan SEBELUM versi ini tidak punya data wallpaper (dan yang paling lama juga tidak punya foto widget dan
  pengaturan ikon). Data itu tidak pernah disimpan, jadi tidak bisa dipulihkan. Atur Home seperti yang diinginkan lalu
  simpan ulang dengan nama yang sama: preset itu diganti dan sejak itu lengkap.
- Belum dikompilasi atau diuji di perangkat (tidak ada jaringan untuk Gradle). Jalankan GitHub Actions dulu.

## File
`data/HomeSetupStore.kt`, `data/WidgetPhotos.kt`, `ui/widgets/SimpleWidgets.kt`, `ui/settings/SettingsViewModel.kt`,
`ui/settings/HomeSetupsScreen.kt`.
