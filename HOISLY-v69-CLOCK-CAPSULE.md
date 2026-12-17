# v69: jam berkapsul, Wi-Fi, persentase baterai

Sudah digabung: v67 FULL + patch v68 + v69. BELUM di-compile.

- Dynamic Island OFF: jam dibungkus kapsul warna layanan (merah = rekam layar, hijau = panggilan/kamera,
  oranye = mikrofon, biru = navigasi). Titik kamera/mikrofon tidak digambar.
- Dynamic Island ON: jam biasa, titik seperti sebelumnya.
- Wi-Fi: bagian bawah (kipas) diperkecil sedikit, dua lengkungan tidak berubah.
- Baterai: angka dipusatkan berdasarkan bentuk glyph; font dan ukuran tidak berubah.
- Rekam layar & navigasi dibaca dari notifikasi (butuh akses notifikasi).

File: StatusBarView.kt, StatusBarOverlay.kt, ScreenRecorder.kt
