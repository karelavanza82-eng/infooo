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
