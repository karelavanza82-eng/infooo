# Hoisly: Share & scan preset lewat QR (v46)

## Cara pakai
- **Bagikan**: Settings > Preset Hoisly > ikon QR di kartu preset. Muncul QR yang berganti otomatis (untuk scan kamera) + tombol *Simpan gambar* / *Kirim gambar* (satu gambar berisi semua QR, untuk scan dari gambar). Kirim sebagai File/Dokumen agar tidak dikompres.
- **Scan**: Preset Hoisly > *Scan QR preset*. Kamera langsung, atau *Scan dari gambar* (boleh pilih beberapa gambar). Setelah lengkap: *Simpan & terapkan* atau *Simpan saja*.

## Isi yang ikut
Layout Home, pengaturan launcher (icon pack, glass, animasi, dll), foto widget, ikon custom, wallpaper (diperkecil: sisi panjang 720px, JPEG q42).
Kalau terlalu besar untuk QR, yang dibuang berurutan: ikon custom, wallpaper, foto widget. Batas 60 QR.

## Keamanan
PIN / password / hash / salt / token / onboarding TIDAK PERNAH diekspor, dan dibuang lagi saat impor walau QR-nya dimodifikasi. Nama file aset divalidasi, dekompresi dibatasi 6 MB.

## File
- data/PresetShare.kt, data/QrCodec.kt (baru)
- ui/settings/PresetQrScreens.kt (baru)
- data/HomeSetupStore.kt (importShared, assetFiles), ui/settings/SettingsViewModel.kt, ui/settings/HomeSetupsScreen.kt
- app/build.gradle.kts: zxing core 3.5.3 + CameraX 1.4.2

## Status verifikasi
Belum dikompilasi (tidak ada akses jaringan untuk Gradle). Jalankan GitHub Actions dan kabari kalau ada error build.
