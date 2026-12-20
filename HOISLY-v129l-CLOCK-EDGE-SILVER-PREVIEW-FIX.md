# v129l
1. Pengaturan Hiosly dikembalikan seperti semula (dialog di ui/settings tidak lagi memakai GlassAlertDialog). Kaca hanya di luar pengaturan.
2. Tepi angka jam bergerigi (LockScreenClock.kt buildGlassHeight): height map 0.5x -> 1.0x (0.75x bila kotak sangat besar) + tepi sub-pixel dari coverage anti-alias. Tanpa outline baru.
3. Jam default = silver glass; pantulan tepi ~2.6x lebih terang, lebih lebar, terpusat di sisi kena cahaya (ambient 0.12 -> 0.03, falloff x1.6), tidak lagi dimatikan saklar "edge". (HoislyGlyphGlass.kt)
4. Warna: veil warna pilihan 0.70 -> 0.80..1.0 (putih benar-benar putih). Slider Terang untuk warna berwarna berhenti di 65 % menuju putih (merah tidak jadi silver). (LockClockFontPanel.kt)
5. Preview layar kunci: blok widget memakai requiredSize 346 dp di kartu ~180 dp sehingga otomatis DIPUSATKAN dan bergeser kiri (baterai terpotong). Sekarang jangkar kiri-atas tepat. (LockPresetThumbs.kt)
