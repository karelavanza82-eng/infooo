# Hoisly settings simplification and unlock widget animation

## Updated in this source archive

- Home-screen widgets now receive the same unlock spring progress and row stagger as app icons.
- Widget content scales from the unlock start size to its resting size, with matching blur fade, and follows the existing shared `UnlockMotion` curve.
- The PIN gate and existing lock-screen/Home hand-off were retained; no authentication or lock-screen flow was replaced.
- The Settings main page is now a single vertical list. Horizontal appearance carousels and two-column tile groups were removed from the main page.
- Settings entries use a consistent icon + title/subtitle + chevron row, with the existing shared Hoisly glass renderer and glass profiles.
- Existing dedicated settings routes, preference keys, and feature activities remain in place.

## Verification

- Source-level edits were applied to the supplied ZIP.
- A Gradle Android build/device animation test has not been run in this environment. Run `./gradlew :app:assembleDebug` in an Android SDK-equipped environment and test PIN unlock on-device.
- The supplied source does not currently expose a separate Recent Apps settings route/screen. No nonfunctional placeholder row was added; the existing Recent Apps functionality remains where the project currently implements it.
