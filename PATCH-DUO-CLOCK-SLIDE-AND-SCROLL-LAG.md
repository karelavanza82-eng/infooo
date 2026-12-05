# Patch: jam ikut tersedot ke kanan di mode iOS Duo + fix scroll berat

BELUM di-compile (tidak ada Gradle/Android SDK di lingkungan ini) — jalankan build normal.

## 1. Mode Duo: jam pindah ke samping ring
- Saat animasi normal -> Duo, jam "disedot" dari ujung kiri ke kanan sampai menempel di kiri grup ring
  (ring + indikator VPN/BT/ALM + label 4G/5G + pesawat). Dilepas -> jam meluncur balik ke kiri.
- Di Duo ujung kiri kosong total, tanpa ikon.
- Gerakan jam memakai kurva yang sama dengan morph ring (tahap 2), jadi serempak.
- Jam (+ bulan DND / lonceng silent) tetap pakai set kustomisasi jam sendiri: ukuran, posisi vertikal.
  Jarak samping jam hanya dipakai di mode normal; di Duo posisi X ditentukan oleh grup ring.
  Jarak jam ke ring = StatusBarView.Metrics.CLOCK_DUO_GAP (6 dp, ikut ukuran jam).

## 2. Scroll patah-patah
Penyebab (di overlay status bar, jalan terus di atas semua app):
- `font()` memuat font resource (ResourcesCompat.getFont) di setiap frame onDraw, plus Typeface.create
  dan Color.parseColor tiap frame -> kerja berat di main thread. Sekarang di-cache sekali.
- BackdropSampler (deteksi ikon hitam/putih) menyalin SELURUH layar ke ARGB_8888 tiap sampling.
  Sekarang di-crop ke strip status bar dulu, sampling lebih jarang (poll 1,5s -> 2,5s, min interval 0,4s -> 0,9s),
  piksel di-sample lebih jarang, thread sampler prioritas rendah.

## File
StatusBarView.kt, BackdropSampler.kt, StatusBarOverlay.kt
