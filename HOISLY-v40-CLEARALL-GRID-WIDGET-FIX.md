# Hoisly v40 patch
## Clear all mematikan aksesibilitas
- Clear all / swipe kartu di switcher TIDAK lagi menutup task Hoisly sendiri, Shizuku, dan app lain yang layanan aksesibilitasnya aktif (RecentTasks.protectedPackages). Menutup task Hoisly ikut membunuh proses layanan.
- Sebelum dan sesudah Clear all: A11yKeeper.restoreSoon() menulis layanan kembali lewat Shizuku (sekarang + 1,5 dtk + 4 dtk, proses terpisah yang selamat walau proses Hoisly mati). Watchdog 3 dtk tetap jalan.
- Syarat: Shizuku aktif, "Paksa tetap aktif" ON (default).
## Grid: jarak baris 15 vs 16
- Dulu 15 = saklar mode iOS (sel kotak, ~lebar kolom), 16 = rumus lain (ikon+teks+16) -> loncat besar. Sekarang satu skala kontinu: tinggi baris = tinggi iOS + (angka - 15) dp. 16 = tepat 1 dp lebih besar dari 15. Hanya bertambah otomatis kalau ikon+teks akan bertumpuk.
## Widget video / gambar banyak
- Video hanya punya player saat kartunya benar-benar tampil di layar & Home di depan; di luar itu decoder dibebaskan (poster foto tetap tampil).
- Maksimal 2 video decode bersamaan (batas decoder hardware HP); sisanya poster sampai ada slot.
- Cache foto 16 MB (~3 foto) -> 32..96 MB, dan foto didecode sebagai hardware bitmap (tanpa upload saat frame pertama).
Belum di-compile (tanpa jaringan): jalankan GitHub Actions dulu.
