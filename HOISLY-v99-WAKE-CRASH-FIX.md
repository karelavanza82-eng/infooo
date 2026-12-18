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
