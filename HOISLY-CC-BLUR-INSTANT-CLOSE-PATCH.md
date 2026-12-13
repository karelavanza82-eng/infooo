# Hoisly Control Center — blur dari Hoisly sendiri + tutup instan (v5)

Versi app tetap 2.2.1. Hanya Control Center (+ halaman notifikasi di dalam panel yang sama) yang diubah.

## Blur tidak lagi bergantung ke Opsi Pengembang / Hemat Baterai
- ShadePanel selalu menggambar blur sendiri: gambar layar di belakang (app / Home) + RenderEffect (minSdk 31, selalu ada).
  Tidak ada lagi cabang `blurEnabled` / `isCrossWindowBlurEnabled` untuk shade.
- Jendela shade tidak pernah meminta `blurBehindRadius` ke sistem (selalu 0).
- Slider "Kekuatan blur" 0-100% sekarang memetakan blur nyata 0-72 dp (sebelumnya hanya menggelapkan sedikit).
  0% = jernih penuh (app asli terlihat), 100% = frost sangat kuat. "Gelapkan latar" tetap terpisah.
- Pengaturan > Strip & Recent Apps: kotak "Perbaiki / matikan blur jendela" diganti keterangan bahwa blur dari Hoisly.

## Real-time
- Android 14+: backdrop diperbarui terus selama CC terbuka (screenshot satu jendela app, shade tidak ikut terambil),
  gambar baru ditumpuk di atas gambar lama sehingga blur tidak berkedip. Android 12-13: satu gambar tepat sebelum buka.
- Resolusi gambar backdrop naik (1/8 -> 1/4) supaya blur kecil tidak terlihat pecah.
- Gambar tersimpan terakhir dari app dipakai langsung sebagai pengganti sampai capture pertama masuk.
- Sumber kaca tile ikut diperbarui (dibatasi 1x per 0,7 dtk).

## Tutup instan, tanpa overlay transparan sisa
- Tutup normal ~0,2 dtk (spring critically-damped, tanpa pantulan/ekor). closeNow() tetap instan untuk layar mati dan buka sistem shade.
- Begitu penutupan dimulai, jendela shade langsung NOT_TOUCHABLE: sentuhan langsung tembus ke app,
  jadi swipe berikutnya tidak menangkap panel setengah-terbuka dan tidak memunculkan CC lagi.

Build belum diverifikasi di sini (tanpa akses Gradle/jaringan): jalankan GitHub Actions dulu.

## v7 — perbaikan latar masih tajam
- Bug di fade-in backdrop: animasi muncul ikut restart tiap gambar baru masuk (tiap ~0,35 dtk), sehingga alpha backdrop
  tersangkut setengah transparan dan app asli yang tajam tembus. Fade-in sekarang efek tersendiri (sekali saja).

## v8 — area swipe hilang-hilangan
- Tutup instan memakai closeNow(); bila tarikan pendek dilepas saat expansion belum berubah, tidak ada event yang
  menampilkan strip swipe lagi. Sekarang setiap penutupan (dan setShadeShown) memanggil updateHandle() sehingga
  strip/area swipe selalu kembali.

## v9 — gabungan
- Animasi tutup kembali normal 0,2 dtk; jendela langsung tembus sentuhan saat penutupan dimulai; area swipe selalu kembali (updateHandle); fix blur v7 ikut.
