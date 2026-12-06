# Patch: depth solid + tile zoom
- lockscreen/LockWallpaperInstaller.kt, LockScreenSubjectLayer.kt: SubjectSolidify.close() menutup celah kabut/lubang di mask depth (gap horizontal, area di bawah puncak, lubang tertutup); PNG manual: alpha dikeraskan (>=12 jadi 255). Setelah update, pasang ulang wallpaper agar depth dibuat ulang.
- controlcenter/TileZoom.kt (baru): panel zoom per tile (tumbuh dari posisi tile). Bluetooth = daftar perangkat, Senter = tombol + kecerahan (Android 13+), lainnya = switch + aksi + pengaturan lanjutan. Memakai modifier glass() jadi otomatis Liquid/Frosted sesuai setting.
- Glass.kt, PresetCanvas.kt, ShadePanel.kt: semua tile (circle, pill, cluster konektivitas) memakai zoom; dialog lama dihapus.
- Belum dibuild di sini (tanpa jaringan): jalankan CI/gradle untuk cek kompilasi.

# Patch: pengaturan jam terpisah (normal / iOS Duo)
- StatusBarPreferences: set baru clockDuoScale / clockDuoPadding / clockDuoVerticalOffset / clockDuoWeight (jam saat Mode iOS Duo). Upgrade: ukuran, posisi vertikal, dan ketebalan Duo mengikuti jam lama, jadi tampilan tidak berubah.
- StatusBarView: ukuran dan posisi vertikal jam di-blend antara set normal dan Duo saat animasi morph. Di Duo, "Jarak ke ikon" mengatur jarak jam ke lingkaran baterai (22 = jarak lama).
- StatusBarSettingsScreen: dua bagian, "Jam · Mode normal" dan "Jam · Mode iOS Duo", masing-masing ketebalan, ukuran, jarak, posisi vertikal. Pratinjau ikut mode yang sedang digeser.

# Patch: zoom untuk kecerahan, volume, dan pemutar musik
- TileZoom.kt: ZoomKind (Tile, Brightness, Volume, Media). Kecerahan/volume = slider vertikal besar + tombol auto brightness / senyap. Musik = artwork, seek bar, prev/play/next, Output media.
- Controls.kt VerticalSlider: parameter onLongPress (tekan lama tanpa menggeser; geser tetap mengubah nilai, tap ikon tetap toggle).
- ShadePanel.kt Sliders, Glass.kt IosMediaCard, MediaPlayer.kt MediaCard: tekan lama membuka zoom.
- Belum ada: tombol Dark mode di zoom kecerahan (butuh izin khusus).

# Patch: sisa garis jam di bawah kabut
- LockScreenSubjectLayer.kt: layer depth sekarang menutup 10dp di bawah kotak jam (bevel/bayangan digit melewati batas kotak, itu garis tipis yang terlihat).
- SubjectSolidify.growFog(): kabut/awan pucat di sekitar objek ikut jadi bagian objek (tumbuh dari objek lewat piksel pucat, maks ~13% lebar). Pasang ulang wallpaper agar depth dibuat ulang.

# Patch: depth tetap di tempat + zoom halaman musik
- LockScreenRoot.kt: mode "follow" sekarang = layer depth (wallpaper hasil remove) TIDAK ikut bergeser dan tidak memudar saat swipe; hanya jam, notifikasi, widget yang naik. Teks pengaturan diganti jadi "Depth tetap di tempat (tanpa memudar)". Nama pref tetap "follow" agar pengaturan lama aman.
- MusicPageUi.kt: kartu musik halaman Music (portrait + landscape) dan baris konektivitas kini membuka zoom saat ditekan lama.
