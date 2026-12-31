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

## Permintaan lanjutan 5 (31-12-2026, source: Hoisly-gabungan-v16.zip)
11. Blur Control Center tanpa jeda, tanpa pop-up/notif berbagi layar (pembanding: Mega Control Center).
12. Setiap balasan: perbarui point.md, bisa diunduh, kirim sebelum limit chat habis.

## Analisa
- Pop-up "Hentikan berbagi layar?" berasal dari chip sistem, ada selama sesi MediaProjection hidup. Aplikasi tidak bisa menyembunyikannya.
- Cara Mega Control Center belum diverifikasi (APK-nya belum dicek).

## Sudah dikerjakan
- CcProjection.kt: KEEP_SESSION = false. Blur CC memakai takeScreenshot aksesibilitas (tanpa dialog, chip, notif).
- Perekam layar (ScreenRecorder.kt) tidak diubah.

## Status
- BELUM di-build/tes. Perlu dicek di HP: jeda saat CC dibuka, pop-up hilang.
- Balikkan ke cara lama: KEEP_SESSION = true.

## Lanjutan 6 (31-12-2026)
13. User: screenshot tidak live dan delay; mau real-time tanpa jeda.

## Sudah dikerjakan (v18)
- ShadeService.applyBlur: blur jendela Android (FLAG_BLUR_BEHIND) diaktifkan. Live, tanpa MediaProjection, tanpa pop-up.
- CcOneShot.begin: tidak mengambil screenshot kalau blur sistem tersedia.
- Fallback: HP tanpa blur jendela tetap pakai screenshot (tidak live).

## Belum dites / cek di HP
- Belum di-build. Opsi Developer "Izinkan blur tingkat jendela" harus aktif; hemat baterai mematikan blur.
- Toggle mode tanpa jeda di Setelan CC harus ON.
- Kemungkinan efek kaca cair pada tombol berkurang karena tidak ada gambar latar.
- Alternatif jika HP tidak mendukung: KEEP_SESSION = true (MediaProjection; chip berbagi layar tampil).

## Lanjutan 7 (31-12-2026)
14. HP user tidak mendukung blur jendela; kirim decompile Mega Glass Control Center v1.2.6 sebagai pembanding.

## Temuan dari bytecode Mega
- Izin PROJECT_MEDIA diberikan via Shizuku (appops), jadi tanpa dialog.
- Tiap dibuka: sesi MediaProjection -> ambil SATU frame -> langsung stop. Latar yang terlihat = gambar diam.

## Sudah dikerjakan (v19)
- CcProjection.oneShot/shootOnce: pola yang sama; CcOneShot.shoot memanggilnya lebih dulu.
- Izin disiapkan diam-diam di ensure(). Tanpa Shizuku: fallback screenshot aksesibilitas.
- Dilewati saat perekam layar Hoisly merekam.

## Cek di HP (BELUM di-build/tes)
- Shizuku aktif, "Mode tanpa jeda" ON.
- CC tidak ikut tertutup / terfoto saat activity izin transparan muncul.
- Ikon berbagi layar mungkin berkedip sebentar. Rekam/cast dari aplikasi lain bisa terhenti saat CC dibuka.

## Lanjutan 8 (31-12-2026)
15. Yang dibutuhkan: swipe CC di atas TikTok dll, latar = isi asli di belakang (boleh diam), tanpa screenshot aksesibilitas/kedip.

## Sudah dikerjakan (v20)
- CcOneShot.shoot: fallback takeScreenshot aksesibilitas dihapus. Sumber latar hanya MediaProjection sekali jepret (v19); gagal = wallpaper.
- Wajib: Shizuku aktif & "Mode tanpa jeda" ON. Belum di-build/tes.
- ShadeBackdrop.schedulePrefetch (foto aksesibilitas berkala) dimatikan.

## Lanjutan 9 (31-12-2026)
16. User: source katanya berantakan, minta dirapikan.

## Sudah dikerjakan (v21)
- CcProjection ditulis ulang hanya untuk sekali jepret; kode sesi permanen (KEEP_SESSION, pratinjau, pantau perekam) dibuang.
- CcOneShot: cache/prewarm dibuang. ShadeService/ShadeBackdrop: prefetch aksesibilitas & sisa `if (true) return` dibuang.
- Belum dirapikan: bagian lain proyek, termasuk mesin screenshot lama lain di ShadeBackdrop.
- Belum di-build/tes. Catatan "KEEP_SESSION = true" di poin lama sudah tidak berlaku.

## Lanjutan 10 (31-12-2026)
17. Screenshot Bilah Status > Kunci rotasi (Mode normal) jadi default pengguna baru.

## Sudah dikerjakan (v22)
- StatusBarPreferences.kt: kunci rotasi aktif (sudah default), ukuran 105%, geser samping -7dp, vertikal 0dp.
- Mode iOS Duo tidak diubah. Pengguna lama yang sudah menyimpan nilai tidak terpengaruh. Belum di-build/tes.

## Lanjutan 11 (31-12-2026)
18. Galeri & Catatan dobel: ikon slot di halaman 1 harus satu-satunya, jangan muncul lagi di halaman samping.

## Sudah dikerjakan (v23)
- HomeSlots.kt: tambah com.gallery20 (AI Gallery Tecno/Infinix), Google Photos, com.transsion.notebook (nama paket catatan belum diverifikasi).
- Galeri & Catatan bawaan HP diutamakan; semua aplikasi galeri/catatan yang dikenal tidak ditaruh lagi di halaman 2 (tetap ada di Pustaka Aplikasi, perlu dicek).
- Hanya untuk install baru / hapus data. Belum di-build/tes.
