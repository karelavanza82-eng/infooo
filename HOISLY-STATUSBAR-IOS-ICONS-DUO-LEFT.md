# Patch: ikon iOS, Duo semua ke kiri, ukuran per ikon, notif geser, Control Center, widget Otomatis

BELUM di-compile (tidak ada Gradle/Android SDK di sini). Build dulu di GitHub Actions.

## Status bar
- BT / ALM / VPN / HP (headphone) bukan teks lagi: digambar sebagai ikon bergaya iOS (Bluetooth, jam alarm, tag VPN, headphone). Ikon lokasi (panah) baru, tampil saat layanan lokasi Android aktif; ada saklar "Lokasi".
  Ikon digambar sendiri dengan Path (tidak ada akses internet di sini, dan SF Symbols Apple berlisensi, jadi tidak disalin).
- Mode iOS Duo: kanan hanya jam + cincin (Wi-Fi, sinyal, baterai). Lonceng senyap/Jangan Ganggu, 4G/5G, mode pesawat, BT, VPN, alarm, lokasi, titik aktivitas pindah ke kiri (animasi meluncur).
- Jam di Duo ikut bergeser bersama cincin saat animasi "disedot" Dynamic Island (sebelumnya bergeser ke arah sebaliknya).
- Notifikasi (pil) muncul di island: isi status bar bergeser keluar ke kedua tepi sampai hilang; saat notif hilang, kembali meluncur ke posisi semula (IslandBus.notice).
- Ukuran per ikon (normal & Duo terpisah): lonceng/DND, 4G/5G, pesawat, Bluetooth, VPN, alarm, lokasi, headphone, sinyal, Wi-Fi, baterai. Di Duo sinyal+baterai ada di dalam cincin, ukurannya lewat set "Ikon kanan · Mode iOS Duo"; Wi-Fi di dalam cincin punya slider sendiri.
- File: StatusBarView.kt, StatusBarPreferences.kt, DeviceStatusMonitor.kt, StatusBarOverlay.kt, StatusBarSettingsScreen.kt (+ test).

## Control Center
- Tahan kartu musik (halaman musik besar maupun tile kecil): zoom memakai layout musik kecil dari halaman depan Control Center, juga saat "Not Playing".
- Eye Comfort, Mode pesawat, Low Power, Dark mode, Lokasi: tidak lagi melempar ke Pengaturan. Satu ketuk langsung aktif kalau izin ada (WRITE_SECURE_SETTINGS atau Shizuku); kalau belum, muncul toast cara memberi izin.

## Widget
- Gaya baru "Otomatis": kaca blur dengan tint warna utama wallpaper (WallpaperManager.getWallpaperColors), ikut berubah saat wallpaper diganti. Teks otomatis gelap untuk wallpaper sangat terang.

## Belum dikerjakan
- Blank/frame + "Hoisly berhenti" setelah update: butuh logcat. 
- Dynamic Island tidak muncul untuk WhatsApp: butuh pengecekan izin akses notifikasi / daftar app / log.

## Notifikasi pil A: animasi pop-up memanjang
- Saat notifikasi aplikasi (gaya MESSAGE) muncul di island, island memanjang ke samping lalu mengendap, sama seperti animasi "disedot" saat menutup app (SwallowFx.pulse). Isi status bar ikut tergeser lalu keluar.
- File: IslandOverlay.kt. Mengikuti pengaturan "kurangi efek" (dimatikan jika aktif).
