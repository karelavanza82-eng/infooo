# v128 - Unlock: frame awal full layar

Status: ditulis tangan, TIDAK dikompilasi di sini (tidak ada Gradle). Build: `./gradlew :app:assembleDebug`.

## Masalah
Setelah lockscreen dibuka, Home mulai dari zoom 3.6x: masih terlihat banyak ikon kecil, lalu menyusut. Yang diinginkan seperti
referensi: frame pertama satu app/ikon memenuhi seluruh layar, baru mengecil dan memantul (spring) ke grid.

## Perubahan (hanya `ui/home/UnlockMotion.kt`)
- `START_SCALE = 16f` (sebelumnya kurva mulai di `ROW_MID[0] = 3.6f`).
- `sampleRow()`: hanya interval keyframe pertama (0 .. 1/30 s) yang diangkat. Nilai terukur dikali boost
  `exp(ln(9/3.6) * (1-f)^1.5)`; di f = 1 boost tepat 1 dengan kemiringan 0, jadi sambungan ke kurva lama mulus (C1).
- Dari keyframe ke-2 (2.0x) dan seterusnya kurva, dip 0.83x, bounce +2 %, delay/stretch per baris, dock, wallpaper,
  blur, durasi, dan slider spring TIDAK berubah (selisih diverifikasi 0).
- Di 60 Hz ikon tengah: 9.0x -> 6.0x -> 2.5x -> 1.616x (sama seperti sebelumnya dari sini).

## Test
`UnlockMotionTest`: tes lama `startsAboutThreeTimesTooBig...` sudah usang (3x padahal kode 3.6x), diganti
`startsFullScreenAroundTheScreenCentre` (16x) dan `fallsFromFullScreenWithoutGoingBackUp`.

## Menyetel
Mau lebih/kurang penuh: ubah `START_SCALE` (7f - 12f masuk akal). Mau frame besar bertahan lebih lama: naikkan
`START_FALL_POWER` (mis. 2f).

## v128c (tajam + beberapa app utuh, seperti referensi)
- Referensi: frame awal TAJAM dan menampilkan beberapa ikon utuh (6, lalu 12), bukan satu ikon blur.
- `START_SCALE = 4f` (zoom dari tengah, semua ikon/widget ikut), `START_HOLD_S = 0.07` (frame besar ditahan ~4 frame).
- `startBlurFactor` = 0.2: blur zoom tinggal 20 % (tajam). Kurva spring setelah frame awal tidak berubah.
- Menyetel: `START_SCALE` 3.5 - 5 (lebih besar = lebih sedikit ikon tampil), `START_HOLD_S` lama frame besar.

## v128d (mulus + tanpa badge merah)
- Hold 70 ms DIHAPUS (terasa patah). Diganti `easeStart`: jam tiap elemen mulai dari kecepatan 0 lalu naik linear ke kecepatan normal dalam
  `START_EASE_S = 0.12`, jadi frame besar bertahan secara alami ~90 ms lalu turun halus. Seluruh animasi mulai 60 ms lebih lambat
  (`HOME_TOTAL_S` 0.98, `DOCK_START_S` 0.09). Kurva terukur setelahnya tidak berubah.
- Badge notifikasi: `UnlockBadgeGate.visible` (ui/icon/IconBadge.kt) = 0 selama fase besar, `UnlockMotion.badgeGate` memunculkannya halus
  antara 0.18 s - 0.43 s. Di-set di `playHome` (selalu kembali ke 1 di `finally`). Badge di luar unlock tidak terpengaruh.
- Menyetel: `START_EASE_S` (lebih besar = awal lebih lambat/lebih lama terlihat), `BADGE_FADE_START_S`/`BADGE_FADE_S`.

## v128e (anti-hitch setelah PIN)
Penyebab hitch: di frame-frame pertama Home (paling berat) ada blur GPU per ikon (satu offscreen pass per ikon/widget) + blur layar penuh
untuk wallpaper selama salinan "soft" belum siap + upload tekstur wallpaper full-res di frame pertama.
- `startBlurFactor` = 0: ikon tidak di-blur sama sekali (tidak ada renderEffect), sesuai referensi yang tajam.
- `UnlockWallpaperLayer`: fallback `BlurEffect` layar penuh dihapus (bitmap preview resolusi rendah yang diperbesar sudah lembut).
- `prepareToDraw()` untuk salinan soft dan wallpaper full-res di worker, supaya tekstur sudah di-upload sebelum animasi mulai.
- Tes baru: `iconsAreNeverBlurredSoNoOffscreenBlurPassRuns`.

## v128f (awal besar benar-benar terlihat)
- Alpha ikon sudah 1.0 sejak frame pertama; "samar" berasal dari ukuran (4x hanya menampilkan potongan) dan durasi (hanya ~3 frame).
- `START_SCALE` 4 -> 6, `START_EASE_S` 0.12 -> 0.24: ikon besar (> 2x) bertahan ~130 ms dengan gerak yang tetap mulus (tanpa hold).
  Seluruh animasi mulai 120 ms lebih lambat: `HOME_TOTAL_S` 1.04, `DOCK_START_S` 0.15, `BADGE_FADE_START_S` 0.24.
- Menyetel: `START_SCALE` (5 - 8) untuk ukuran, `START_EASE_S` (0.18 - 0.35) untuk lama fase besar.

## v128g (jatuh satu per satu, gelombang dari tengah)
- `staggerFor(dx, dy)`: tiap ikon/widget mulai jatuh sedikit setelah tetangganya yang lebih dekat ke tengah (jarak radial, sumbu Y dikali 0.75),
  total sebaran `STAGGER_S = 0.14`. Kurva tiap ikon tidak berubah, hanya waktu mulainya.
- `HOME_TOTAL_S` 1.04 -> 1.25 supaya ikon terluar tetap mendarat tepat di 1.0x; `BADGE_FADE_START_S` 0.36, `BADGE_FADE_S` 0.30.
- Menyetel: `STAGGER_S` (0.08 = hampir bersamaan, 0.25 = jelas satu per satu). Ubah rumus jarak di `staggerFor` untuk urutan lain (mis. atas ke bawah).
- Tes baru: `iconsFallOneAfterAnotherFromTheCentreOutwards`.

## v128h (urutan baris diukur dari referensi slowmo, menggantikan gelombang radial v128g)
Diukur dengan template matching tiap ikon (6 baris x 4 kolom) di frame referensi slowmo:
- Kolom tengah 2-3, TIGA baris tengah (baris 3, 4, 5 dari 6): skala identik di tiap frame -> delay 0 untuk ketiganya (barengan).
- Baris di atas (2) dan di bawah (6) mencapai skala yang sama persis ~1 frame referensi kemudian (0.025 s). Baris widget paling atas ~0.10 s.
- Kolom luar 1 dan 4 menyusul sedikit (0.010 s di baris tengah).
Perubahan: `D_IN` / `D_OUT` di `UnlockMotion.kt` diganti; `staggerFor` / `STAGGER_S` dihapus; `HOME_TOTAL_S` 1.12.
Verifikasi (port Python): baris tengah 1.79/1.75 -> 1.33/1.30 -> 1.05/1.03 (referensi 1.8/1.7 -> 1.3/1.2 -> 1.1/1.0).
Tes: `middleBlockMovesTogetherAndOtherRowsFollowLater` menggantikan tes gelombang radial.
