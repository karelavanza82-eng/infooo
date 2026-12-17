# Hoisly v81 — Pengaturan tidak tembus wallpaper

Dasar: v79 + patch v80 (lockscreen) sudah digabung.

## Diperbaiki di v81
- GlasmioSettingsTheme: reduceTransparency = true -> kartu, tombol kembali, toolbar jadi solid (teks di belakang tombol kembali tidak terlihat lagi).
- SettingsActivity: LocalGlassSource = null -> Pengaturan tidak lagi mengambil/menampilkan wallpaper.
- SettingsScaffold: latar halaman hitam solid.
- SettingsApp: tiap halaman dibungkus latar hitam solid (animasi geser tidak menampilkan wallpaper).
- Berlaku juga untuk layar lain yang memakai IosStandalone (Perizinan, Control Center Setup, dll).

## Catatan
- Belum dibuild di sini (tanpa jaringan). Build lewat GitHub Actions / Android Studio.
- Alur setup awal (Onboarding / FinishSetup) tetap menggambar wallpaper sendiri.
