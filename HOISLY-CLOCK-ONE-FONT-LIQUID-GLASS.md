# Jam lockscreen: 1 font + liquid glass timbul

## Font
- Roboto Flex dihapus total: objek FlexClock, sentinel FLEX_CLOCK_FONT, assets/fonts/RobotoFlex.ttf, RobotoFlex-OFL.txt.
- CLOCK_FONT_IDS sekarang hanya "original" (font bawaan Hoisly hoisly_lock_clock). Pilihan lama "flex" yang
  tersimpan otomatis kembali ke "original".
- Panel Font & Color: pemilih font disembunyikan (cuma ada 1 font).

## Kaca timbul (mengikuti res/raw/liquid_digit_glass.agsl dari Liquid Glass Lock)
- Jam lockscreen / Notification Center / Hoisly 2 SELALU memakai renderer kaca SDF (API 33+). Mode Silver dan
  toggle Kaca/Silver dihapus dari editor.
- Badan kaca: wallpaper di-blur tetap (KLCK_BLUR 0.85), slider Transparansi hanya mengatur selubung putihnya (default 0.75).
- Bevel tipis dengan lebar TETAP (0,63% lebar jam) + height map dihaluskan: tengah goresan rata, tanpa punggungan lancip.
- Shader: SHADE 0.10, SPECULAR 0.35, SHININESS 14, FRESNEL 0.18, chroma 0.18, refraksi 10dp.
- Ketebalan default 0.05 (hanya untuk pengaturan yang belum pernah disimpan; yang sudah ada, geser slider ketebalan).
- Prefs kaca: hoisly_clock_glass_v5.

BELUM DIKOMPILASI di sini. Di bawah Android 13 (API 33) shader AGSL tidak tersedia (fallback lama).
