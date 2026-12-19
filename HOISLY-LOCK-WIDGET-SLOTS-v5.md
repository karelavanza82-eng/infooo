# HOISLY lockscreen: slot widget terpisah dari galeri widget (v5)

SUDAH
- Lockscreen polos: tanpa widget terpasang, tidak ada kotak/slot sama sekali (juga di luar mode edit).
- Mode edit (tekan 2x garis bawah): muncul ikon lapisan di kiri, di atas area widget.
- Ikon lapisan membuka 2 menu: "Depth Effect" (on/off, centang saat aktif) dan "Slot Widget".
- "Slot Widget" membuka tile ukuran: bulat = 1 area, kotak = 2 area (maks. total 4 area). Memilih ukuran hanya membuat slot KOSONG di bawah notifikasi.
- Slot kosong tampil sebagai kotak/bulatan tebal + tanda plus hanya saat mode edit.
- Ketuk slot (mode edit) membuka galeri widget (halaman terpisah dari penambahan slot). Slot bulat hanya menampilkan widget bulat, slot kotak hanya widget teks.
- Tiap widget muncul SATU kali di galeri. Gambar 0%/50%/100% bukan pilihan terpisah, melainkan perjalanan satu widget.
- Widget baterai: ikon ponsel (bukan jam), cincin lebih tebal, mengikuti baterai ponsel asli (0%, 50%, 100%, petir saat mengisi).
- Menu slot: Kosongkan, Hapus slot, Tutup.
- Data asli: Battery, Digital Clock, Next Alarm.
- Tes unit logika slot: LockWidgetSlotsTest.

BELUM
- Widget lain (Activity, Temperature, Air Quality, Precipitation, Calendar, Weather, UV, Sunrise/Sunset, Moon, World Clock, HomeKit, Reminders) masih contoh tampilan tetap; belum membaca data asli.
- Geser/urut ulang slot belum ada.
- Build Gradle belum dijalankan di sini (tidak ada akses jaringan); mohon build di GitHub.
- Posisi tombol lapisan perlu dicek di perangkat (letaknya dihitung dari baris slot, atau dari bawah layar bila belum ada slot).

## Update: semua tile editor lockscreen = kaca blur Hoisly (gaya foto menu Home)
SUDAH
- Satu gaya tile untuk seluruh editor lockscreen: panel kaca Hoisly versi blur (Frosted, blur wallpaper) berpojok bulat, teks putih, baris dengan ikon putih di kiri.
- Dipakai di: menu ikon lapisan (Depth Effect, Slot Widget), tile ukuran slot, galeri widget, tile Depth Effect, tile edit jam (font, ketebalan, warna), tile warna tanggal/widget/shortcut.
- Mode Liquid + blur penuh + sorot tepi (Android 12 otomatis kembali ke Frosted). Gaya diatur di LockGlassStyle dan Modifier.lockTile (LockScreenEditor.kt).
BELUM
- Tombol pil "Wallpaper" / "Selesai" dan bulatan tombol lapisan masih pakai kaca tombol Hoisly yang lama.
- Belum dilihat di perangkat: tingkat blur dan terang tile perlu dicek di beberapa wallpaper.
