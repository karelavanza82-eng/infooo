# Patch: status bar — 3 set pengaturan terpisah + sinyal/duo dots presisi

Ekstrak ke root project (timpa path yang sama). BELUM di-compile (tidak ada Gradle/Android SDK di lingkungan ini) — jalankan build normal.

## 1. Set pengaturan sekarang PISAH TOTAL
Masing-masing punya Ukuran, Jarak samping, Posisi vertikal sendiri:
- Jam (jam + lonceng/DND)     -> clockScale / clockPadding / clockVerticalOffset
- Ikon kanan, Mode normal     -> scale / sidePadding / verticalOffset (key lama, jadi user lama tidak berubah)
- Ikon kanan, Mode iOS Duo    -> duoScale / duoPadding / duoVerticalOffset
Upgrade: set jam & duo yang belum ada otomatis mulai dari nilai lama, jadi tampilan tidak berubah sampai kamu geser.
Saat animasi normal <-> duo, set ikon di-blend halus (tidak loncat). Jam tidak ikut sama sekali.
Preview di settings mengikuti set yang sedang digeser (geser slider Duo -> preview mode Duo).

## 2. Sinyal mode normal (desain iOS)
- Tinggi kolom naik rata: 20 / 24 / 28 / 32 (sebelumnya 19 / 20,6 / 27 / 32 -> loncat tidak rata).
- Baseline satu garis lurus; saat diam semua kolom di-snap ke pixel (lebar, jarak, tinggi sama persis).

## 3. Titik sinyal mode Duo
- Sudut titik di ring sebelumnya 121/98/82/59 (jarak 23/16/23 -> dua titik tengah dempet = "acak").
  Sekarang 126/102/78/54: step konstan 24, simetris di dasar ring.
- Tahap 1 (batang -> titik) selesai persis sebelum tahap 2 (ring terbentuk) mulai; sebelumnya overlap
  dan ada "pop" segmen kolom iOS yang hilang mendadak.

## File
StatusBarPreferences.kt, StatusBarView.kt, StatusBarSettingsScreen.kt, res/values{,-in}/statusbar_strings.xml, StatusBarPreferencesTest.kt

## 4. (update) Ujung ring baterai Duo
Ujung busur sekarang selalu bulat tumpul: dua lingkaran penuh berjari-jari setengah ketebalan garis digambar di
kedua ujung (ditambah poligon busur 64 segmen), jadi tidak pernah terlihat lancip.

## 5. (update) Animasi buka PIN -> Home (UnlockMotion.kt, HomeIcon.kt, HomeWidget.kt, HomePageParts.kt, HomeScreen.kt)
Ditulis ulang dari pengukuran frame video referensi:
- Icon + widget mulai ~3x lebih besar dan mengecil ke 1x dengan pivot TENGAH LAYAR (grid terlihat melebar), bukan skala di tempat.
- Semua mulai bersamaan, tapi durasi makin panjang makin ke atas: baris bawah mendarat dulu (~0,15-0,3 dtk), baris paling atas paling akhir (~0,6-0,9 dtk).
- Dock tidak zoom: seluruh DockBar naik dari bawah dengan spring + overshoot kecil.
- Kurva dicocokkan ke angka terukur (lihat komentar di UnlockMotion.kt) dan ada UnlockMotionTest.
- Logika lama (spring bersama + delay baris terbalik atas->bawah + centerOutDelay) dihapus.
