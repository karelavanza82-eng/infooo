# Patch: Status bar Mode iOS Duo — lengkap (cas, headset, persentase, animasi)

BELUM di-compile (tidak ada Gradle/Android SDK di lingkungan ini) — jalankan build normal.

## Yang baru di mode Duo (mengikuti video referensi)
1. **Saat cas**: ikon petir muncul di celah atas cincin (pop dengan overshoot), busur baterai berubah hijau,
   dan kilau terang berjalan memutari busur hijau secara berkala.
2. **Baterai penuh (100%) saat cas**: petir berubah (crossfade + scale) menjadi ikon colokan.
3. **Dicabut / mode baterai**: petir hilang, busur kembali ke warna ikon status bar, dan PERSENTASE baterai muncul
   di celah atas cincin. Angkanya menghitung halus naik/turun (bukan loncat). Busur memendek/memanjang animasi.
4. **Baterai <= 20% (tidak cas)**: busur menjadi merah (transisi halus).
5. **Headset / AirPods tersambung**: ikon earbud biru muncul di samping cincin lalu meluncur ke tengah menggantikan
   Wi-Fi (Wi-Fi memudar). Titik sinyal meluncur ke bawah lalu berubah jadi busur biru = baterai earbud
   (terisi dari kiri, sisa abu-abu). Dilepas -> kebalikannya (titik sinyal & Wi-Fi kembali).
   Teks "HP" di baris indikator disembunyikan di mode Duo karena sudah diwakili ikon di dalam cincin.
6. Cincin sekarang punya celah di atas (56 derajat) yang pas untuk petir / colokan / dua digit angka.
   Bagian yang belum terisi tetap jadi track abu-abu tipis di kedua sisi celah.

## Sumber data baterai headset (DeviceStatusMonitor)
- Broadcast `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED` (sama seperti yang sudah dipakai island).
- Bacaan awal lewat `BluetoothDevice.getBatteryLevel()` (refleksi, opsional; kalau diblokir ROM -> dianggap tidak diketahui).
- Perangkat: A2DP, SCO, dan LE Audio headset. Headset berkabel tetap menampilkan ikon, tanpa busur baterai.
- Jika baterai earbud tidak bisa dibaca, ikon earbud tetap muncul dan titik sinyal tidak berubah jadi busur.
- Field baru di `StatusBarState`: `bluetoothAudio`, `headsetBattery` (-1 = tidak diketahui).

## Catatan teknis
- Semua animasi pakai `Tween` kecil berbasis waktu yang dibaca di `onDraw` (tidak ada animator/listener baru),
  jadi perubahan state di tengah animasi melanjutkan dari posisi saat itu, tidak loncat.
- Frame hanya diminta saat ada animasi berjalan atau saat kilau pengisian sedang bergerak (sisanya idle,
  kilau jalan ~2,4 dtk tiap 4,8 dtk). Mode normal (bukan Duo) tidak berubah sama sekali.
- Geometri cincin dipisah ke `DuoRingGeometry.kt` (murni Kotlin) + `DuoRingGeometryTest.kt`.

## File
DeviceStatusMonitor.kt, StatusBarView.kt, DuoRingGeometry.kt (baru), StatusBarSettingsScreen.kt (preview: headset 78%),
DuoRingGeometryTest.kt (baru)
