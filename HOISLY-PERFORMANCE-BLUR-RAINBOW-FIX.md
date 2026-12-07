# Patch: wallpaper burik setelah PIN, blur mode performa, pelangi penuh

- UnlockLayers.kt: lapisan wallpaper tajam kini memakai wallpaper resolusi penuh (WallpaperBlur.loadFull), bukan preview 1/3 yang diperbesar (penyebab "144p"). Blur dibuat dengan box-blur 3 pass lalu diperbesar GPU (FilterQuality.High), bukan perkecil-perbesar bertahap.
- LockScreenRoot.kt: Image wallpaper + versi lembut memakai FilterQuality.High.
- PerformanceShockwave.kt: sampling sedotan 40 sampel berbobot gaussian + rotasi per piksel (tidak ada lagi salinan/bayangan teks); blur lebih kuat.
- PerformanceIslandBlob.kt: pelangi membentang penuh dari tepi ke tepi dynamic island (terpotong rapi oleh bentuk island).
Belum dikompilasi/diuji di sini (tanpa jaringan).
