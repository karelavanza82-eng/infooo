# Control Center: real-time system blur + bouncy shortcuts (merged with onboarding patch)

## Merged
- `hoisly-ios-onboarding-patch.zip` is applied on top of Hoisly-v33 (onboarding screens, FactorySetup, default_setup.json,
  strings en/in/ru, and the ShadePanel/ShadeController entrance bounce). Everything is in this one project.

## Background blur (no accessibility screenshots any more)
- The blur is now ONLY the system window blur (`FLAG_BLUR_BEHIND` + `blurBehindRadius`) on the shade window.
  The compositor blurs the real screen behind it every frame: TikTok, a video, Home, anything. Real time, no capture.
- Strength = the existing Control Center "Kekuatan blur" slider (0..100% -> 0..90 dp). 0% or "Jernih" = no blur.
- The blur grows with the pull (24 steps). Landscape: no blur at stage 1 (status bar only), blur from stage 2.
- Removed from the Control Center path: screenshot capture (`takeScreenshot`), live re-capture loop, CPU-blurred picture,
  wallpaper stand-in and wallpaper cover. The wallpaper is never drawn behind the shade again.
- `ShadeBackdrop.kt` is now tiny: tone state + diagnostics. Text tone stays on the white "dark material" like iOS;
  "Gelapkan latar" keeps it readable over bright apps.
- The island-close app snapshot loop (separate feature) is untouched.
- Needs the phone to allow window blur (not battery saver, "Disable window-level blur" developer option off).
  The settings footer shows "blur jendela sistem AKTIF / MATI".

## Tile entrance (changed: fade-in only, no bounce)
- The tile entrance is now a plain 220 ms fade-in (tiny stagger). The panel's own bounce (`kick`) is switched off too.
- On open, if system window blur is off, the service tries `settings put global disable_window_blurs 0` (WRITE_SECURE_SETTINGS or Shizuku).

## (old notes) Bouncy shortcuts / tiles
- New `TileBounce.kt`: `Modifier.tileBounce(order, pageId)`. Each tile springs in (scale 0.45 -> overshoot -> 1, small rise,
  fade-in), staggered 26 ms per tile, damping 0.34 (several visible bounces).
- Replays on every open of the Control Center (`ShadeController.openPulse`) and whenever a page becomes current
  (swipe between Tiles / Shortcuts / Settings).
- Applied to wide tiles, round tiles, connectivity block, media cards, sliders and every shortcut row; landscape blocks
  now use ease-out-back. Respects the system animator scale (off = no animation).

## Not verified
- Not built or run here (no Gradle / Android SDK in this environment). Run `./gradlew :app:assembleDebug` first.
- Tile glass no longer samples a screenshot: tiles are a translucent frosted veil over the live blurred screen.

## Wallpaper bait (Home only)
- Window blur off + Home (or Hoisly) in front: the blurred wallpaper is drawn behind the shade and the tile glass is made from it.
- Over any other app it is never drawn. With working window blur it is not drawn either.
