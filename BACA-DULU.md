# Patch Hoisly Gabungan (Keyboard + Lock Screen + Strip Landscape)

Salin isi folder ini ke root proyek (timpa file yang sama). Belum di-build / diuji di HP: cek compile dulu.

## A. Strip landscape (ShadeService.kt)
Pengaturan: "Nonaktifkan strip di landscape" (Control Center > tampilan).
- OFF: di landscape, 1x swipe turun di area strip kanan atas memunculkan status bar Hoisly. Setelah itu cukup TAP strip untuk buka Control Center. Kalau tidak di-tap, status bar otomatis hilang lagi setelah 6 detik.
- ON: tidak ada strip sama sekali di landscape (Control Center dan Recent Apps), tidak ada swipe, tidak ada area sentuh. Aman untuk game.
Bug yang diperbaiki:
1. Strip dibuat tidak bisa disentuh sebelum status bar muncul, padahal status bar baru muncul kalau strip di-swipe. Jadi mode OFF tidak pernah bisa jalan. Sekarang area swipe tetap bisa disentuh (tak terlihat).
2. Logika "gated" salah membaca pengaturan ON sebagai mode swipe-dulu. Sekarang ON = benar-benar mati.
3. Update flag sentuh hanya dilakukan kalau berubah (tidak spam updateViewLayout).

## A2. Strip bisa ditaruh di mana saja (ShadeService.kt, ControlCenterPreferences.kt, ControlCenterAppearanceSettingsScreen.kt)
- Pengaturan > Strip & Recent Apps > "Posisi bebas" (untuk strip Control Center dan strip Recent Apps, terpisah).
- Cara cepat: TAHAN strip sekitar setengah detik sampai bergetar dan menebal, lalu geser ke mana saja dan lepas. Posisi tersimpan otomatis.
- Cara presisi: slider posisi mendatar dan tegak (0-100% layar).
- Tap, swipe, dan ketuk dua kali tetap berfungsi seperti biasa. Posisi dipakai di portrait dan landscape (berbasis persen layar).
- Di landscape mode swipe-dulu, strip yang belum muncul tidak bisa dipindah (supaya tidak kegeser saat ngegame).

## A3. Diagnosa font sistem (FontDiagnostic.kt + layar Strip & Recent Apps)
Tombol "Salin laporan diagnosa font" (butuh Shizuku): membaca info font/emoji HP (read-only) dan menyalin ke clipboard. Dipakai untuk menyiapkan emoji sistem tanpa zFont. Cara: pasang emoji iOS lewat zFont dulu, jalankan diagnosa, tempel hasilnya ke chat.

## B. Lockscreen muncul sendiri saat ngegame (ScreenStateController.kt)
Saat layanan Aksesibilitas Hoisly tersambung ulang (sering terjadi di game karena RAM), kode memanggil showIfNeeded tanpa cek keyguard, jadi lockscreen Hoisly menimpa game. Sekarang jalur itu memakai requireLocked = true: hanya tampil kalau HP memang sedang terkunci. Jalur SCREEN_ON biasa tidak diubah.

## C. Menu Lock Screen (LockScreenSettingsScreen.kt + AndroidManifest.xml)
- Tombol "Preview Lock Screen".
- Baris "Izin tampil di atas aplikasi lain" (izin SYSTEM_ALERT_WINDOW ditambah di manifest) supaya Android tidak memblokir lockscreen dari background.
- Teks "Status terakhir" untuk melihat kenapa lockscreen gagal muncul.
- Kalau lockscreen belum muncul: aktifkan izin di atas, pastikan layanan Aksesibilitas Hoisly menyala.

## D. Keyboard (patch sebelumnya, tidak berubah)

Salin isi folder ini ke root proyek (timpa file yang sama).

## Yang sudah diubah
- Label keyboard di pengaturan "Keyboard virtual" jadi **Indonesia (Indonesia)**, bukan English (US).
- Subtype hanya Indonesia (id_ID). Bahasa lain tetap bisa dipakai lewat tombol globe di keyboard.
- Bahasa awal keyboard default ke Indonesia.
- Setelah install, kalau label lama masih muncul: matikan lalu aktifkan lagi keyboard Hiosly di Keyboard virtual.

## Emoji keyboard: 3 pilihan (Pengaturan keyboard Hiosly > "Emoji di keyboard")
1. **Bawaan Hiosly** (default): font di `keyboard/src/main/assets/fonts/HoislyEmoji.ttf` (Noto Color Emoji,
   open-source). Otomatis untuk semua pengguna, tanpa unduh dan tanpa setup.
2. **Emoji sistem HP**: keyboard memakai emoji yang dipakai HP. Kalau pengguna sendiri sudah memasang font
   emoji di sistem HP-nya (mis. lewat zFont), emoji itu yang tampil di keyboard.
3. **Font dari file saya**: tombol "Pilih file font emoji" untuk memilih file .ttf dari penyimpanan.
   File disalin ke penyimpanan privat aplikasi dan hanya disimpan kalau Android bisa menggambarnya.
   Aplikasi tidak membawa atau mengunduh font ini; pengguna yang memilih sendiri filenya.

Catatan:
- Semua ini hanya mengubah tampilan emoji DI DALAM keyboard. Yang terkirim ke aplikasi tetap emoji biasa.
- Format font untuk pilihan 3: berwarna CBDT/CBLC atau COLR (bukan sbix), maksimal 80 MB.
- Kalau font gagal digambar, otomatis kembali ke emoji bawaan HP, tidak pernah kosong.
- APK bertambah sekitar 27 MB (font bawaan tidak dikompres).
- File lama `packs/fonts/HoislyEmoji.ttf` tidak lagi dipakai app, boleh dihapus.
- Belum di-build / diuji di HP. Cek compile dulu setelah menimpa file.

## Suara ketik / hapus
Suara ada di `app/src/main/res/raw/kb_key_click.wav`, `kb_key_delete.wav`, `kb_key_return.wav`
(juga salinannya di `keyboard/src/main/assets/sounds/`). Untuk menggantinya, timpa tiga file itu
dengan suara baru (WAV, sebaiknya mono 44.1 kHz, di bawah 100 ms).
