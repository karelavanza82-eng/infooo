# Hoisly v39 patch
- Widget dan ikon sekarang SATU grid: sisi, jarak dari status bar, tinggi baris, jarak vertikal sama persis. Setelan widget terpisah (sisi/top/gap/tinggi baris/"widget ke ikon") dihapus dari UI dan nilai lamanya diabaikan, jadi preset/setup lama tidak bisa membuat ikon bertumpuk lagi.
- Widget 1:1 tidak lagi dipaksa persegi di Home: tepi atas = atas ikon baris pertama, tepi bawah = bawah ikon baris terakhir, kiri/kanan = tepi ikon. (Today tetap persegi.)
- Control Center: backdrop blur + dim penuh sejak awal swipe (ramp 0..14% jadi 0..1,2%; blur window tetap seperti semula (jalur berat)).
- Glass: liquid glass Hoisly TIDAK diubah. Glow tebal hanya di Control Center (glassShine, dicache per ukuran).
- Preset menyimpan semua pref (grid, margin, ikon, glass, dll) + layout + foto widget + wallpaper.
Belum di-compile (tidak ada jaringan untuk Gradle); jalankan GitHub Actions dulu.

## Update: grid ala iOS
- Widget kembali persegi (tidak dipaksa memanjang). Jarak baris default ("Jarak baris" = 15) sekarang = mode iOS: sel kotak (jarak baris = jarak kolom), jadi widget 2x2 persegi sekaligus pas dengan ikon di sampingnya, widget medium/large juga proporsional iOS. Angka lain = manual.

## Update: tombol "Auto Grid iOS"
Pengaturan > Grid: tombol "Auto Grid iOS" mengisi sekaligus 4 kolom x 6 baris, margin samping 3% lebar layar, jarak atas default, sel kotak (jarak baris 15 = mode iOS). Saat "Terapkan" juga mengembalikan ukuran ikon 64dp (100%), teks 12sp, jarak ikon-teks 6dp, label tampil, dan menghapus ukuran khusus Home/Dock/Folder.
