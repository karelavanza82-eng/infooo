# v130 - Hoisly Elastic + Editor kurva animasi

Status: ditulis tangan, TIDAK dikompilasi di sini (tidak ada Gradle/jaringan). Build: `./gradlew :app:assembleDebug`
(atau GitHub Actions). v129m (spring setelah PIN tanpa blur wallpaper) sudah digabung ke source ini.

## 1. Animasi baru: Hoisly Elastic (dari video 1001354497.mp4)
Dipilih di Pengaturan > Animasi > "Animasi buka app" / "Animasi tutup app" (pilihan ke-3 / ke-4).
Ikon tumbuh jadi kartu bersudut bulat, lebar dan tinggi memantul melewati tepi layar lalu menyetel (hasil ukur default:
lebar +6 %, tinggi +11 % overshoot), lalu menyusut kembali ke ikon di penutupan. Home di belakangnya blur dan mengecil.
Setiap bagian punya kurva sendiri: X, Y, lebar, tinggi, radius sudut, ikon memudar, gambar app, gelap, Home mengecil, Home blur.
Kode: `ui/home/ElasticAppMotion.kt`, dihubungkan lewat `ui/home/AppMotionStyles.kt` (style open 2, close 3).
Jalur app-start tidak berubah: app dijalankan saat kartu selesai (`appSurfaceNearFull`).

## 2. Editor kurva (Pengaturan > Animasi > Editor kurva animasi)
- Mesin: `ui/theme/MotionCurves.kt` (Bezier bebas dengan overshoot, Spring stiffness + damping, Linear; delay, durasi, nilai awal/akhir,
  kecepatan per target, simpan/reset, salin/tempel kode "HMC1"). Daftar target: `ui/theme/MotionRegistry.kt`.
- Layar: `ui/settings/MotionCurveScreens.kt`: grafik kurva dengan 2 handle yang bisa digeser, slider angka, preset, playhead
  dari pratinjau, pratinjau langsung (phone dengan Home aslimu untuk app; panel/skala/slide/fade/switch/dock/layar kunci untuk lainnya).
- Nilai bawaan = nilai lama yang tadinya hard-coded. Target yang tidak diedit tidak berubah sama sekali.
- Sakelar "Ikut slider kecepatan global": nyala = kurva yang diedit tetap dikali slider Animation speed (seperti nilai bawaan);
  mati = angka dipakai apa adanya.

### Yang sudah tersambung ke kurva
App open/close (Elastic, semua properti) - tekan tile/tombol - menu tahan lama & ikon terangkat - ikon pindah/mendarat -
folder/stack mengundang drop - ukuran ikon terangkat - fade/blur overlay - fade cepat - folder & App Library expand/pop -
Control Center (pindah halaman, reveal, konten masuk, backdrop, blur, tile zoom, blur zoom, tile ditekan, slider meregang) -
layar kunci keluar (kurva + mengecil) - spring ikon setelah PIN (lama, ukuran awal, awal lembut, blur) - dock naik (spring penuh,
jarak, jeda, kaca) - ikon dock masuk (kurva, scale awal, naik, selang) - sheet - Dynamic Island (bentuk, isi masuk, isi keluar) -
pindah halaman Pengaturan (`Motion.push`) - switch & segmen - liquid glass gel.

### Batas yang jujur
- Bentuk pantulan per-ikon di spring setelah PIN memakai tabel hasil ukur dari rekaman; yang bisa diedit di sana adalah waktu,
  ukuran awal, awal lembut, blur, dan semua dock. Tabel kurvanya tidak diganti agar hasil ukurnya tidak rusak.
- "Dynamic Island: bentuk" hanya memakai kurva bertipe Spring (aslinya spring). Tipe lain diabaikan di sana.
- Pengaturan kurva disimpan di SharedPreferences `hoisly_motion_curves`, belum ikut backup / look code.
- `Motion.push` dipakai di layar yang memanggilnya; transisi geser antar halaman Pengaturan (`pushTransition` di SettingsApp.kt)
  masih tween 280 ms bawaan.

## File
Baru: `ui/theme/MotionCurves.kt`, `ui/theme/MotionRegistry.kt`, `ui/home/ElasticAppMotion.kt`, `ui/settings/MotionCurveScreens.kt`,
`ui/settings/AnimIcons.kt`.
Diubah: `ui/theme/Motion.kt`, `ui/home/{AppMotionStyles,AppTransition,HomeScreen,UnlockMotion}.kt`, `MainActivity.kt`,
`settings/SettingsState.kt`, `controlcenter/{ShadePanel,TileZoom,Controls}.kt`, `island/IslandSurface.kt`,
`ui/settings/{PreferenceScreens,SettingsApp,SettingsSearchEntries}.kt`, `com/akira/island/IslandApp.kt`.
