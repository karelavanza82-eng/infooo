# v133 (lanjutan v132) - Jam lockscreen = SF Pro VARIABLE, tarik persis seperti jam-tarik-sfpro.html

Status: ditulis tangan, TIDAK dikompilasi/dijalankan di sini (tidak ada Gradle/Android). Build: `./gradlew :app:assembleDebug`.

## SUDAH
- `res/font/hoisly_lock_clock.otf` (My Fontlarge) diganti `hoisly_lock_clock.ttf` = SF Pro VARIABLE dari SF-Pro.dmg (sumbu wght 1-1000 dan wdth 30-150, opsz dikunci 28, ASCII saja, ~114 KB). Nama resource tetap, jadi lockscreen, Notification Center, dan thumbnail otomatis ikut.
- Logika tarik disalin dari HTML (`LockScreenClock.kt`, `fitVariableClock`):
  - t = (h-130)/(480-130), dengan h = 130 x (rasio tinggi/lebar kotak : rasio default); kotak default 1x1 = t 0.
  - wght = round(760 - 480 * t^0.8)  -> makin ditarik makin tipis (760 -> 280), batang tetap rata.
  - wdth = nilai terlebar 30..150 yang masih muat di lebar kotak (binary search); kalau wdth 30 pun kelebaran, jam dipepatkan (sama seperti "+pepat" di HTML).
  - tinggi digit = tinggi kotak.
- Koreksi lama `keepBarThickness` TIDAK dipakai untuk font ini (tidak perlu lagi). Font lain tidak diubah.
- Titik dua tetap oval buatan Hoisly. Slider ketebalan lama (outline tebal/tipis) tetap jalan di atas hasilnya. Versi HOISLY tetap 2.2.1.

## v133 - PERBAIKAN
- REAL-TIME saat ditarik: sebelumnya ukuran kotak jam dibekukan selama drag dan gambar lama hanya diskalakan (makanya gepeng/tebal), baru dihitung ulang saat dilepas. Sekarang untuk font SF variable (`LockScreenRoot.kt`, `frozenSize`) jam dihitung ulang tiap gerakan jari: wght, wdth, dan tinggi, persis HTML. Font lain tetap pakai cara lama.
- Rentang tarik `MAX_CLOCK_STRETCH` 2.6 -> 3.69 (= 480/130 di HTML), jadi wght paling tipis (280) bisa tercapai. Batas atas tetap dibatasi tinggi layar (62 %).
- Lebih ringan: rasio acuan per teks di-cache, pencarian wdth 12 -> 9 langkah, outline di-cache per ukuran.

## BELUM / PERLU DICEK
- Belum dikompilasi/dites di HP. Karena sekarang dihitung ulang tiap frame (termasuk efek kaca jam), kelancaran saat menarik perlu dicoba; kalau patah-patah, bagian yang paling berat adalah relief kaca, bukan pencarian font.
- Saat menarik, widget di bawah jam ikut bergeser (tinggi kotak berubah langsung), tidak lagi dibekukan.
- Bentuk digit SF lebih lebar dari font lama; hasilnya mengikuti HTML.
- Font SF Pro asli 21 MB tidak dimasukkan ke app. Lisensi SF dari Apple ada batasan pemakaian.
