# v129m - Spring setelah PIN: blur/zoom wallpaper dihapus

Status: ditulis tangan, TIDAK dikompilasi di sini. Build: `./gradlew :app:assembleDebug`.

## Penyebab stutter
Setelah PIN, Home menggambar salinan wallpaper blur + zoom 1.12x (`UnlockWallpaperLayer`) di atas wallpaper tajam milik lockscreen
(lockscreen sendiri sudah tidak mem-blur). Akibatnya frame pertama "loncat" ke gambar blur, dan di saat yang sama worker membuat
`softCopy` (3x box blur) + `loadFull` (wallpaper resolusi penuh) lalu gambar dalam resolusi penuh di-scale tiap frame.
Jalur Notification Center tidak melewati hand-off ini, makanya terasa mulus.

## Perubahan
- `ui/home/HomeScreen.kt`: `UnlockWallpaperLayer` tidak dipanggil lagi.
- `ui/home/UnlockLayers.kt`: tinggal `hideSidePageWhileUnlocking` (layer wallpaper, `softCopy`, box blur dihapus).
- `lockscreen/LockScreenRoot.kt`: salinan soft yang tak terlihat (alpha 0) tapi tetap dihitung di worker dihapus.
- `ui/home/UnlockMotion.kt`: field/konstanta wallpaper (scale, blur, soft/sharp alpha) dihapus. Kurva spring ikon, dock, badge TIDAK berubah.
- `ui/settings/UnlockAnimationSection.kt`: preview ikut tanpa blur/zoom wallpaper.

Spring ikon setelah PIN dan setelah NC sekarang memakai jalur yang sama persis tanpa pekerjaan wallpaper tambahan.
