# Patch v17: Control Center delay + widget music / jam / agenda

BELUM DI-BUILD (Gradle tidak bisa jalan di sini). Jalankan build di Android Studio / GitHub Actions dulu.

## 1. Control Center: delay, blur kadang hitam, tabrakan capture
File: `controlcenter/ShadeBackdrop.kt`, `ShadeService.kt`, `ShadePanel.kt`
- `MIN_INTERVAL_MS`, `RETRY_MS`, `SNAPSHOT_FIRST_MS`: 120 ms -> 30 ms. Fade `tween(120)` -> 30/45 ms.
  Retry jadi 16x (30 ms) supaya tetap menutup jeda ~333 ms yang dipaksa Android antar screenshot.
- Satu retry saja yang boleh menunggu (dulu tiap shot gagal bikin rantai retry sendiri -> saling tabrak).
- `captureSeq`: shot lama yang telat membalas tidak lagi menandai slot "bebas" saat shot baru jalan.
- Watchdog `BUSY_TIMEOUT_MS`: shot yang tidak pernah membalas tidak memblokir shot berikutnya.
- Loop snapshot app di background mengalah selama ada request backdrop (`requestPending`).
- Backdrop + glass tile sementara dari wallpaper (`prepareProvisional` / `showProvisional`), disiapkan di luar main thread,
  tampil seketika saat Home di depan -> tile tidak lagi hitam / tajam sebelum screenshot masuk.
- Batas keras Android: satu screenshot per ~333 ms. 30 ms mempercepat antrian, bukan batas OS itu.

## 2. Widget musik (kecil persegi + lebar)
File: `ui/widgets/MusicWidget.kt`, `MusicLyricsWidget.kt`, `MusicParts.kt`, `panels/control/NowPlaying.kt`
- Album besar, mengecil/membal saat pause, piringan hitam keluar dan berputar saat play, crossfade saat ganti lagu.
- Lirik bergulir (spring): baris aktif besar+terang, lainnya mengecil+redup.
- Tombol `<`  play/pause  `>` (tap = bounce, ikon langsung berganti tanpa nunggu poll).
- `positionMs()` sekarang menambahkan waktu sejak update terakhir (dulu basi -> lirik telat).

## 3. Jam digital (ganti) + jam bold
- `DigitalClockWidget.kt` ditulis ulang mengikuti KWGT "CLOCK WIDGET iOS 27": ring tick + angka compressed
  (font `sfpro_compressed_soft.otf` dari preset). Ukuran: persegi (Small) dan persegi panjang (Medium).
- Tap di MANA SAJA pada widget membuka jam: `PassiveGestures.kt` hanya mengamati (tidak consume) long-press.
  Penyebab lama: `detectTapGestures` di dalam widget menelan tap sehingga home tidak menerimanya. BoldClock juga ditambahkan ke tap.

## 4. Widget baru "Agenda" (KWGT iOS 27 Calendar Events)
`AgendaWidget.kt`: weekday merah, tanggal besar, event all-day = pill berikon, event berjam = blok dengan bar warna.
Persegi + persegi panjang. Warna dari kalender masing-masing event.

## 5. Varian
Dark, Light, Forest (baru), Glass (LiquidGlass) di baris pertama picker; sisanya (Otomatis, Frosted, Liquid gelap/terang) di bawahnya.
Berlaku untuk semua widget, termasuk yang baru.

## 6. Urutan galeri
Jam digital, Agenda, Musik di depan. App Suggestions dipindah ke paling akhir (default Today juga).

## Catatan
- Preset KWGT terkunci (terenkripsi), jadi layer-nya tidak bisa dibaca; tampilan direplikasi dari thumbnail + font/bitmap preset.
- `WidgetQuoteJsonTest` diubah: `DigitalClock.sizes` sekarang Small + Medium.
