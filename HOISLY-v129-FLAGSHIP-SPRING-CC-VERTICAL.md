# v129 - Flagship = IosLaunchAnimator, animation scale 80% = 1x, Control Center vertical + music + liquid glass

Status: ditulis tangan, TIDAK dikompilasi/dites di sini (tidak ada Gradle). Build: `./gradlew :app:assembleDebug`.

## Sudah
- Flagship Glide (`ui/home/AppMotionStyles.kt`) = port MorphWindowView/IosLaunchAnimator: scrim 22%, window icon->layar linear,
  radius 0.28*lebar ikon -> radius layar (q^0.55), ikon ikut di-stretch & hilang 20% awal, snapshot app (saat tutup) fade 0.04..0.36,
  spring omega 17 (open zeta 0.78 = mantul ~2%, close zeta 1.0), home blur linear + mengecil 5%.
- Skala animasi: default 80% = 1x (`SignatureMotion.durationMs` = baseMs / (persen/80)); 10% = 8x lebih lambat; 100% = 1.25x.
  Default `animationSpeedPercent` 30 -> 80. `Motion` (spring lain) tetap dapat nilai lama via `legacyMotionPercent` supaya tidak berubah.
- Control Center: pager VERTIKAL (`PageSwipe.kt` + `ShadePanel.kt`): geser atas = halaman berikut, bawah = sebelumnya,
  spring mantul (damping 0.6, stiffness 225 x skala animasi), fling membawa kecepatan, rubber band di ujung.
  Anti-bentrok tutup: swipe yang MULAI di 14% bawah panel, atau swipe atas di halaman terakhir -> tetap menutup CC (panelDrag).
  Slider vertikal (brightness/volume) di-`swipeExempt`.
- Halaman musik (`MusicPageLarge`) dipasang: urutan 0 utama, 1 konektivitas, 2 musik, 3 pengaturan; ikon musik di rail.
- Liquid glass tile (`controlcenter/LiquidGlassTile.kt`): body gradient diagonal, 2 specular radial, tepi 1.2dp gradient (dari GlassTileView).
  Dipakai di `Modifier.glass` (tile aktif putih tetap solid) dan `glassShine`.

## v129b
- Latar blur tile CC: saturasi 1.8 lalu terang x1.22 (ColorMatrix GlassTileView) dibakar ke body blur (`WallpaperBlur.punchBody`,
  hanya jalur deepFrost = Control Center). Tuning: `CC_SATURATION`, `CC_BRIGHTNESS`.
- Jeda per-baris: `controlcenter/PageLag.kt`. 8 bucket tinggi, tiap bucket filter eksponensial tau = 0.010 + rank*rowLag (rowLag 0.075 s,
  baris searah gerak memimpin), mengikuti posisi halaman. Halaman utama bergerak per tile lewat `Modifier.ccPageLag(y)` (dipasang di
  semua tile `PresetCanvas` + tombol + dan power); halaman lain tetap satu blok. Ikut skala animasi.

## Belum / perlu dicek
- Belum dikompilasi: kemungkinan perlu perbaikan import/typo kecil.
- Dock fade 45% saat buka app belum.
- Tampilan halaman musik belum disamakan persis dengan foto (art besar + judul + seek + transport + volume + AirPlay);
  yang dipakai `TallMediaCard` yang sudah ada. Tombol AirPlay belum ada.
- Pengguna lama yang slider-nya tersimpan 30% tetap 30% (sekarang 3.75x lebih lambat): reset slider ke 80%.
