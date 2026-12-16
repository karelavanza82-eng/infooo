# v56
1. Logo Spotify/TikTok di lockscreen (Liquid Glass): sekarang putih seperti ikon kamera/senter (bukan hitam). Isi logo putih 92%, bayangan dan bevel gelap dilunakkan.
2. Hiosly <-> iScreen (ui/widgets/IScreenWidgetLibrary.kt):
   - widget iScreen yang terpasang di HP otomatis dikumpulkan ke riwayat saat galeri widget dibuka (riwayat tetap ada walau iScreen dihapus)
   - grup iScreen tampil paling atas di galeri widget
   - tombol "Ubah" di detail galeri widget: ubah nama, info developer, logo (untuk SEMUA aplikasi, termasuk Spotify/TikTok), saklar "Anggap sebagai iScreen" kalau paket tidak terdeteksi otomatis, tombol Reset
   Deteksi iScreen: nama paket/label mengandung "iscreen"/"xmzerone". Belum di-build.
