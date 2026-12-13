# HOISLY patch - widget video, musik Control Center, hitung hari, penempatan widget

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Gradle/Android SDK di sini).
Build lewat GitHub Actions, lalu tes. Kalau ada error compile, kirim lognya.

## 1. Widget Foto dengan video kepotong / tidak tumpul
Penyebab: frame pertama video (poster) berupa bitmap ARGB yang `hasAlpha()` = true, jadi widget mengira itu PNG
transparan ("no background"). Akibatnya tanpa clip (sudut tajam), `ContentScale.Fit` (ada garis hitam di sisi).
- Video SELALU dapat kartu tumpul (rounded) dan diisi penuh sampai pinggir (crop tengah).
- Mode "tanpa batas" hanya untuk gambar diam yang benar-benar punya piksel transparan (PNG cutout wallpaper).
- Poster video ditandai opaque (`setHasAlpha(false)`).
UBAH: data/WidgetPhotos.kt, ui/widgets/WidgetFrame.kt, ui/widgets/SimpleWidgets.kt

## 2. Tile musik besar (zoom) di Control Center: pause, lirik delay
Penyebab: panel zoom memegang salinan lagu saat ditekan lama. Status play/pause, posisi, dan lirik beku di momen itu,
baru update setelah keluar. Tombol pause juga memutuskan perintah dari status basi.
- Panel zoom sekarang membaca `MediaRepo.items` langsung (live).
- Play/pause langsung berubah (optimistic) dan perintah diambil dari yang TAMPIL, jadi tap kedua selalu kebalikan.
- Lirik memakai state pemutar terbaru di tiap putaran, polling 80 ms -> 40 ms.
UBAH: controlcenter/TileZoom.kt, controlcenter/MusicPageUi.kt, controlcenter/CcLyrics.kt

## 3. Hitung hari cuma bisa putih
Penyebab: palet default countdown = WHITE (kartu putih solid) selalu menimpa gaya widget (Liquid, Frosted, Dark...).
- Default palet sekarang STYLE, jadi pilihan Liquid / Frosted / Dark / Light dari galeri langsung terlihat.
- Warna solid (putih, hitam, biru, teal, oranye) tetap bisa dipilih lewat editor.
- Countdown lama yang sudah disimpan dengan palet putih tidak diubah; ganti palet ke "Ikuti gaya" di editor.
UBAH: ui/widgets/ReferenceWidgets.kt

## 4. Pasang widget membuat ikon berantakan
Penyebab: widget baru selalu ditaruh di sel kiri-atas dan memaksa ikon yang tumpang tindih dicari tempat baru.
- Widget baru dicari area kosong dulu (utamakan posisi sejajar lebarnya); ikon lain tidak bergerak.
- Hanya kalau halaman benar-benar penuh, perilaku lama dipakai (taruh di atas, dorong sisanya).
UBAH: data/CellLayout.kt (`firstFreeCell`), data/WidgetModel.kt (`addWidget`), test/.../CellLayoutTest.kt
