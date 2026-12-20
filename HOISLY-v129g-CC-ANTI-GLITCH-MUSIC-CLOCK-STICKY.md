# v129g — CC anti-glitch, halaman musik tanpa lirik, jam kaca Hoisly tidak balik ke tampilan lama

Versi app tetap 2.2.1.

## 1. Glitch animasi Control Center (ShadePanel.kt, PageLag.kt, PresetCanvas.kt)
Penyebab yang terlihat di video:
- Saat pindah halaman (geser atas/bawah) dua halaman digambar menumpuk (alpha 1.15 - 1.15*jarak = ~57% di tengah), teks "Airplane Mode" menabrak status bar.
- Saat dibuka: backdrop blur langsung penuh setelah 1% tarikan, tile baru muncul belakangan (stagger 34% + panel fade), jadi ada beberapa frame blur kosong. Cover (penutup shade sistem) memakai gambar wallpaper tanpa ikon lalu berganti ke backdrop = kedip.
- Setiap tile punya RenderEffect blur sendiri saat masuk (belasan layer offscreen di frame-frame pertama) = frame drop / kedip.
Perbaikan:
- `ccPageAlpha()` satu kurva untuk semua halaman (smoothstep 0.7 halaman): halaman yang keluar hampir hilang sebelum halaman baru jelas, tidak ada ghost.
- `rowLag` 0.075 -> 0.045 (baris tetap bergerak berurutan, tapi tidak terlalu melebar dan bertumpuk). Spring bounce 0.6 tidak diubah.
- Backdrop dan dim naik lewat satu kurva halus (`backdropRamp`) yang dikunci ke jam yang sama dengan tile.
- Cover memakai gambar yang sama dengan backdrop (rawBackdrop lebih dulu), fade lebih singkat.
- Blur masuk tile: SATU blur untuk seluruh halaman utama (`ccEntranceBlur`, efek di-cache per 0,5 dp), bukan satu per tile. STAGGER_SPREAD 0.34 -> 0.24.

## 2. Halaman musik (MusicPageUi.kt)
Lirik dihapus dari HALAMAN musik (portrait dan landscape). Tile besar musik (tahan lama / zoom) tetap punya lirik: `TallMediaContent(showLyrics = true)` default, `TallMediaCard` (halaman) memakai `showLyrics = false`. Ruang kosong diganti spacer supaya seek bar, tombol dan volume tetap di bawah.

## 3. Jam lockscreen kembali ke tampilan lama (LockScreenClock.kt, NotificationCenter.kt)
Penyebab: jam memakai kaca Hoisly hanya jika `glassSource` (sharp + body) ada. Saat wallpaper dimuat ulang (layar mati-hidup), blur diubah, atau Notification Center belum "arrived" (LocalGlassSource = null), `useHoisly` jadi false dan jam jatuh ke shader LiquidClock lama.
Perbaikan:
- Jam menyimpan sumber kaca lengkap TERAKHIR dan memakainya saat sumber sesaat kosong, jadi tidak pernah pindah ke jalur lama.
- `LocalClockGlassSource`: Notification Center selalu memberi sumber kaca ke jam (elemen lain tetap seperti sebelumnya).

## 4. (v129h) Backdrop blur CC menampilkan app sebelumnya (A -> B)
Penyebab: gambar blur yang tersimpan bisa masih gambar app A. Event jendela app B datang terlambat, dan gambar pertama diambil saat animasi pindah app masih berjalan. Panel menggambarnya dari frame pertama, lalu menggantinya setelah screenshot baru datang.
Perbaikan (ShadeBackdrop.kt, ShadePanel.kt): `keptTrusted`. Gambar tersimpan hanya dipakai kalau screenshot-nya dimulai minimal 450 ms setelah pergantian app terakhir. Kalau tidak, panel tidak menggambarnya dan backdrop fade in bersama gambar baru. Dim dan tile tetap langsung muncul. Tidak bergantung pada opsi "disable window blur".

## 5. (v129i) Control Center terbuka di halaman 2 (konektivitas) padahal ikon hati (halaman utama) menyala
Penyebab: saat shade ditutup, `page` dan `pagePos` di-reset ke 0, tetapi spring pindah halaman (`settleJob`) yang masih berjalan tidak dibatalkan. Spring itu terus menulis `pagePos` setelah reset (menuju 1), jadi saat dibuka lagi isinya halaman konektivitas sementara `page` = 0.
Perbaikan (ShadePanel.kt): `settleJob` dibatalkan saat tutup, dan saat mulai membuka, posisi sisa selain 0 dipaksa kembali ke halaman utama.

## 6. (v129j) Build error CI: Unresolved reference 'bodyRadius' (WallpaperBlur.kt:125)
Error ini sudah ada di source Hoisly-v129f.zip (bukan dari patch v129g-i): `load()` memakai `bodyRadius` yang tidak pernah dideklarasikan. Perbaikan: parameter `bodyRadius: Int = FROST_RADIUS` ditambahkan ke `WallpaperBlur.load(...)`. Semua pemanggil lama tetap valid (nilai default).
