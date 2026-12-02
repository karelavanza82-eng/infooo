# Strip di landscape (game) tidak ganggu lagi (v9)
Belum diverifikasi build (tidak ada Android SDK di sini). Jalankan: ./gradlew assembleDebug testDebugUnitTest

Berlaku saat landscape + "sembunyikan status bar di landscape" aktif:
- Strip Recents (kiri) dilepas total (GONE) sampai status bar di-reveal, jadi tidak makan sentuhan sama sekali.
- Strip Control Center (kanan) mengecil jadi 10dp di tepi paling atas (sebelumnya kotak 28dp di atas HUD game).
- Hanya swipe turun panjang (>=36dp) yang membuka reveal; tap tidak melakukan apa-apa.
- Reveal otomatis kedaluwarsa setelah 3,5 detik tanpa dipakai, jadi sentuhan nyasar nanti tidak bisa buka panel.
- Portrait tidak berubah.

## Opsi baru: matikan strip saat landscape
Settings > Control Center > "Strip di landscape" (di bawah strip recent, di atas ukuran panel).
Aktif = strip Control Center dan strip recent GONE total saat landscape (tidak ada sentuhan yang tertahan).
Pref: `stripsOffInLandscape` (key `strips_off_landscape`), default mati.
