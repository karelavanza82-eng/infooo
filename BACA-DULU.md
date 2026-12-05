# Patch Hoisly Keyboard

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
