# v129f - Jam pakai rumus shader Hoisly + Control Center blur jauh lebih kuat

Status: ditulis tangan, TIDAK dikompilasi/dites di sini (tidak ada Gradle/Android). Build: `./gradlew :app:assembleDebug`.

## Kenapa jam v129e tampak sama
Badan jam SUDAH digambar glass Hoisly (persegi), tapi tampilannya didominasi shader jam sendiri (`LiquidClock`: selubung putih hangat 40 %,
bevel tipis 1 %, sorot sendiri). v129e hanya mengganti angka blur 0.85 -> slider global, perbedaannya nyaris tak terlihat.

## Jam (lockscreen, look "Kaca")
- BARU `lockscreen/HoislyGlyphGlass.kt`: shader AGSL = salin rumus `ui/glass/LiquidGlassShader` (campuran tajam/blur dengan kurva slider yang sama,
  bias tepi + aberasi, tint nada Hoisly, sorot spekular mengikuti LocalGlassLight). Satu-satunya beda: jarak/arah tepi dihitung dari height map
  digit (`GlassHeight`), bukan persegi.
- `LockScreenClock.kt`: jalur glassV2 memakai shader itu bila sumber glass Hoisly punya sharp+body (Android 13+). Blur = `globalStyle.blurStrength`.
  Selubung 40 % dibuang: tint = `glassTone` Hoisly (slider Transparansi tetap menskalakan; default = tint Hoisly apa adanya).
  Bevel digit 10dp (setara tepi tombol Hoisly), refraksi mengikuti slider refraksi global, slider Tepi/Refraksi editor tetap berfungsi.
- Jalur lama (shader jam sendiri) tetap sebagai cadangan bila shader baru gagal dikompilasi atau sumber glass tidak ada. Look "Silver" tidak diubah.
- Tidak ada bayangan jatuh di luar digit (area luar digit memang dihapus aaClip).

## Control Center
- `WallpaperBlur.fromScreenshot(screen, bodyRadius)`; Control Center memakai `CC_BODY_RADIUS = 110` (yang lain 20) untuk body DAN salinan Frosted.
- `ShadePanel.kt`: blur CC = slider global x `CC_BLUR_BOOST` (1.6, jenuh di ~62 %). Slider 0 tetap jernih, slider 100 tetap 100 %.
  Penyebab tile masih tembus di video: pada slider 65 % masih ~12 % gambar tajam yang ikut tampil.
- Tuning cepat: `CC_BODY_RADIUS` (WallpaperBlur.kt) dan `CC_BLUR_BOOST` (ShadePanel.kt).

## Cek kalau hasil kurang pas
- Jam masih datar: lihat logcat tag `HoislyGlyphGlass` (shader gagal) atau `HoislyGlass`; Pengaturan glass harus mode Liquid.
- Jam terlalu bening: naikkan slider Transparansi di editor jam atau opacity glass global.
