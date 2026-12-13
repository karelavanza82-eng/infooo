# Lockscreen: Recents guard + responsive layout

1. Recents/Home saat lockscreen aktif
   - `LockScreenGuard` (baru) + hook di `ShadeService.onAccessibilityEvent`: kalau jendela Recents / launcher muncul
     saat keyguard terkunci dan lockscreen Hoisly aktif, lockscreen langsung dibawa ke depan lagi
     (startActivity + `am start` via Shizuku bila tersedia). Tidak bergantung pada flag `send-disable-flag`
     yang diabaikan launcher HiOS/XOS.
   - Kamera / pilih wallpaper memanggil `LockScreenPreferences.pauseGuard()` supaya tidak ikut dibounce.
2. Kartu lockscreen tidak muncul di Recents: `FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS`, `taskAffinity` sendiri,
   `AppTask.setExcludeFromRecents(true)`, dan `finishAndRemoveTask()` saat unlock.
3. Tombol Back diabaikan selama perangkat terkunci.
4. Responsif: `HoislyLockScreen` mengskala semua dp/sp terhadap layar 390x844dp (min lebar/tinggi, 0.72x-1.35x),
   fontScale dibatasi 0.85-1.15, Activity dikunci portrait.

Belum dikompilasi/diuji di perangkat (tidak ada Android SDK di lingkungan ini). Jalankan build via GitHub Actions.
Syarat: layanan aksesibilitas Control Center (ShadeService) harus aktif.
