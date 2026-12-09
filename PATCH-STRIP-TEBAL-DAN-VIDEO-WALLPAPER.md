# Patch: ketebalan strip + wallpaper video

## 1. Ketebalan strip (Control Center & Recent Apps)
- `ControlCenterPreferences.kt`: `handleThickness`, `recentsThickness` (dp, 1.5 - 12, bawaan 2.5 = tampilan lama), disimpan di SharedPreferences.
- `ControlCenterAppearanceSettingsScreen.kt`: slider "Ketebalan strip Control Center" dan "Ketebalan strip Recent Apps".
- `ShadeService.kt`: tinggi garis strip memakai nilai itu (saat dibuat, saat setelan berubah, dan batas "mepet bezel bawah").

## 2. Wallpaper Notification Center: foto ATAU video
- `VideoWallpaper.kt` (baru): penyimpanan video, `VideoWallpaperLayer` (TextureView + MediaPlayer, loop, tanpa suara, center-crop, berhenti saat app tidak tampil).
- `NotificationCenterWallpaper.kt`: menerima video; frame pertama jadi gambar diam (dipakai kaca/blur), video diputar di atasnya.
- `NotificationCenter.kt`: video diputar di sheet dan di backdrop saat menutup, hanya selama terlihat.
- Menu: Notification Center > "Wallpaper Notification Center (foto / video)".

## 3. Wallpaper Home + Lock: foto ATAU video
- `LockWallpaperInstaller.kt`: pilih video -> disalin, frame pertama jadi wallpaper statis, lalu layar "Setel wallpaper" live wallpaper dibuka. Pilih foto -> video lama dihapus.
- `HoislyVideoWallpaperService.kt` + `res/xml/hoisly_video_wallpaper.xml` + entri di `AndroidManifest.xml`: live wallpaper yang memutar video di Home.
- `LockScreenRoot.kt`: Lock Screen Hoisly memutar video yang sama (hanya jika live wallpaper Hoisly sedang aktif; kalau tidak, tampil frame pertama). `LockScreenWallpaper.kt`: kaca membaca frame pertama saat live wallpaper aktif.
- Menu: Lock Screen > "Pasang wallpaper (foto / video)".

Catatan: belum dibuild/diuji di lingkungan ini (tidak ada Gradle/jaringan). Build lewat GitHub Actions / Android Studio.
