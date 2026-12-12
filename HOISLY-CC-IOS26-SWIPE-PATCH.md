# HOISLY patch - Control Center iOS 26 (swipe kanan, blur real-time, status bar ikut panel)

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Gradle/Kotlin + jaringan di lingkungan penulisan).
Build lewat GitHub Actions, lalu tes. WAJIB matikan lalu nyalakan lagi layanan aksesibilitas Hiosly (izin baru: canPerformGestures).

## 1. Layout sama seperti foto (iOS 26)
- `CcPresets.kt`: preset halaman utama diganti: blok konektivitas 2x2 + Now Playing di atas, rotation lock + screen mirroring,
  pill Fokus (dnd), slider kecerahan + volume (tinggi 132), baris bulat senter/timer/kalkulator/kamera, lalu QR.
- Tombol konektivitas aktif sekarang berwarna (Wi-Fi/BT biru, dst.) dengan ikon putih (`PresetCanvas.kt`).
- Penyimpanan susunan tile diberi versi (`_v2` di `TileLayout.kt`) supaya susunan lama tidak mengacak slot baru.
- Tes `CcLayoutTest` disesuaikan.

## 2. Latar transparan real-time
- Window blur lintas-window (`FLAG_BLUR_BEHIND`) tetap dipakai: blur memakai isi layar sungguhan tiap frame.
- Tile glass TIDAK lagi mengambil sampel wallpaper (`LocalGlassSource` = null): tile transparan murni di atas latar asli.
- HP tanpa cross-window blur: latar = screenshot layar sesaat sebelum panel dibuka (`ShadeBackdrop.snapshot`), baru wallpaper sebagai cadangan terakhir.

## 3. Swipe Control Center + strip
- Strip swipe Notification Center sekarang hanya SETENGAH KIRI atas layar. Setengah KANAN = strip swipe Control Center baru (`HoislyCcSwipe`).
- Tarik ke bawah dari kanan: panel mengikuti jari 1:1 (gain 1,25), lepas -> spring settle. Animasi panel (alpha/skala/geser + blur) mengikuti jari.
- Strip tap lama (garis di bawah status bar) tetap ada; ketukan di area tumpang tindih diteruskan ke tombol itu.

## 4. Strip tidak menutupi aplikasi
- Ketukan / gesekan di strip yang BUKAN tarik-ke-bawah diputar ulang ke aplikasi di bawahnya lewat `dispatchGesture`
  (strip dibuat tidak-tersentuh sesaat). Perlu `canPerformGestures` di `accessibility_config.xml` dan `cc_accessibility_service.xml`.

## 5. Status bar pindah ke atas Control Center
- Panel punya baris status sendiri (operator, Wi-Fi, baterai) yang ikut bergeser bersama panel (`IosStatusRow` di `ShadePanel.kt`).
- Bar overlay yang tetap di atas layar disembunyikan saat CC ditarik/terbuka (`StatusBarStore.controlCenterShown`), muncul lagi saat CC tertutup.

## 6. Indikator geser / persentase
- Knob `IosSlider` (Pengaturan) dan `GlassSlider` (panel CC) sekarang bentuk bulatan saklar Hoisly (37 x 24 dp, bukan lingkaran sempurna),
  melar elastis x1,55 saat disentuh/digeser, sama seperti saklar.

## File
UBAH  controlcenter/{CcPresets,PresetCanvas,ShadePanel,ShadeService,ShadeBackdrop,GlassControls,TileLayout,ControlCenterPreferences}.kt,
      statusbar/{StatusBarOverlay,StatusBarPreferences}.kt, ui/settings/SettingsControls.kt,
      res/xml/{accessibility_config,cc_accessibility_service}.xml, test/.../CcLayoutTest.kt
BARU  HOISLY-CC-IOS26-SWIPE-PATCH.md

## 7. Rail halaman kanan
- Ikon rail sekarang hati, musik, sinyal, pengaturan (mengikuti foto); fungsi halaman tidak berubah.
