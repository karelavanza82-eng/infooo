# Hoisly patch — 2026-12-08

- **Animations**: only Hoisly Signature + Flagship Glide (open) and Hoisly Signature + Dynamic Island + Flagship Glide (close) are left.
  Glass Zoom, Spring Pop, Cinematic, Island Liquid, Island Bloom removed. Saved removed styles fall back to Signature.
  Hoisly Signature (`drawHoislySignature`) and Dynamic Island (`drawIslandSuck`) are untouched.
- **Flagship stability** (`ui/home/AppMotionStyles.kt`): curves are now monotone cubic (PCHIP) — the old Hermite curves overshot
  (window/top/centre passed their end value and came back = the jitter); the first segment starts at the real icon (no velocity jump
  after the pop); snapshots/icons are drawn with a float transform instead of rounded integer rects.
- **Strips** (Control Center + Recent Apps): free position now uses the real physical screen; vertical 100% puts the line 1 dp from the bottom bezel.
- **Lock screen no longer wakes the phone**: removed `android:turnScreenOn`, removed the pre-launch on SCREEN_OFF; the lock screen starts
  only on SCREEN_ON (user pressed power). Island "wake for alerts" default is now off.
- **Settings search**: search field at the top of Hoisly Settings (title, subtitle and extra keywords, Indonesian + English).

Not built or run here (no Gradle/network): please run the CI build.

## Recents switcher (follow-up)
- All cards now have the same size. A landscape snapshot (game / video) is turned a quarter turn to fill the card instead of
  making the card wide and short.
- App names show only on the card in front; other cards keep only their icon. The name fades in as a card reaches the front.
