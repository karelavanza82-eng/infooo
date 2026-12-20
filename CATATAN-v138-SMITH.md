# v138 - SMITH (widget custom ala Widgetsmith)
Belum dikompilasi / dites di HP (tidak ada Gradle/Android di sini). Build: `./gradlew :app:assembleDebug`.

## 1. Tanggal Smith
- Pengaturan > Lock Screen > Smith > Tanggal Smith (ON/OFF).
- Tanggal di atas jam jadi TEMPLATE: tulisan biasa tampil apa adanya (emoji, kata, apa saja), yang di dalam `{ }` real-time.
  Contoh: `📅 {EEEE}, {d} {MMM} ✨` -> "📅 Senin, 21 Des ✨".
  Token tanggal = pola SimpleDateFormat apa saja ({EEEE} {d} {MMMM} {yyyy} {HH:mm} ...). Token yang salah dibiarkan seperti diketik.
- Ukuran, tebal, transparansi, warna bisa diatur. Berlaku di layar kunci dan Notification Center (AOD tetap bawaan).

## 2. Widget Smith (slot bawah)
- Pengaturan > Lock Screen > Smith > "Widget bulat baru (1 area)" / "Widget teks baru (2 area)".
- Dirakit bebas dari elemen: Teks, Emoji, Cincin, Bar, Bentuk, Gambar (dari galeri). Tiap elemen punya posisi (digeser langsung di
  pratinjau + slider), ukuran, warna (palet + hex), transparansi, putaran, dan sumber data live untuk cincin/bar
  (baterai, suhu, UV, AQI, hujan, kalori, langkah, hari/bulan berjalan, nilai tetap).
- Teks boleh berisi token live: {bat} {charge} {dev} {time} {day} {temp} {min} {max} {cond} {aqi} {rain} {uv} {sun} {alarm} {steps} {kcal} {mnt}
  plus token tanggal/jam apa saja. Latar widget (transparansi, sudut, warna) juga bisa diatur.
- Pasang: layar kunci > mode edit > tombol layers > Slot Widget > pilih ukuran > ketuk slot > bagian "Smith (buatanmu)". Ada tombol pintas
  "Buat widget Smith baru" yang membuka pengaturannya.
- Tersimpan otomatis (SharedPreferences `hoisly_smith_v1`, JSON). Gambar disalin ke `files/smith/`.

## File
- BARU: lockscreen/SmithStore.kt (data, simpan, token), lockscreen/SmithWidgetView.kt (penggambar), ui/settings/SmithSettingsScreen.kt (editor),
  test/.../SmithTest.kt.
- UBAH: LockWidgetStock.kt (kind "smr_"/"smt_", galeri, data live), LockPresetThumbs.kt, LockScreenRoot.kt + NotificationCenter.kt (tanggal),
  SettingsApp.kt / LockScreenSettingsScreen.kt / SettingsSearchEntries.kt / SettingsActivity.kt (menu & rute).

## Yang perlu dicek
- Semua ditulis tangan; kalau ada error build, kabari baris errornya.
- Editor widget ada di Pengaturan (bukan langsung di layar kunci) supaya keyboard dan pemilih gambar pasti jalan.
- Widget teks 2 area dirancang untuk lebar ~165 dp; di HP lain lebarnya mengikuti layar, posisi elemen berupa persen jadi tetap proporsional.
