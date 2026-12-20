# v132 - Jam lockscreen = SF Pro VARIABLE, tarik persis seperti jam-tarik-sfpro.html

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

## BELUM / PERLU DICEK
- Belum dites di HP. Cek: tarik jam ke bawah/atas, jam di Notification Center, thumbnail preset, dan kelancaran saat menarik (tiap frame mencari wdth ~12 kali; ada cache per ukuran).
- Rentang tarik Hoisly (stretch 0.35-2.6) lebih pendek dari HTML (130-480 = 3.7x), jadi tipis maksimal di Hoisly belum sampai 280.
- Font SF Pro asli 21 MB tidak dimasukkan ke app. Lisensi SF dari Apple ada batasan pemakaian.
