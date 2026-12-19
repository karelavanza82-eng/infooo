# Hoisly 3 (preset lockscreen baru) + ikon homescreen lebih dekat ke widget

## 1. Preset "Hoisly 3"
Sama seperti Hoisly 1 (notifikasi, musik, widget baterai, shortcut, senter/kamera, home bar, depth effect, edit mode). Bedanya:
- Tanggal, jam, dan widget di bawah jam dibuat seperti referensi: silver Hoisly, font SF bold (`ios_sf_bold`), tanpa efek kaca.
- Tanggal format "EEEE, d MMMM" (Thursday, 21 December).
- Jam merah solid, ukuran default meniru foto (lebar 58,5% layar, rasio 3,2 : 1). Tetap bisa di-resize (handle pojok), diubah ketebalan / warna / jaraknya di editor Hoisly.
- Baris widget di bawah jam: hitung mundur ("72 days to go / Bahrain GP / March 02, 20:00"), ring poin ("SAI 200 PTS P07"), waktu sholat ("Dhuhr 12:33" + bulan sabit).
- Semua angka dan teks kecil widget bisa diedit: edit mode (ketuk 2x garis bawah) > ketuk baris widget > panel warna + kolom "Teks widget Hoisly 3". Tidak memakai editor AI/eksternal, murni editor Hoisly. Tersimpan di `hoisly3_widget` (SharedPreferences).
- Warna Hoisly 3 punya ID sendiri (`lock_h3_clock/date/widget`), jadi mengubah warna di Hoisly 1/2 tidak ikut berubah, dan sebaliknya.
- Picker (tahan lockscreen) sekarang menampilkan 3 preset.

### Ukuran ukuran clock per preset
Slot lama (`alt*`) hanya muat satu preset lain. Diganti `parkedClocks` (peta per preset) supaya Hoisly 1, 2, 3 masing-masing menyimpan ukuran/ketebalan/posisi jamnya sendiri. Data lama dimigrasi otomatis pada start pertama.

### Notification Center
Tetap memakai tampilan Hoisly 1 (Hoisly 3 hanya berlaku di lockscreen, sama seperti Hoisly 2).

## 2. Grid homescreen
Baris ikon di bawah widget digeser 20dp ke atas (`Tokens.WidgetToIconPullUp`). Memakai mekanisme `rowShift` yang sudah ada, jadi seluruh baris ikon bergeser sebagai satu blok: jarak antar baris, jarak antar kolom, margin samping, ukuran ikon, dan posisi widget tidak berubah. Halaman tanpa widget tidak terpengaruh. Hit-test / drag mengikuti (GridGeometry).
Ubah angka 20.dp di `ui/theme/Tokens.kt` kalau mau lebih dekat / lebih jauh.

## File
- BARU `lockscreen/LockScreenHoisly3.kt`
- `lockscreen/LockScreenPresets.kt`, `LockScreenPreferences.kt`, `LockScreenRoot.kt`, `LockScreenClock.kt` (mode `solid`, `LockDate` bisa diatur), `LockScreenEditor.kt`, `LockPresetPicker.kt`, `LockPresetThumbs.kt`, `NotificationCenter.kt`
- `ui/settings/NotificationCenterSettingsScreen.kt`, `ui/widgets/WidgetColors.kt`, `ui/theme/Tokens.kt`, `ui/home/HomeLayoutParts.kt`
- `res/values/strings.xml`
- Tes: `LockPresetTest.kt` diperbarui + tes baru (3 preset, encode slot, teks widget)

Belum di-compile (tidak ada Gradle/jaringan di sini). Jalankan GitHub Actions / `./gradlew :app:assembleDebug` dulu dan cek hasilnya di HP.
