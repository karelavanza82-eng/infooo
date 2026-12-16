# HOISLY — Katalog widget lockscreen (dari referensi iOS 16)

Versi aplikasi tetap 2.2.1. Hanya widget yang diambil dari referensi; tata letak lockscreen lain tidak diubah.

## Cara pakai
1. Di lockscreen, ketuk 2x garis bawah (home bar) untuk masuk mode edit.
2. Ketuk kotak widget kiri bawah. Panel warna terbuka dan di bawahnya ada daftar "Widget".
3. Tiap widget punya pratinjau langsung dan tombol Tambah / Hapus. Urutan di layar = urutan ditambahkan.
4. Ruang kelompok widget terbatas (224 dp, juga muat di layar 360 dp). Kalau tidak muat, tombolnya "Penuh"; hapus satu widget dulu.
5. Pilihan tersimpan di SharedPreferences (`hoisly_lockscreen`, key `lock_widgets_v1`) dan tetap setelah aplikasi ditutup.

## Widget (semua data nyata)
| Id | Widget | Sumber data | Lebar |
|---|---|---|---|
| info | Info device (baterai + nama HP) | BatteryManager | 112 |
| ring_battery | Ring baterai | BatteryManager | 64 |
| ring_storage | Ring disk | StatFs | 64 |
| ring_day | Ring hari | jam sistem | 64 |
| rain_wide | HUJAN, "Hari ini 50%" + bar | Open-Meteo (peluang hujan per jam) | 150 |
| rain_ring | Ring hujan | Open-Meteo | 64 |
| precip_chart | Grafik peluang hujan 24 jam | Open-Meteo | 150 |
| date_circle | Hari + tanggal | jam sistem | 64 |
| clock_circle | Kode zona (WIB) + jam | zona waktu HP | 64 |
| alarm | Alarm berikutnya / "Tidak ada alarm" | AlarmManager | 112 |

Widget hujan memakai tempat cuaca yang sudah diatur di pengaturan cuaca Hoisly. Kalau belum ada tempat, widget menampilkan "Atur cuaca", bukan angka palsu. Forecast lama di cache tidak punya peluang hujan, jadi sekali diambil ulang otomatis.

## Sengaja tidak dibuat (belum ada sumber data di Hoisly)
Activity Rings, Notes, widget "Your Widget" (placeholder), widget inline Fitness (210CAL), dan ring tetes air. Tidak diisi data palsu.

## File
- BARU `lockscreen/LockWidgetCatalog.kt` (daftar widget, aturan lebar, encode/parse)
- BARU `lockscreen/LockWidgetsExtra.kt` (widget hujan, grafik, tanggal, jam zona, alarm)
- `lockscreen/LockScreenPreferences.kt` (`lockWidgets`, `widgetList`; `lockWidgetKind` lama tetap dipakai kalau belum pernah memilih)
- `lockscreen/LockScreenWidgets.kt` (`LockBottomControls` menerima `widgetKinds`)
- `lockscreen/LockScreenEditor.kt` (`LockWidgetCatalogExtras`, menggantikan `LockWidgetKindExtras`)
- `lockscreen/LockScreenRoot.kt`, `lockscreen/NotificationCenter.kt` (call site)
- `data/WeatherData.kt`, `data/WeatherRepository.kt` (`precipitation_probability` per jam)
- Tes baru `LockWidgetCatalogTest.kt`

## Status
Kode sumber, belum dibuild dan belum diuji di perangkat (tidak ada Android SDK di lingkungan ini). PIN dan keamanan tidak disentuh.
