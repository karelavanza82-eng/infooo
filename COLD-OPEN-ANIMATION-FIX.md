# Cold (first) open animation fix

Symptom: the first open of an app (no picture of it seen yet) looked like it had no animation: a near-black rectangle, then the app.

Causes and fixes:
1. No-picture card was `lerp(color, Black, 0.8/0.85)` (almost black) and the icon dissolved early.
   Now the card keeps the icon colour (`lerp(color, Black, 0.3)`) and the icon stays on it for the whole motion
   (`AppTransition.kt` Signature, `AppMotionStyles.kt` Flagship). Open/close style still follows the Hoisly settings.
2. Live open started the app on the main thread BEFORE the card moved, freezing the card during a cold start.
   Now the card starts first (`CARD_HEAD_START_MS`), the app is started on IO (`MainActivity.liveOpen`).

Build NOT run here (no Gradle/network): build with GitHub Actions and test on the phone.

## Update: always animate, remember the app's home picture
- First open (no picture yet): icon-coloured Hoisly card (always animates, regardless of Recents).
- The picture of the app's home page is taken by the service about 0.2-0.9 s after the app settles (`SPLASH_FALLBACK_MS` 2500 -> 900) and kept in memory.
- It is no longer thrown away when the app leaves Recents (`MainActivity.launchThroughSurface`), so every later open
  uses the same picture and never waits for the app to load again.

## Update: instant start (LaunchFx.enabled = false)
Live open prepared a screenshot + overlay window before the first moving frame (~0.3-0.5 s "stuck").
It is now off by default: Home's own surface animates from the tap itself, with the app's saved picture
(or the icon-coloured card on the first open). Rapid taps on several icons animate at once.
