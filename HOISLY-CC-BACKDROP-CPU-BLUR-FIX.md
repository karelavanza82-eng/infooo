# HOISLY Control Center — latar belakang ikut blur (v10)

Masalah: yang blur cuma tile/shortcut (kaca), sedangkan latar di belakang panel tetap tajam (teks TikTok masih terbaca).

Penyebab: blur latar digambar dengan `Modifier.blur` (RenderEffect) dari screenshot layar. Kalau screenshot telat/ditolak,
atau efek render tidak jalan, yang tampil adalah app asli di belakang jendela (tajam, hanya digelapkan scrim). Mode "Solid"
juga tidak menggambar blur sama sekali, hanya scrim.

Perbaikan:
- `ShadeBackdrop.backdrop`: gambar latar sekarang di-blur di CPU (box blur 3 pass pada salinan 1/4 layar), kekuatan mengikuti
  slider "Kekuatan blur" (0-72 dp). Slider digerakkan -> blur dibuat ulang di thread latar.
- `ShadePanel`: menggambar gambar yang sudah blur itu (tanpa `Modifier.blur`). Mode "Glass" dan "Solid" sama-sama blur;
  hanya "Jernih" tetap bening.
- `ShadeService.applyBlur`: selama gambar latar belum ada, blur jendela sistem (FLAG_BLUR_BEHIND) dipakai sebagai penutup celah
  bila HP mengizinkan; begitu gambar datang, blur jendela kembali 0.
- `WallpaperBlur.blurCopy` ditambahkan.

Build belum diverifikasi di sini (tanpa Gradle/jaringan): jalankan GitHub Actions. Matikan lalu nyalakan lagi layanan
aksesibilitas Hiosly setelah update.

File diubah: controlcenter/{ShadeBackdrop,ShadePanel,ShadeService}.kt, ui/glass/WallpaperBlur.kt

## Tambahan: real-time
- Kalau HP mengizinkan blur jendela, latar di-blur SISTEM tiap frame (ikut video/scroll/game di belakang), kekuatan 0-72 dp mengikuti slider.
- Kalau tidak, dipakai gambar blur CPU dari screenshot yang diperbarui terus (Android 14+).

## v12 — pinggir layar masih tajam
- Screenshot satu jendela punya area transparan (jendela tidak menggambar apa-apa di situ: pinggir, bar, overlay). Blur lama ikut
  merata-ratakan alpha, jadi area itu tetap transparan dan app asli yang tajam tembus di pinggir.
- `WallpaperBlur.blurCopy` sekarang memblur warna premultiplied lalu hasilnya dibuat 100% buram: lubang terisi warna blur
  di sekitarnya, jadi seluruh layar tertutup blur sampai ke tepi.

## v13 — di Home malah tajam
- Home Hoisly menggambar ikon di jendela transparan, wallpaper digambar sistem DI BELAKANG jendela, jadi screenshot jendela Home
  hampir kosong (hanya ikon). Blur-nya ikut transparan, Home asli yang tajam tembus (dock yang blur sedikit).
- `ShadeBackdrop.withWallpaper`: screenshot ditumpuk di atas wallpaper dulu, baru di-blur. Wallpaper di-cache (`cacheWallpaperBase`).

## v14 — konsisten di semua app (Home, TikTok, dll)
- Penyebab tidak konsisten: sebelum panel muncul, di Android 14+ screenshot-nya juga satu jendela. Di Home hasilnya hampir kosong
  (wallpaper digambar sistem di belakang jendela), jadi tidak ada latar blur. Di app lain ada bar/overlay yang ikut hilang.
- Sekarang foto sebelum buka (`sample`) SELALU seluruh layar (selama panel masih tertutup, expansion < 0.08).
- Foto satu jendela saat panel terbuka (live) hanya dipakai kalau hampir seluruhnya buram/pekat (>= 85%). Kalau sebagian besar
  transparan (Home), foto seluruh layar tadi dipertahankan.

## v15 — blur 100% sisi kiri/kanan/atas/bawah tidak ikut blur
- Blur jendela sistem (FLAG_BLUR_BEHIND) dengan radius besar meninggalkan pinggir layar tajam. Pada 19% bagus, pada 100% gagal.
- Sekarang gambar blur CPU (buram 100%, menutup seluruh layar) selalu dipakai begitu ada. Blur jendela hanya penutup celah
  sebelum gambar ada, radius dibatasi 24 dp.
- Real-time: gambar diperbarui terus (~3x per detik, Android 14+), tampil lewat cross-fade.

## v16 — ganti app masih ketinggalan yang lama + tanpa Liquid Glass
- Latar pengganti dari gambar tersimpan app (`seed`) dihapus: sering gambar app SEBELUMNYA, tampil dulu lalu bertabrakan
  (kelip) dengan gambar asli. Sekarang hanya foto asli (blur jendela jadi penutup celah singkat).
- Saat app di depan berganti (`refreshNow`), catatan gambar lama direset supaya foto baru selalu langsung dipakai
  (termasuk Home yang transparan, yang di v14 bisa tertolak dan membuat gambar app lama menempel).
- Cross-fade antar gambar dipercepat 260 ms -> 120 ms.
- Control Center selalu memakai kaca default (Frosted). Saklar Liquid Glass Hiosly tidak lagi mengubah Control Center.
