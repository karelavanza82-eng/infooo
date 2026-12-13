# Hoisly v34 patch: keep-alive, Control Center entrance, widget media background

## 1. Status bar / Control Center hilang setelah "Clear all"
- `A11yKeeper`: flag "paksa aktif" (default ON). `onDestroy` tidak lagi menghapus niat "service harus hidup", jadi
  pemulihan tetap jalan walau HP memanggil onDestroy sebelum membunuh proses.
- `A11yKeeper.ensure()` dipanggil dari Application.onCreate, MainActivity.onResume (Home), onServiceConnected, dan
  `A11yBootReceiver` (boot / update aplikasi).
- `A11yWatchdog` (BARU): loop shell kecil lewat Shizuku (milik user shell, bukan proses Hoisly) yang selamat dari
  force-stop. Tiap 3 detik cek `enabled_accessibility_services`; kalau Hoisly hilang, ditulis balik, lalu Android
  mengikat service lagi (status bar, CC, island, strip kembali sendiri tanpa menekan Home).
- Tanpa izin WRITE_SECURE_SETTINGS tapi Shizuku aktif: Hoisly meng-grant izinnya sendiri (`pm grant`).
- Pengaturan > Status Bar: switch "Paksa tetap aktif" (matikan = perilaku lama, watchdog berhenti).
- Syarat: Shizuku berjalan (setelah reboot Shizuku harus dihidupkan lagi, watchdog otomatis menyala kembali).

## 2. Animasi muncul Control Center (portrait)
- `ShadeController.entrance`: jam animasi sendiri (0..1, 520 ms) yang mulai di detik pertama tarikan/tap, tidak
  menunggu swipe selesai. Panel, backdrop blur, dan status row mengikuti `max(jari, entrance)`.
- `ccStagger` (PresetCanvas): tiap kontrol mulai kecil (78%) + blur 16dp lalu menajam sambil membesar, baris atas
  lebih dulu, slider paling akhir (seperti video referensi). Saat menutup, perilaku lama tetap.

## 3. Widget dengan latar foto/video
- Semua widget kecuali Photo/AlbumArt/BoldClock/Countdown(List) (yang sudah punya seni sendiri) bisa diberi latar.
- Tekan lama widget > "Latar foto / video" (pilih foto ATAU video, video loop & mute) / "Ganti" / "Hapus latar".
- Teks otomatis putih + veil gelap tipis; kartu kaca digantikan media. Berlaku juga di dalam Smart Stack.
- File baru: `ui/widgets/WidgetMediaBackdrop.kt`.

Versi aplikasi tetap 2.2.1.

## 4. v35: blur tile, blur latar, dan home tajam jadi SATU (tidak tabrakan)
Penyebab (dari video 1001338760): screenshot latar baru tiba ±0,7 detik setelah CC mulai muncul, jadi urutannya:
home tajam tembus tile -> layar gelap (stand-in wallpaper hitam) -> bayangan tajam samar -> baru blur asli.
Kaca tile juga memakai veil polos dulu lalu berganti ke kaca asli di waktu yang berbeda dari blur latar.
- `ShadeBackdrop`: gambar blur + glass source TIDAK lagi dihapus saat CC menutup; setelah ganti app/Home gambar baru
  disiapkan di latar belakang (prefetch ±0,5 dtk setelah layar tenang), jadi saat CC dibuka blur latar dan kaca tile
  sudah ada di frame pertama. Kalau app berubah saat CC terbuka (tile membuka app) gambar lama dibuang saat menutup.
- Kaca tile dikunci selama 700 ms pertama pembukaan (tidak ganti tengah animasi).
- `ShadePanel`: gambar yang sudah ada langsung tampil (alpha mengikuti jam animasi, penuh dalam ±115 ms); gambar yang
  datang terlambat melebur 170 ms ke gambar yang ada (tanpa lompat). Dim ikut jam yang sama.

## 5. FINAL (v36): gambar blur selalu mengikuti Home terbaru
- HomeScreen: tiap Home berhenti bergerak (geser halaman, drop ikon, folder/edit mode ditutup, layout berubah) gambar
  blur yang disimpan untuk Control Center disegarkan di latar belakang ±0,3 dtk kemudian (dipaksa lolos walau
  perubahannya kecil).
- Lebur gambar telat diperpanjang 170 -> 320 ms dengan kurva FastOutSlowIn.
- Gabungan semua: keep-alive (v34), animasi masuk CC (v34), widget latar foto/video (v34), blur satu kesatuan (v35).
