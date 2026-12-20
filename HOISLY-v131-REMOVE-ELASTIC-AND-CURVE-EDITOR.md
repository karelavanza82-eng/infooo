# v131 - Hoisly Elastic dan Editor kurva animasi DIHAPUS

Status: ditulis tangan, TIDAK dikompilasi di sini (tidak ada Gradle/jaringan). Build: `./gradlew :app:assembleDebug`.
Hanya membatalkan bagian v130. Fitur lain tidak disentuh.

## Dihapus
- Animasi **Hoisly Elastic** (buka & tutup app). Pilihan gaya kembali seperti v129:
  buka = Hoisly Signature / Flagship Glide; tutup = Hoisly Signature / Dynamic Island / Flagship Glide.
  Pengguna yang sebelumnya memilih Elastic otomatis jatuh ke Hoisly Signature (nilai di-clamp oleh `sanitized()` dan loader).
- **Editor kurva animasi** (Pengaturan > Animasi > Editor kurva animasi), rute `Curves`/`CurveEditor`, dan entri pencariannya.
- Mesin kurva: `MotionCurves.kt`, `MotionRegistry.kt`, `MotionCurveScreens.kt`, `AnimIcons.kt`, `ElasticAppMotion.kt`.

## Dikembalikan ke nilai tetap lama (sama persis dengan nilai bawaan v130, jadi gerakannya tidak berubah)
- `Motion.kt`: semua spring/tween (expand, folder, pop, sheet, settle, control, bouncy, press, gel, fade, quickFade, push),
  `LIFT_SCALE` 1.15, Dynamic Island spring 0.72 / 260, island in/out.
- `UnlockMotion.kt`: lama Home 1.12 s, ukuran awal 6x, awal lembut 0.24 s, blur 9 dp, lock keluar 120 ms, mengecil 8 %,
  dock (jarak 0.092, jeda 0.15 s, kaca 0.2 s, ikon 0.38 s / selang 0.03 s / naik 10 dp / scale 0.82).
- Control Center (`ShadePanel`, `TileZoom`, `Controls`) dan `IslandSurface`: spring/tween asli di tempatnya.
- `IslandApp.kt`: init `MotionCurves` dibuang.

## Sisa data lama
SharedPreferences `hoisly_motion_curves` (kalau ada di HP yang sudah memasang v130) tidak dipakai lagi dan tidak berbahaya.

## Perlu dicek saat build
Belum dikompilasi. Kalau ada error, kemungkinan hanya import/typo kecil di file yang disebut di atas.
