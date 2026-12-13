# HOISLY — iPhone-style setup, Indonesian, Control Center backdrop fix

## 1. Control Center: the old background no longer "collides" on close
- The blurred backdrop is a picture of the screen from before the shade opened. On close it faded with the
  close spring, so the old picture ghosted over the live app (the TikTok video).
- `ShadeController.wantsOpenState` (compose-observable twin of `wantsOpen`) + `ShadePanel.backdropLife`:
  the moment a close starts, backdrop, dark stand-in and dim leave on their own 70 ms clock
  (`BACKDROP_CLOSE_MS`). A finger drag still follows the expansion, because `wantsOpen` stays true while dragging.

## 2. Setup rebuilt like an iPhone's Setup Assistant
Order: Hello -> Language -> Data & Privacy -> Default Home -> Wallpaper Access -> Icon Look -> Welcome.
- Hello: the handwritten word over the HD wallpaper, "Swipe up to begin" under it. Swipe up or tap to continue
  (left alone it moves on after ~6 s; animations off = instant).
- One fixed backdrop (`OnboardingBackground`, `drawable-nodpi/onboarding_wallpaper.webp`, 1440x2560) under the
  whole flow; steps are transparent pages that slide over it. Dim is light on Hello, deeper on text screens.
- iOS "‹ Back" at the top left of every step after Language; the old progress bar is gone (the iPhone has none).
- New "Data & Privacy" step (information only). "Welcome to Hoisly" is now the LAST screen, with Get Started.
- Settings > Language reuses the same screen on its own black page.

## 3. Indonesian
- `id` added to `locales_config.xml`, flag (`flag_id.xml`), `FLAG_REGIONS`.
- `values-in` is now a full translation (378 strings translated or added, plurals = `other` only).
- New keys (hello hint, back, privacy title/body) added to every language.

## Tests touched
`OnboardingStepsTest`, `LanguageChoiceTest`, `TranslationResourcesTest` updated for the new order and for "in".
Known and NOT caused by this patch: the other languages still lack the `prayer_*` keys, which the existing
translation-parity test would flag for them.

Build verification: not run (no Gradle/Kotlin toolchain and no network in the authoring sandbox).
