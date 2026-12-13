# Hoisly: widget Jam Digital (iOS Clock) sebagai desain jam kedua

Hoisly sekarang punya 2 desain jam: **Clock** (dial analog, Small + World Clock Medium) dan
**Digital Clock** (baru, Small) yang meniru widget Jam iOS di foto referensi.

## Tata letak (mengikuti foto referensi)
- Kartu persegi dengan cincin 60 garis pendek di tepi yang membulat (jarak sama sepanjang tepi,
  garis pertama di tengah atas, arah garis tegak lurus tepi).
- Kode kota abu-abu kecil di atas (mis. `HAM`), angka waktu besar, tinggi, tebal, kondensed di tengah
  (tanpa nol di depan dan tanpa AM/PM; mode 24 jam mengikuti pengaturan HP), selisih jam abu-abu kecil
  di bawah (mis. `-1`, `+7`, `+5:30`, `0`).
- Label "Clock" di bawah widget tetap dari sistem label widget Hoisly.

## Tampilan
Latar kartu memakai sistem widget yang sama dengan widget lain, jadi semua gaya yang ada langsung
berlaku: Light, Dark, Frosted Dark/Light, Liquid Glass, Liquid Dark/Light, Auto. Warna tulisan dan
garis mengikuti `LocalWidgetForeground` (gelap di Light, putih di Dark/Liquid).

## Memilih kota
Tekan lama widget untuk memilih kota (Hamilton, Jakarta, London, Paris, New York, Los Angeles, Tokyo,
Singapore, Dubai, Riyadh, Sydney) atau "Zona waktu saya" (default). Pilihan disimpan per widget.

## File
- Baru: `ui/widgets/DigitalClockWidget.kt`
- Diubah: `data/WidgetModel.kt` (kind `DigitalClock`, hanya Small), `ui/widgets/WidgetFrame.kt`,
  `ui/widgets/WidgetGallery.kt` (muncul di baris unggulan setelah Clock), `ui/widgets/WidgetIcons.kt`,
  `ui/home/HomeCallbacks.kt` (tap membuka aplikasi Jam), string di semua `values*/strings.xml`.
- Test: `WidgetQuoteJsonTest.digitalClockKeepsItsStyleAndOnlyComesSmall`.

## Catatan
- Font angka memakai `sans-serif-condensed` bold bawaan Android (paling dekat yang tersedia). Untuk
  persis SF Condensed, taruh file fontnya di `res/font` dan ganti satu baris `TimeFont`.
- Belum dikompilasi atau dijalankan (tidak ada jaringan untuk Gradle). Jalankan GitHub Actions dulu.
- Sudah termasuk perbaikan ukuran ikon seragam (`ICON-SIZE-UNIFORM-FIX.md`).
