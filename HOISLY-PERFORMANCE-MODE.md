# Mode Performa (Performance Mode)

## Pengaturan
- Pengaturan > Tampilan & Efek > **Mode Performa** (saklar). Disimpan di `SettingsState.performanceMode` (`performance_mode`).

## Saat aktif
- Kaca selalu Frosted (`SettingsState.effectiveGlassMode`), dipakai di home, Control Center, lockscreen, dan tilt sensor (mati otomatis). Di Kaca & Blur gaya kaca terkunci; matikan Mode Performa dulu untuk Liquid.
- Pegas yang memantul jadi teredam penuh (`Motion.damp`), loop dekoratif di Pengaturan tidak dibuat sama sekali (`loopingFloat`).
- Semua fitur tetap aktif; hanya efek berat yang dimatikan. Mati lagi saat Mode Performa dimatikan.

## Efek gelombang kejut (video AirDrop)
- `ui/performance/PerformanceShockwave.kt`: cincin gelombang dari pulau ke seluruh layar (AGSL, Android 13+; Android 12 pakai blur + cahaya), layar blur + redup + cahaya, ikon terdorong bergiliran sesuai jarak.
- Status bar menyingkir sementara (`PerformanceFx.statusBarHidden` -> `StatusBarView.setSlidAway`).

## Status bar
- Pratinjau desain sinyal/Wi-Fi tidak lagi menampilkan ikon lokasi yang menempel.

## Belum diverifikasi
- Tidak dibuild di sini (tanpa Android SDK/jaringan). Jalankan `./gradlew :app:assembleDebug` lalu cek di perangkat.

## Status bar x Dynamic Island (notif)
- Status bar kini hilang tepat saat island mulai melebar (`NoticeWidth` -> `IslandBus.noticeWidening`), bukan saat notif baru masuk. Kembali saat island sudah menyusut ke lebar semula.
- Selama notif tampil, animasi island tanpa overshoot dan tanpa jelly (`Elasticity.NONE`), jadi teks tidak gepeng.
