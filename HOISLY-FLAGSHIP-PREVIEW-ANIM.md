# Flagship Glide = animasi dari preview (1001340387.mp4)

Hanya gaya **Flagship Glide** (buka dan tutup) yang diganti. Hoisly Signature dan Dynamic Island tidak disentuh.

## Yang berubah
- `ui/home/AppMotionStyles.kt`: gambar Flagship ditulis ulang. Ikon langsung membesar jadi jendela
  (posisi, lebar, tinggi, radius sudut = garis lurus dari ikon ke layar). Tanpa miring/perspektif.
- Kehalusan datang dari easing waktu berupa pegas teredam kritis (`SpringEasing`): keluar dari ikon cepat,
  mendarat lembut, TIDAK PERNAH melewati batas (tanpa overshoot, selalu naik satu arah), jadi tidak goyang. Buka 520 ms, tutup 460 ms (slider kecepatan tetap berlaku).
- **Buka = animasi + logo saja.** Kartu warna ikon + logo di tengah, gambar tersimpan app tidak dipakai saat buka.
  App baru distart setelah kartu penuh (`appSurfaceNearFull`, sudah begitu sebelumnya), jadi animasi tidak pernah
  berebut dengan proses start app. Kartu logo tetap tampil selama app loading, lalu overlay memudar ke app asli.
- Tutup tetap memakai gambar app asli (kalau ada) yang menyusut ke ikon.
- Kartu mulai agak transparan (home blur terlihat tembus), solid sekitar setengah jalan.
- Layar belakang (home) beranimasi seperti animasi Hoisly lain: mengecil sebesar `Motion.APP_HOME_SHRINK` (7,5%) dan
  blur penuh di 65% gerakan, keduanya mengikuti progres (menutup = kebalikannya).
- `test/.../FlagshipMotionTest.kt` disesuaikan.

Build/test: TIDAK dijalankan di sini (tidak ada Gradle/jaringan). Build lewat GitHub Actions (release saja, versi 2.2.1) dan tes di HP.
