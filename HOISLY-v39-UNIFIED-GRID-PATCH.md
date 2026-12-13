# Hoisly v39 patch
- Widget dan ikon sekarang SATU grid: sisi, jarak dari status bar, tinggi baris, jarak vertikal sama persis. Setelan widget terpisah (sisi/top/gap/tinggi baris/"widget ke ikon") dihapus dari UI dan nilai lamanya diabaikan, jadi preset/setup lama tidak bisa membuat ikon bertumpuk lagi.
- Widget 1:1 tidak lagi dipaksa persegi di Home: tepi atas = atas ikon baris pertama, tepi bawah = bawah ikon baris terakhir, kiri/kanan = tepi ikon. (Today tetap persegi.)
- Control Center: backdrop blur + dim penuh sejak awal swipe (ramp 0..14% jadi 0..1,2%; blur window 0..40% jadi 0..3%).
- Glass: rim/glow lebih tebal (HighlightWidth 1.5->3.5dp, strength 1.0->1.7, ambient .12->.32, reflex .55->.8, RimGlow .10->.24, stroke 1->1.6dp).
- Preset menyimpan semua pref (grid, margin, ikon, glass, dll) + layout + foto widget + wallpaper.
Belum di-compile (tidak ada jaringan untuk Gradle); jalankan GitHub Actions dulu.
