# v45: buka aplikasi bareng animasi Hoisly, tanpa screenshot aplikasi

- Kartu buka sekarang SELALU kartu Hoisly polos (warna + icon). Gambar/screenshot terakhir aplikasi tidak dipakai lagi
  saat buka, jadi aplikasi yang sudah di Recents tidak lagi terlihat "sudah terbuka" sebelum benar-benar tampil.
  (Gambar untuk animasi TUTUP ke Island tetap sama.)
- LIVE OPEN dinyalakan (`LaunchFx.enabled = true`): aplikasi distart di frame yang sama dengan kartu bergerak
  (`CARD_HEAD_START_MS = 0`), jadi loading aplikasi jalan SAAT animasi Hoisly, tidak menunggu animasi selesai.
  Animasi Hoisly tetap sama; overlay hilang setelah kartu penuh DAN aplikasi sudah di depan.
  Tanpa layanan aksesibilitas aktif, otomatis memakai jalur lama.
- Service aksesibilitas tidak lagi menyimpan gambar per-aplikasi untuk animasi buka (hemat memori/CPU).
Belum di-build; build lewat GitHub Actions lalu tes di HP.
