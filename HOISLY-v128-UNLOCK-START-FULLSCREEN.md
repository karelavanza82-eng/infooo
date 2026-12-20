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
