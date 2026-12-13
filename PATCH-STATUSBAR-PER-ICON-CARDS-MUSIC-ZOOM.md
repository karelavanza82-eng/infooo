# Patch: status bar per-ikon + kartu lipat, widget Otomatis = Frosted, zoom tile musik

BELUM di-compile (tidak ada Gradle/Android SDK di lingkungan ini) - jalankan build normal.

## Status bar
- Lokasi, Bluetooth, Alarm, Headphone, VPN + titik aktivitas SEKARANG DI KIRI di Mode normal (setelah jam/lonceng), urutan: lokasi, Bluetooth, alarm, headphone, VPN.
- Kanan (normal & Duo) hanya: baterai, sinyal, Wi-Fi (+ label 5G/4G & ikon pesawat yang menempel ke sinyal). Jam: kiri di normal, kanan di Duo.
- Setiap ikon punya setelan sendiri, terpisah Mode normal / Mode iOS Duo: Ukuran, Geser samping, Geser vertikal (key baru sb_ex_* / sb_ey_*; ukuran lama sb_es_* tetap).
- Layar pengaturan: semua grup jadi kartu lipat bergaya "Traktir kopi" (ketuk panah untuk buka/tutup). Saklar on/off tiap ikon ada di header kartunya. Di bawah saklar Mode iOS Duo ada "Pengaturan iOS Duo" (lipat). Jam: satu kartu, sub "Mode normal" / "Mode iOS Duo".
- Di Duo, ukuran baterai & sinyal sekarang bisa diatur sendiri-sendiri (dulu dikunci 100%).

## Widget
- Gaya "Otomatis" kini memakai Frosted (blur biasa) bukan Liquid. "Liquid Glass" tidak berubah.

## Control Center
- Tile musik persegi di halaman depan (IosMediaCompact) kini bisa ditahan -> zoom ke tile musik BESAR (cover, judul, seek, kontrol, volume).
- Halaman musik besar (ikon not di rail) DIHAPUS; rail sekarang 3 halaman: favorit, konektivitas, pengaturan.

## File
StatusBarPreferences.kt, StatusBarView.kt, StatusBarSettingsScreen.kt, WidgetFrame.kt, Glass.kt, TileZoom.kt, MusicPageUi.kt, ShadePanel.kt, StatusBarPreferencesTest.kt
