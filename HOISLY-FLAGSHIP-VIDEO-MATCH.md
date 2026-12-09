# Flagship Glide — rebuilt from the reference video (1001337621.mp4)

Only the **Flagship Glide** open style and the **Flagship Glide** close style changed.
Hoisly Signature and Dynamic Island are untouched.

Files: `ui/home/AppMotionStyles.kt` (rewritten), `ui/home/AppTransition.kt` (easing hookup),
`ui/home/HomeScreen.kt` (blur follows the surface), `ui/settings/PreferenceScreens.kt` (preview uses the same easing),
`test/.../FlagshipMotionTest.kt` (new).

## What the video shows (measured on all 169 frames, 576x1248)
- The window is a **perspective keystone**: top edge narrower than the bottom, same inset on both sides
  (each top corner ~12.2 % of the window height inside the bottom corner). The old version only rotated a flat card.
- Height leads the width. The centre travels from the icon to the screen centre (slow at first, catches up with the size).
- Closing is the exact reverse path (same positions / widths at the same height).
- The icon pops to ~1.4x while the card takes over, and settles back at the end of closing.
- The home blurs quickly (done at ~40 % of the motion) and does not shrink (the video even shows +2 %).
- Pace: open ~330 ms (fast start, soft landing), close ~300 ms (leaves fast, settles into the icon).

## Implementation
- One progress value `g` (0 icon .. 1 full screen) -> closed-form functions (`AppMotion.flagship*`), no tables, no overshoot.
- Drawn with a real projective transform (`Matrix.setPolyToPoly`) so the card / app picture / icon are warped like a surface.
  Pictures are the fill of a rounded rect (bitmap shader): no clip under the transform, no rounding to whole pixels.
- Keystone fades in over the first 20 % and relaxes to a plain rectangle over the last 25 %: lands on the exact full screen.
- Easing: open `cubic-bezier(0.40, 0.53, 0.90, 1)`, close `cubic-bezier(0.17, 0.55, 0.88, 1)` (fitted to frame positions).
- Durations at the default speed: open 340 ms, close 320 ms (the speed slider still scales them).
- Model vs measured frames (TikTok / WhatsApp opens): height exact, centre / widths within ~7 px on a 576 px screen.

Build/tests: NOT run here (no Gradle / network in the authoring environment). Run the GitHub Actions build.
