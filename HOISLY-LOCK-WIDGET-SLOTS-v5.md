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

## Update v8: widget real-time, efek tekan tile, tombol lapisan tetap
SUDAH
- Semua widget di galeri memakai data nyata: Battery, Digital Clock, Next Alarm (tiap menit), Temperature, Weather Condition, Precipitation (peluang hujan jam ini), UV Index, Air Quality (US AQI), Sunrise/Sunset (hitung lokal dari lokasi), Moon (fase, iluminasi, hari ke bulan purnama/baru; dihitung lokal), Calendar (acara berikutnya), World Clock (TOK, LON, NYC + selisih jam), Activity.
- Cuaca/UV/AQI memakai Open-Meteo, diperbarui tiap 10-20 menit selama widget cuaca ada di slot. Data hanya dibaca untuk widget yang sedang terpasang.
- Efek tekan seperti video: tile membesar dengan pantulan pegas, kaca jadi lensa lebih terang yang mengikuti jari, lalu kembali. Dipakai di menu lapisan, tombol lapisan, pilihan ukuran slot, galeri widget, tombol Tutup/Kosongkan/Hapus slot.
- Tile Depth Effect saat tahan jam DIHAPUS. Status proses/gagal Depth Effect kini tampil di baris Depth Effect pada menu lapisan.
- Tombol lapisan selalu di posisi tetap (300dp dari bawah layar), sama saat belum/sudah ada widget.
BELUM
- HomeKit, HomeKit Lights, dan Reminders DIHAPUS dari galeri: tidak ada sumber data di Android, jadi tidak bisa real-time.
- Activity hanya perkiraan dari sensor langkah: kkal = langkah x 0,04, menit = langkah / 110, jam berdiri = jumlah jam yang ada langkahnya. Butuh izin aktivitas fisik. Angka resmi seperti Apple Watch tidak tersedia.
- Cuaca/UV/AQI/Sunrise butuh lokasi atau kota di setelan cuaca; tanpa itu tampil "--". Calendar butuh izin kalender.
- Moonrise (jam terbit bulan) tidak ada; diganti iluminasi dan hari ke fase berikutnya.
- Efek tekan belum dipasang di tile edit jam dan tile warna (slider dan swatch), hanya di tile slot/widget/menu.
- Belum di-build dan belum dites di perangkat.
