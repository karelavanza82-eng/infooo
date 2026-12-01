# Control Center: strip ketuk + setting disederhanakan

## Penyebab bug lama
- Area swipe di tepi atas menelan sentuhan aplikasi, dan geseran dari status bar tetap diterima SystemUI sehingga shade bawaan HP ikut terbuka (tampilan dobel).
- Layar setting memakai komponen Material mentah dan menyimpan nilai setiap piksel geseran slider.

## Sekarang
- **Tidak ada swipe sama sekali.** Jendela penangkap swipe dihapus.
- **Strip ketuk**: garis tipis (92dp x 2.5dp) tepat di bawah ikon status bar sisi kanan, kotak sentuh 112x28dp. Ketuk = buka Control Center. Portrait: buka panel penuh. Landscape: langsung stage 2 (Control Center).
- **Transparansi strip 0-100%**. 0% = tidak terlihat tapi tetap bisa diketuk. Strip disembunyikan saat panel terbuka atau HP terkunci.
- **Setting yang tersisa** (Pengaturan Hoisly > Control Center): Transparansi strip, Ukuran panel, Geser horizontal, Geser vertikal, Reset.
- **Dihapus**: gaya animasi iOS/HyperOS, mode latar blur/transparan, intensitas blur, kegelapan latar, semua setting swipe. Tampilan memakai nilai bawaan tetap.
- `ControlCenterPreferences`: field lama dihapus dari penyimpanan; nilai tersimpan lama diabaikan.

## Belum diverifikasi
Belum bisa build di sini (tidak ada akses Gradle). Jalankan GitHub Actions lalu uji di HiOS, portrait dan landscape.

## Update 2
- Setting baru **Panjang strip** (40-200 dp, bawaan 92). Kotak ketuk selalu 24dp lebih lebar dari garisnya.

## Update 3-4: ketuk strip + status bar landscape + halaman Konektivitas
- **Control Center dibuka dengan KETUK strip**, di portrait maupun landscape (landscape langsung ke Control Center, bukan hanya status bar).
- **Landscape / game**: swipe ke bawah di strip memunculkan status bar Hoisly dan menetap. Ketuk strip saat status bar tampil = status bar hilang. Ketuk lagi = buka Control Center. Swipe di portrait diabaikan.
- **Halaman Konektivitas (ikon antena) di landscape**: dulu 8 pil bertumpuk satu kolom dengan ukuran `u` yang membesar mengikuti lebar layar, jadi terpotong dan tidak bisa di-scroll. Sekarang berupa grid 2-4 kolom yang dihitung dari tinggi layar sehingga semua pil terlihat tanpa scroll, dengan margin kiri untuk kamera dan margin kanan untuk rail halaman.
- **Halaman setting di dalam panel (ikon gerigi, landscape)**: dua kolom dan ukuran tetap, tanpa scroll.
