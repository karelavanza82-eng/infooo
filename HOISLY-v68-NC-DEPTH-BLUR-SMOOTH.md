# HOISLY v68 - NC depth + pengaturan NC sendiri + fix blur reset + lebih ringan

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Kotlin/Gradle di lingkungan penulisan).
Build lewat GitHub Actions lalu tes. Angka tuning gestur tidak diubah.

## 1. Jam tetap di dalam depth saat notifikasi digeser (Lock Screen + Notification Center)
Sebab: efek geser (jam naik + memudar) dipasang pada seluruh header, termasuk layer objek depth, dan depth sengaja dimatikan begitu
geser mulai (`spreadValue() < 0.01f`), jadi jam "keluar" dari depth.
- NotificationCenter.kt: efek geser dipasang hanya pada tanggal dan kotak jam (`spreadFx`), bukan pada kolom header.
  Kotak pembungkus objek depth tidak bergerak; jam naik di BELAKANG objek. Syarat `spread < 0.01` dihapus.
- LockScreenRoot.kt: syarat `spreadValue() < 0.01f` pada `visible` dihapus (jam di kotaknya sendiri sudah bergerak).

## 2. Notification Center bisa dikustom seperti Lock Screen
- Temuan bug: sheet membaca `LockScreenPreferences` langsung, jadi semua pengaturan di halaman Notification Center
  (gaya jam, font, tint, kecerahan, tanggal, widget, ...) tidak berpengaruh. Sekarang `ncLook.applyTo(lockPrefs)` dipakai.
- Baru di NotificationCenterPreferences: `clockWeight`, `clockStretchX/Y`, `clockDepth` (instalasi lama diisi dari nilai Lock Screen,
  tampilan tidak berubah sampai diedit).
- Depth otomatis (ML Kit) untuk NC: cutout dibuat dari gambar yang benar-benar tampil di NC (wallpaper sendiri atau wallpaper Home),
  sekali per gambar, disimpan di `notification_center_subject.png` + `.key`. PNG manual tetap bisa dipakai (opsional).
  Tidak jalan sampai 2,5 dtk setelah Home mulai. Kalau gagal, saklar mati sendiri dan alasannya tampil di pengaturan.
- Posisi/ukuran jam mengikuti Lock Screen persis hanya selama pengaturan jam NC sama dengan Lock Screen; kalau diubah di NC, pakai angka NC.
- Halaman Pengaturan > Notification Center: saklar Efek depth, slider ketebalan, lebar, tinggi jam, PNG sendiri, status unduh/potong.

## 3. Blur liquid glass reset / hilang setelah HP mati lalu hidup
Penyebab yang ditemukan:
- `LauncherViewModel.refreshWallpaper` menimpa glass dengan `null` kalau pembacaan wallpaper gagal sebentar tepat setelah layar nyala
  (umum di HiOS/XOS) -> blur hilang. Sekarang: 4x coba ulang (300/600/1200/2400 ms) dan TIDAK PERNAH menimpa hasil yang bagus dengan kosong.
- `onColorsChanged` datang bertubi-tubi saat layar nyala dan tiap kali memaksa baca + blur ulang. Sekarang di-debounce 800 ms.
- `LockWallpaperCache`: setelah unlock cache dikosongkan, dan kalau pembacaan gagal yang tampil wallpaper bawaan app (terlihat "kereset").
  Sekarang gambar asli terakhir disimpan (`lastGood`), wallpaper bawaan hanya pilihan terakhir dan tidak disimpan sebagai asli.
- Lock Screen dan Notification Center mem-blur ulang di CPU setiap muncul. Sekarang `GlassBodyCache` menyimpan hasilnya per gambar.
- Control Center: `prepareProvisional` menandai "sudah siap" sebelum pembacaan berhasil, jadi pembacaan gagal sesudah layar nyala
  membuat blur CC tidak pernah disiapkan lagi. Sekarang ditandai setelah berhasil, dan saat SCREEN_ON / USER_PRESENT disiapkan ulang (4x coba).

## 4. Lebih ringan / tidak mudah panas
- Jam Lock Screen dan Notification Center tidak lagi recompose tiap detik; bangun sekali per menit, tepat di pergantian menit.
- Wallpaper ukuran penuh (parallax) hanya dibaca kalau efek parallax aktif dan mode performa mati.
- Wallpaper tidak didekode ulang tiap layar mati kalau id wallpaper sama.
- Blur CPU lock/NC di-cache (lihat 3). Depth otomatis NC ditunda 2,5 dtk dan hanya jalan kalau saklar aktif.

## Yang BELUM dikerjakan / perlu dicek di HP
- "Paling smooth di semua overlay" belum bisa diukur tanpa perangkat: tidak ada profiling (Macrobenchmark / Perfetto). Perubahan di atas
  hanya sumber kerja berulang yang ketemu dari membaca kode. Kalau masih panas, kirim hasil `adb shell dumpsys gfxinfo` / Perfetto trace.
- Belum ada layar edit-mode drag untuk NC (pengaturan lewat halaman Pengaturan, bukan tekan-tahan di panel).
- Tidak dikompilasi: kalau ada error build, kirim lognya.

## File
UBAH lockscreen/{NotificationCenter,NotificationCenterPreferences,NotificationCenterSubject,LockScreenSubjectLayer,LockScreenBackdrop,LockScreenWallpaper,LockScreenRoot}.kt
UBAH ui/settings/NotificationCenterSettingsScreen.kt, LauncherViewModel.kt, MainActivity.kt, controlcenter/{ShadeBackdrop,ShadeService}.kt
