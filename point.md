# Point Diskusi Hoisly (lanjutkan dari sini)
Source: hoisly-2_4_1-gabung.zip (launcher Android, Kotlin/Compose). Bahasa: Indonesia.

## Permintaan (31-12-2026)
1. Layout default saat pertama install PERSIS foto referensi home screen.
2. Grid 4x6, Samping 15dp, Jarak status bar 27dp, Jarak antar baris 18dp, ukuran semua ikon 86%.
3. Ikon + nama sama persis, WAJIB tampil walau HP tidak punya aplikasinya. Tanpa badge.
4. Default Control Center: Ukuran 105%, Geser X 0dp, Geser Y 48dp, Sudut 34dp.
5. Preferensi user: catat semua poin diskusi di point.md (terutama sebelum limit token).

## Sudah dikerjakan
- data/HomeSlots.kt (baru): 15 ikon home + 4 dock tetap. Tap: app terpasang -> app sistem -> Play Store.
- AppRepository/LayoutStore: layout awal = widget Jam Digital + Matahari, ikon slot, app lain di halaman 2.
- Badge default Off. Grid margin & icon 86% di SettingsState/HomeLayoutPrefs.
- ControlCenterPreferences: default 1.05 / 0 / 48 / 34.
- Widget Matahari pakai Jakarta jika lokasi cuaca belum dipilih.

## Status
- BELUM di-build/tes (tidak ada Gradle/internet di lingkungan ini).
- Hanya berlaku untuk install baru / setelah hapus data.
- Jika ada error build, kirim lognya.

## Permintaan lanjutan (31-12-2026)
6. Setelan di 6 screenshot jadi default Hoisly untuk pengguna baru.

## Sudah dikerjakan (setelan default)
- Island (Settings.kt): lebar 107, tinggi 30, jarak atas 6, horizontal 0, notch off (kapsul), tambahan tinggi/lebar 0, sudut otomatis.
- Kartu: senter on, charging on, hanya saat dicolok on, hanya persen baterai on, progress on, kecepatan jaringan off.
- ControlCenterPreferences: CC + swipe + volume on; swipe tinggi 94, lebar 41%, jarak bawah 9; recent apps on + gaya iOS, tinggi 53, lebar 48; area swipe disembunyikan; blur 72%, gelap 10%; mode tanpa jeda off.

## Catatan
- Belum di-build/tes. Hanya berlaku untuk install baru / hapus data.
- Temuan: slider "Jarak area swipe dari bawah" ada di bagian Control Center, padahal mengatur area Recent Apps (recentsZoneBottom). Belum diubah.
- Izin (aksesibilitas, notifikasi, Shizuku) tetap harus diberikan pengguna sendiri.
- File source terbaru: hoisly-2_4_1-default-setelan.zip

## Permintaan lanjutan 2 (31-12-2026)
7. 7 screenshot (Notification Center, Ikon, Folder, Kaca & Buram) jadi default.

## Sudah dikerjakan
- Notification Center: area geser atas 24, tinggi 70, strip 12; sisanya (aktif, tembus, pegas, semua aplikasi, Normal) sudah default.
- Ikon: 86%, sudut 45%, sorotan tepi & nama on, badge Angka merah (menggantikan "tanpa badge" di poin 3), tampilan Terang.
- Folder: lebar 82% (279), tinggi 79% (281), sudut 84% (54), redup 0.
- Kaca: Cair, kecerahan 0, kilau tepi 156%, blur 100%, pembiasan 100%, tilt on, buram latar 40dp.
- Belum di-build/tes. File terbaru: hoisly-2_4_1-default-setelan-v2.zip

## Permintaan lanjutan 3 (31-12-2026)
8. 3 screenshot Bilah Status jadi default.

## Sudah dikerjakan
- StatusBarPreferences.kt: bilah status kustom aktif; jam ukuran 90%, jarak samping 32dp, vertikal 4dp (Semibold sudah default); desain sinyal Hiosly 2.
- Sudah default: paksa tetap aktif, semua ikon on, Mode Duo & Old off. Mode Duo tidak diubah.
- Desain WiFi/baterai tidak terlihat di screenshot (panel tertutup), tidak diubah.
- Belum di-build/tes. File terbaru: hoisly-2_4_1-default-setelan-v3.zip

## Permintaan lanjutan 4 (31-12-2026)
9. Setelan di 9 screenshot (Bilah Status, Hide Status Bar, Animasi, Umum, Gestur & Beranda) jadi default.
10. Saat Shizuku aktif, Hide Status Bar langsung tercentang tanpa dicentang manual; "Sembunyikan ikon sistem" langsung aktif.

## Sudah dikerjakan
- statusbar/ShizukuAutoSetup.kt (baru, dipanggil di IslandApp): sekali saja, saat Shizuku jalan & diizinkan -> hide status bar, notifikasi hanya di Dynamic Island, sembunyikan ikon sistem (+ pm grant WRITE_SECURE_SETTINGS). Dialog "Izinkan" Shizuku tetap harus ditekan pengguna.
- Bilah status: WiFi Hiosly 3, baterai Hiosly 6, jenis jaringan off, ikon kanan jarak 25dp, vertikal 4dp, ukuran 100%.
- Animasi: buka & tutup Flagship Glide, lanjutkan on, spring PIN 31%, spring NC 31%, kecepatan 89%, melar 33%.
- Umum: efek buram on, ukuran teks khusus off, jarak label ikon 3dp.
- Gestur: bawah = Cari, lainnya sesuai SS; tetap di halaman saat ini; wallpaper bergerak (keduanya) off; halaman 1; AssistiveTouch on; Hari Ini off; haptik on.

## Catatan
- Belum di-build/tes. Default berlaku untuk install baru / hapus data.
- Risiko: kalau aksesibilitas Hoisly belum aktif saat status bar disembunyikan, tidak ada status bar sama sekali sampai diaktifkan.
- File source terbaru: hoisly-2_4_1-default-setelan-v4.zip
