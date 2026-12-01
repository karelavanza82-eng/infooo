# Lock Screen: tampilan tetap "PRESET V11 iOS GLASS"

Semua kustomisasi lock screen dihapus. Lock screen sekarang punya SATU tampilan tetap yang disalin dari preset KLCK `PRESET V11 iOS GLASS`.
Fitur di luar lock screen (Dynamic Island, Control Center, home, dll) tidak diubah.

## Yang tersisa untuk diatur
- Ganti wallpaper (atau kembali ke wallpaper sistem)
- Kecerahan jam: Transparan ↔ Terang
Bisa dari Pengaturan > Lock Screen, atau tahan lama di lock screen.

## Disalin dari preset
- Jam: font preset `MyFontlarge.otf` (res/font/hoisly_lock_clock.otf), besar dan ramping memanjang ke bawah, format `h:mm`, efek kaca (isi putih transparan memudar ke bawah + rim terang + bevel).
- Tanggal: `EEEE, d MMM` ("Senin, 2 Nov"), SF Pro Rounded Semibold (subset Latin, res/font/hoisly_lock_date.otf), putih 74%.
- Ikon gembok di atas tanggal.
- Widget musik "WG Music2": kaca, cover, judul/artis Inter Bold, ikon not musik preset, progress + waktu, tombol rewind/play/forward; hanya muncul saat musik diputar.
- Bawah: cincin sidik jari (ketuk / tahan → buka kunci Android), tombol senter & kamera dengan ikon preset, "● N Notification", home bar.
- Notifikasi: tumpuk gaya iOS (kartu terbaru di atas, 2 kartu mengintip di bawah), ketuk untuk membuka jadi daftar yang bisa di-scroll; kartu mengecil & memudar saat di-scroll ke atas. Latar setiap kartu = wallpaper yang di-blur tepat di belakangnya.
- Widget baterai iOS ("31% iPhone") dengan "iPhone" diganti otomatis nama tipe HP (Device name Android, atau merek + model). Tidak ada widget alarm.

## File
- Dihapus: `LockScreenCustomizerNew.kt`, `LockScreenParts.kt`, pemilih font, depth effect, pilihan font/warna/posisi/shortcut.
- Baru: `LockScreenBackdrop.kt`, `LockScreenWidgets.kt`, `LockScreenNotifications.kt`.
- Ditulis ulang: `LockScreenRoot.kt`, `LockScreenClock.kt`, `LockScreenPreferences.kt`, `LockScreenModel.kt`, `LockScreenWallpaper.kt`, `HoislyLockScreenActivity.kt`, `ui/settings/LockScreenSettingsScreen.kt`, unit test lock screen.
- Aset baru: `res/drawable-nodpi/lock_ic_flashlight.png`, `lock_ic_camera.png`, `lock_ic_music.png`.
