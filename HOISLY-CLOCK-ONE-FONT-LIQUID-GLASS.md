# Jam lockscreen: 1 font + liquid glass timbul

## Font
- Roboto Flex dihapus total: objek FlexClock, sentinel FLEX_CLOCK_FONT, assets/fonts/RobotoFlex.ttf, RobotoFlex-OFL.txt.
- CLOCK_FONT_IDS sekarang hanya "original" (font bawaan Hoisly hoisly_lock_clock). Pilihan lama "flex" yang
  tersimpan otomatis kembali ke "original".
- Panel Font & Color: pemilih font disembunyikan (cuma ada 1 font).

## Kaca timbul (mengikuti res/raw/liquid_digit_glass.agsl dari Liquid Glass Lock)
- Jam lockscreen / Notification Center / Hoisly 2 SELALU memakai renderer kaca SDF (API 33+), bukan lagi
  "transparan + outline". Mode Silver dan toggle Kaca/Silver dihapus dari editor.
- Shader disamakan dengan referensi: cahaya kiri-atas, SHADE 0.06, SPECULAR 0.45, SHININESS 16, FRESNEL 0.40,
  chroma (pecah warna) 0.18, bevel melingkar + refraksi dari dalam.
- Bevel dilebarkan 70% -> 92% dari setengah tebal goresan supaya angka terlihat gemuk/timbul.
- Default Transparansi 0.70 -> 0.55 (badan kaca sedikit lebih berisi), prefs file baru hoisly_clock_glass_v3.
  Slider Transparansi / Tepi / Refraksi di editor tetap bisa diatur.

BELUM DIKOMPILASI di sini (tidak ada Gradle/Android SDK). Build lewat GitHub Actions / Android Studio.
Di bawah Android 13 (API 33) shader AGSL tidak tersedia, jadi tampilannya jatuh ke fallback lama.
