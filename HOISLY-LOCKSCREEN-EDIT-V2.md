# Editor lockscreen v2

Cara pakai: ketuk 2x garis bawah -> mode edit.
- Ketuk jam 1x: tile warna (sama seperti tile widget lama) + ketebalan. Tahan jam: tile kecil "Depth Effect".
- Ketuk date / widget kiri / hello atau shortcut kanan: tile warna yang sama, warna tiap elemen terpisah.
- Widget kiri: pilih jenis (Info device, Ring baterai, Ring disk, Ring hari) di tile-nya.

Depth Effect: otomatis (ML Kit subject segmentation, perlu Google Play Services; model diunduh sekali). Jam di belakang objek wallpaper.
Menu PNG manual di Settings Hoisly (Lock Screen dan Notification Center) dihapus.
Notification Center ikut: warna, ketebalan, ukuran jam, warna date, jenis widget, dan depth effect.
File baru/ubah: LockScreenEditor, LockScreenRoot, LockScreenClock, LockScreenWidgets, LockScreenLogos, LockScreenSubjectLayer,
NotificationCenter, LockScreenPreferences, WidgetColors, build.gradle.kts, AndroidManifest.xml.

## v49d: tampilan preset "Liquid Fake Beta 4"
File .klck terkunci (layout terenkripsi), jadi tampilan ditiru dari thumbnail: jam kaca transparan, kartu musik dengan bintang/AirPlay,
tombol bawah bulat transparan bergaris putih. Gaya jam bisa diganti Kaca/Silver di tile jam. Tile kustomisasi tetap tile Hoisly.
