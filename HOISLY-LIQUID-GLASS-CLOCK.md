# Jam lockscreen Liquid Glass (meniru foto referensi KLCK iOS Glass)

Hanya jam lockscreen yang berubah. Fitur lain tidak disentuh.

## File
- BARU  app/.../lockscreen/LiquidGlassClock.kt : shader AGSL, bentuk titik dua oval, konstanta bahan kaca.
- UBAH  LockScreenClock.kt : memakai LiquidClock (veil, tint, Tepi, blur frosted dan bevel semuanya di dalam shader).
- UBAH  LockScreenPreferences.kt : ketebalan default 0 (font apa adanya, cocok dengan foto).
- Preferensi kaca pindah ke hoisly_clock_glass_v6 supaya default baru langsung berlaku (Transparansi 0,75, Tepi 0, Refraksi nyala).
- preview-liquid-clock/ : port Python dari rumus yang sama + gambar preview.

## Bahan kaca (diukur dari foto)
- Badan: wallpaper di-blur + selubung putih hangat ~40 %, permukaan rata.
- Cahaya dari kiri-bawah. Sisi menghadap cahaya = garis kilau putih ~3 px di tepi. Sisi membelakangi = gradasi gelap lembut ~10 px.
- Semua tepi punya garis terang 1 px yang sangat tipis. Pembiasan kecil di dekat tepi.
- Titik dua = dua oval, lebih rapat dari titik dua font.

## Slider di panel Font & Color
- Transparansi: selubung putih 0,85 (0) .. 0,25 (1). Default 0,75 = 0,40.
- Tepi: kilau tepi 1x (0) .. 1,8x (1). Default 0 = persis foto.
- Refraksi: pembiasan di dekat tepi.
- Warna: warna pilihan menggantikan putih pada selubung. Untuk tampilan foto pakai warna pertama (default).

## Catatan
- Butuh Android 13 (API 33) ke atas. Di bawahnya jatuh ke jalur lama.
- BELUM DIKOMPILASI di sini (Gradle/Android SDK tidak ada). Build di CI atau Android Studio, lalu cek di HP.
- Preview dibuat dari port Python rumus yang sama, bukan screenshot HP. Blur frosted di HP sedikit berbeda
  karena glass() bawaan Hoisly ikut berperan; atur FROST_FRAC di LiquidGlassClock.kt kalau perlu.
