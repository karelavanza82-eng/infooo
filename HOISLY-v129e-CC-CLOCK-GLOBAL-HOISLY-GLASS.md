# v129e - Control Center + jam: murni liquid glass Hoisly, blur global

Status: ditulis tangan, TIDAK dikompilasi di sini (tidak ada Gradle). Build: `./gradlew :app:assembleDebug`.

## Control Center
- `controlcenter/Glass.kt` `Modifier.glass`: hanya `ui.glass.glass` (shader Liquid / Frosted Hoisly). Lapisan buatan sendiri
  (`liquidGlassBody`, `liquidGlassEdge`, speculars, edge 1.2dp) DIHAPUS. `glassShine` jadi no-op agar call site tetap compile.
  Tile idle memakai tone default Hoisly (tint Unspecified); tile aktif tetap putih solid.
- `LiquidGlassTile.kt` dihapus.
- `ShadePanel.kt`: `LocalGlassStyle` = `launcherSettings.glassStyle()` (mode, opacity, edge, refraction, blur global).
  Mode CC kini mengikuti mode glass global (sebelumnya dipaksa Liquid).
- `WallpaperBlur.kt`: jalur `deepFrost` (radius 48, saturasi 1.8, terang x1.22, rim ikut blur) DIHAPUS. Body = body Hoisly biasa;
  shader mencampur gambar tajam dan body dengan `blurStrength` global. Blur 0 = tile transparan/jernih, 1 = blur penuh.

## Jam lockscreen
- `LockScreenClock.kt`: `KLCK_BLUR = 0.85` hilang; blur digit = `style.blurStrength` global.
- `LiquidGlassClock.kt`: blur ekstra `FROST_FRAC` jadi 0 dan chain blur dilewati bila 0, jadi tidak ada blur kedua di atas blur Hoisly.
- `LockScreenEditor.kt`: `LockGlassStyle` tidak lagi memaksa blur 100%.

## Catatan
- Mode Frosted (Android 12 / shader gagal) memakai salinan wallpaper ber-blur tetap; slider blur hanya mengatur body Liquid.
- Bevel/pantulan tepi digit tetap dari relief jam (mengikuti kontur digit); bukan blur.
