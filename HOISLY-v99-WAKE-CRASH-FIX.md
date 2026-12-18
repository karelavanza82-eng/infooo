# Hoisly v99 - perbaikan crash / tidak menanggapi / wallpaper kosong saat layar dihidupkan lagi

Gejala: setelah di home lalu layar dimatikan dan dihidupkan, kadang crash, kadang "Hoisly tidak menanggapi",
kadang hanya wallpaper tanpa lockscreen, kadang normal.

Penyebab dan perbaikan:
1. ShadeBackdrop.cacheWallpaperBase / prepareProvisional (dipanggil ShadeService pada SCREEN_ON dan USER_PRESENT)
   berjalan di MAIN thread (scope ShadeService = AndroidUiDispatcher.Main): copy bitmap, scale, blur CPU, dan
   fromScreenshot membekukan Hoisly saat layar menyala (ANR) dan menghabiskan memori (crash). Sekarang seluruh
   pekerjaan di Dispatchers.Default, satu per satu (Mutex), dan tidak pernah melempar. Receiver ShadeService juga
   dibungkus runCatching dan hanya satu job persiapan yang boleh aktif.
2. LockScreenActivity: state tidak lagi dipulihkan (super.onCreate(null) + stateNotNeeded). Sebelumnya saat proses
   sempat dimatikan sistem, Activity dibangun ulang dari saved state, dianggap "tidak terkunci" lalu langsung
   ditutup = wallpaper tanpa lockscreen / crash berulang.
3. ScreenStateController: keputusan "lockscreen sudah tampil" memakai lockOnTop (onResume..onPause), bukan flag
   visible yang bisa basi (onStop dari prelaunch bisa datang setelah SCREEN_ON). Ditambah satu cek ulang 450 ms
   setelah SCREEN_ON bila lockscreen belum di depan. handle() tidak pernah melempar.
4. LockWakeZoom: register/unregister receiver dibungkus runCatching.
5. Depth effect otomatis: tiap gambar hanya dicoba sekali per proses (sebelumnya ML Kit bisa jalan ulang tiap
   layar menyala bila fingerprint wallpaper berubah-ubah).

Belum dibuild/diuji di perangkat (tidak ada Android SDK di sini): jalankan CI GitHub seperti biasa.


## v101 - gaya jam dikembalikan ke v95
Basis = v99 (semua perbaikan crash layar mati/nyala tetap) + strip di bawah baterai dan jam status bar disembunyikan
di lockscreen (dari v98, tidak diubah). Pengaman jam v100 (ClockSafeMode) TIDAK dipakai.
Hanya gaya jam yang diambil dari Hoisly-v95:
- ClockGlassRelief.kt, LockScreenClock.kt (tanpa renderGlass / smoothing outline / blur kaca versi v98)
- LockScreenPreferences.kt, NotificationCenterPreferences.kt (clockLook kembali "glass" atau "silver", default "glass")
- LockScreenEditor.kt (pilihan "Kaca (preset)" dan "Silver" kembali)
- LockScreenRoot.kt dan NotificationCenter.kt: silver = clockLook == "silver" (v98 memaksa true)
Catatan: pilihan jam yang sudah tersimpan di HP sebagai "silver" tetap silver sampai diganti di editor.
Belum dibuild/diuji.
