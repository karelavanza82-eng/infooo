# Hoisly v51 — Liquid Glass Clock + Blur Strength Patch

## Changes
- Lock Screen primary clock now requests Liquid Glass locally, independently of the Home/Control Center Frosted/Liquid selector and Performance-mode effective mode.
- Lock Screen primary clock always uses the crisp raised silver digit finish; the old clock-look toggle no longer changes that clock.
- Added persistent `glassBlurStrength` (0..1) to launcher settings.
- Added a percentage slider in Glass settings under Liquid mode, separate from tint/opacity and refraction.
- The Liquid Glass shader now blends between the sharp wallpaper and the pre-blurred body according to the selected percentage.
- Increased the pre-blurred Liquid body radius so the upper end of the slider has a clearly visible frosted background.
- Propagated the blur setting to Lock Screen and Notification Center glass styles.

## Validation
Source-level edits completed. Gradle compilation could not be run in this environment because the Gradle 9.8.1 distribution could not be downloaded (network DNS unavailable). Build and install-test with GitHub Actions/Termux before daily use.
