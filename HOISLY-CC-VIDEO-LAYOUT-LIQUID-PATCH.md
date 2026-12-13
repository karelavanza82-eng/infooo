# HOISLY patch - Control Center ikut video referensi, liquid glass, swipe semua aplikasi

Status: ditulis dan ditinjau manual, BELUM dikompilasi / dites di HP (tidak ada Gradle/Android SDK di lingkungan penulisan).
Build lewat GitHub Actions, lalu tes. Kalau ada error compile, kirim lognya.

## 1. Swipe buka Control Center di semua aplikasi
- Pengaturan baru di "Strip & Recent Apps": Swipe Control Center (on/off), tinggi area swipe, lebar area swipe, tampilkan area swipe (warna biru tipis untuk melihat posisinya).
- Default area swipe 44 dp (sebelumnya ikut tinggi strip Notification Center 24 dp, terlalu tipis). Sisi kanan atas = Control Center.
- Strip lama (garis di bawah status bar) tetap ada.
- Tetap perlu matikan lalu nyalakan lagi layanan aksesibilitas Hiosly (izin canPerformGestures).

## 2. Latar belakang real-time
- Cross-window blur sekarang dipantau terus (listener), bukan dibaca sekali saat service start. Sebelumnya kalau saat start blur sedang mati, latar nyangkut di mode screenshot: telat dan kadang hilang.
- FLAG_BLUR_BEHIND selalu dipasang. Langkah ramp blur 5 -> 10 supaya lebih halus.
- Screenshot cadangan: jeda minimum 400 ms -> 120 ms, dibersihkan saat panel tutup (tidak ada gambar basi), dan gambar di-fade masuk (tidak muncul tiba-tiba).

## 3. Menu cuma 3, tombol + di halaman utama
- Rail kanan: hati (utama), antena (konektivitas), gear (pengaturan). Halaman "music" / shortcut terpisah dihapus.
- Tombol + (garis putus-putus) sekarang slot shortcut kosong pertama LANGSUNG di halaman utama CC (8 slot shortcut di bawah tile). Tombol + kiri atas tetap membuka editor.

## 4. Tile baru sesuai video (tile lama dihapus)
- Kolom kiri: Wi-Fi, Bluetooth, Cellular Data, AirDrop (pill lebar, label + status).
- Kolom kanan: kartu musik + slider kecerahan + volume.
- Baris bulat: rotation lock, kamera, screen recording, scan QR.
- Tiga baris pill: Flashlight/Focus, Recognize Music/Personal Hotspot, Low Power Mode/Airplane Mode.
- Aktif = pill putih susu dengan teks gelap, mati = kaca gelap. Blok konektivitas 2x2 lama tidak dipakai lagi.
- Penyimpanan susunan tile naik ke `_v3` (susunan lama otomatis diabaikan).
- Panel besar saat tekan lama (tile zoom): kaca solid (tidak tembus), halaman di belakang di-blur, Wi-Fi dan Bluetooth jadi daftar ala iOS, teks "panel Internet Android" dihapus.

## 5. Liquid glass di Control Center
- CC memakai mode glass yang sama dengan setting Hiosly: Liquid aktif -> CC liquid (lensa + refraksi), Frosted -> blur.
- Sumber glass sekarang screenshot layar asli di belakang CC (`WallpaperBlur.fromScreenshot`), wallpaper hanya cadangan. Sebelumnya sumbernya null sehingga cuma wash putih tembus pandang.
- Glass tidak tembus: badan tile selalu tinted (gelap berasap saat mati, putih susu saat aktif), fallback tanpa sumber juga solid.
- Shortcut (tombol +, tile aplikasi) tetap blur (tidak liquid) dengan efek kilau putih kaca di pinggir (`glassShine`). Semua tile juga dapat kilau yang lebih halus.

## File
UBAH  controlcenter/{CcPresets,PresetCanvas,ShadePanel,ShadeService,ShadeBackdrop,Glass,TileZoom,TileLayout,ControlCenterPreferences,ControlCenterAppearanceSettingsScreen}.kt,
      ui/glass/WallpaperBlur.kt, test/.../CcLayoutTest.kt
BARU  HOISLY-CC-VIDEO-LAYOUT-LIQUID-PATCH.md
