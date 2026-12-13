# Mode Performa (Performance Mode)

## Pengaturan
- Layar utama > tombol **Edit** > menu **Mode Performa** (baris terakhir, dengan saklar on/off). Disimpan di `SettingsState.performanceMode` (`performance_mode`). Baris lama di Pengaturan sudah dihapus. Menu menutup setelah saklar diubah supaya efek terlihat.

## Saat aktif
- Kaca selalu Frosted (`SettingsState.effectiveGlassMode`), dipakai di home, Control Center, lockscreen, dan tilt sensor (mati otomatis). Di Kaca & Blur gaya kaca terkunci; matikan Mode Performa dulu untuk Liquid.
- Pegas yang memantul jadi teredam penuh (`Motion.damp`), loop dekoratif di Pengaturan tidak dibuat sama sekali (`loopingFloat`).
- Semua fitur tetap aktif; hanya efek berat yang dimatikan. Mati lagi saat Mode Performa dimatikan.

## Efek saat Mode Performa dinyalakan (3 tahap, satu jam yang sama)
Semua tahap dibaca dari satu jam `PerformanceFx.elapsedMs`; waktunya ada di `PerformanceTimeline` (fungsi murni, ada unit test).
1. **Morph pulau (0-2,6 dtk)** - `akira/island/island/PerformanceIslandBlob.kt`: pulau berubah jadi bentuk lonjong besar (lebih lebar ~30%, lebih tinggi ~2x, sudut hampir elips) dengan pita cahaya warna-warni di tepi bawah, seperti video pertama. Tanpa pantulan.
2. **Sedot (1,3 dtk)** - `ui/performance/PerformanceShockwave.kt`: semua isi layar (ikon, widget, dock) ditarik ke pulau lewat shader AGSL; bagian yang jauh menyusul belakangan. Status bar ikut tersedot (`StatusBarView.applyBarTransform`), paling akhir.
3. **Gelombang (1,3 dtk)** - layar dilempar balik ke bawah: yang dekat pulau kembali duluan, cincin gelombang mendorong isi ke luar, blur dan cahaya mereda. Pulau menyusut kembali jadi pil. Status bar kembali paling awal.
- Android 12 (tanpa AGSL): layar menyusut ke pulau dengan blur dan cahaya sederhana.
- Mengikuti skala durasi animasi sistem (skala 0 = efek dilewati).

## Status bar
- Pratinjau desain sinyal/Wi-Fi tidak lagi menampilkan ikon lokasi yang menempel.

## Belum diverifikasi
- Tidak dibuild di sini (tanpa Android SDK/jaringan). Jalankan `./gradlew :app:assembleDebug` lalu cek di perangkat.

## Status bar x Dynamic Island (notif)
- Status bar kini hilang tepat saat island mulai melebar (`NoticeWidth` -> `IslandBus.noticeWidening`), bukan saat notif baru masuk. Kembali saat island sudah menyusut ke lebar semula.
- Selama notif tampil, animasi island tanpa overshoot dan tanpa jelly (`Elasticity.NONE`), jadi teks tidak gepeng.
- Notif pesan tidak lagi memicu `SwallowFx.pulse()` (pelebaran 60% + pegas) - itu penyebab teks gepeng dan memantul. `SwallowFx` hanya dipakai saat aplikasi ditutup.
- Status bar bergeser ke tepi dengan kurva halus (`PathInterpolator`, 520 ms keluar / 640 ms masuk, tanpa overshoot) sambil memudar, bukan sekadar bergeser.
