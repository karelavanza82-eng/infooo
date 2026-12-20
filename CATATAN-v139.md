# v139 - scroll notif, tanggal tetap, Smith dari nol, riasan jam
Belum dikompilasi / dites di HP (tidak ada Gradle/Android di sini). Kalau build error, kirim baris errornya.

## Sudah dikerjakan
1. Scroll notifikasi di layar kunci dan Notification Center: daftar notif hanya boleh naik sampai tepat di bawah jam (LockScreenRoot.kt dan NotificationCenter.kt, `feedGrowPx` dibatasi `clockBounds.bottom`). Kartu yang lewat batas itu mengecil dan memudar "masuk ke dalam" (efek yang sudah ada di LockFeed), tidak lagi menimpa jam.
2. Tanggal dan jam tidak lagi terbang / memudar / mengecil saat notif dibuka; tetap di tempat (layar kunci dan Notification Center). Header "Notification Center" tetap seperti sebelumnya.
3. Widget Smith baru mulai KOSONG (tanpa cincin, tanpa teks, tanpa emoji). Elemen cincin/bar dipindah jadi "＋ Data bulat / ＋ Data bar" (opsional).
4. Emoji bawaan dihapus: palet emoji di Smith (teks dan tanggal), tombol "＋ Emoji", contoh tanggal berisi emoji, dan emoji default 🏡 🐱 di widget Reference. Emoji diketik sendiri oleh user.
5. Stiker lucu digambar lewat kode (bukan emoji, bukan bitmap), 15 buah: Hati, Bintang, Bunga, Awan, Pita, Bulan, Kilau, Kupu-kupu, Cakar, Mahkota, Petir, Tetes, Kalung, Kacamata, Kuping kucing. Ukuran, warna, transparansi, putaran dan posisi bisa diatur. Dipakai di widget Smith dan riasan jam.
6. Riasan jam: Pengaturan > Lock Screen > Smith > "Rias jam layar kunci". Stiker ditaruh di atas jam (kalung di bawah, kuping kucing di atas, dll), tampil di layar kunci dan Notification Center. Bentuk jam tidak berubah.
7. Widget "riasan jam" disembunyikan dari galeri slot widget.

## Belum dikerjakan
- Pack icon baru hanya mencakup 22 app umum (telepon, kontak, pesan, kamera, galeri, jam, kalender, kalkulator, pengaturan, email, catatan, musik, peta, browser, WhatsApp, Instagram, YouTube, Telegram, TikTok, Play Store, file, cuaca). App lain tetap memakai icon aslinya.
- Peringkasan menu baru di Lock Screen dan Smith; bagian Hoisly lain (Dynamic Island, Control Center, Home, dll) belum.
- Editor widget Smith masih di Pengaturan, belum langsung di layar kunci.
- Belum ada stiker tambahan (hewan, makanan) dan bentuk jam yang bisa diedit.

## Pack icon Cute (cewek) dan Cool (cowok)
- Pengaturan > Icon > Icon pack > bagian "LUCU & KEREN". Digambar lewat kode (CuteIconPack.kt), tanpa file PNG.
- Cute: tile pastel + kilau kecil di pojok. Cool: tile gelap/tegas + garis tepi tipis.
- Dikenali lewat nama package; kalau HP (mis. Tecno HiOS) memakai package berbeda, tambahkan di `glyphByPackage`.

## Menu Lock Screen
Dirombak jadi 4 kelompok: Utama (aktif, AOD, preview, izin), Tampilan (Smith), Wallpaper (khusus + pasang ke Home/Lock), Keamanan (PIN). Teks panjang dipersingkat.

## File yang berubah
LockScreenRoot.kt, NotificationCenter.kt, SmithWidgetView.kt, SmithStore.kt, LockWidgetStock.kt, SmithSettingsScreen.kt, ReferenceWidgets.kt, LockScreenSettingsScreen.kt, CuteIconPack.kt (baru), IconLoader.kt, IconStyle.kt, IconSettingsScreen.kt, IconPackPicker.kt

## Tambahan
- Riasan jam sekarang jalan di semua gaya jam di layar kunci (kaca/silver, Hoisly 2 bertumpuk, Hoisly 3, minimal).
- Gambar PNG transparan tidak lagi dipotong (mode Polos = Fit), jadi stiker sendiri tetap tanpa latar.
