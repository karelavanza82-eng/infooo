# HOISLY Lockscreen Rebuild — Phase 1

## Reference and scope

The implementation was reviewed against the supplied 84.95-second, 1080x2460 reference video. The sampled sequence includes the clock/font/color panel, wallpaper category panel, lock-screen shortcut tabs (Kontrol/Pintasan/Aplikasi), date-format panel, and widget panel.

## Changed files

- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenRoot.kt`
  - Long-press now opens the lock-screen customization editor.
  - The Settings preview/edit signal opens the same editor.
  - The chosen clock tint is now passed to the lock-screen clock renderer instead of always using an adaptive wallpaper tint.
  - The date renderer now uses the selected date pattern.
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenVisualEditor.kt`
  - Added date-format and date-order controls.
  - Added a shortcut editor surface with Kontrol/Pintasan/Aplikasi tabs and working system actions for the controls shown.
  - Added clock style/font, tint, width, height, transparency, glass/solid and time-format controls.
  - Added wallpaper categories and gallery/system-wallpaper actions.
  - The editor sheet now uses HOISLY's `Modifier.glass(..., profile = GlassProfile.Panel)` and the shared glass composition locals.
  - Removed the old behavior that reset clock font/style every time the editor opened.
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenPreferences.kt`
  - Added persistent date-format preference.
  - Expanded accepted clock tint IDs.
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenClock.kt`
  - Added clock tint mappings for the expanded palette.
- `app/src/main/AndroidManifest.xml`
  - LockScreenActivity is no longer forced to portrait and is marked resizable.

## PIN/security boundary

The following files were byte-for-byte verified unchanged against the supplied ZIP:

- `HoislyPinGate.kt`
- `HoislyPinSecurity.kt`
- `UnlockHandoff.kt`
- `ScreenStateController.kt`
- `LockScreenActivity.kt`

No PIN UI, PIN validation, PIN storage, or Android Keyguard authentication code was edited.

## Important incomplete items

This is a first implementation pass, not a claim that every requested feature is finished. The shortcut tabs are present and the built-in system actions shown are callable, but user-selected shortcut assignments are not yet connected to the two persistent lock-screen shortcut slots. The installed-app tab still needs a real in-editor app picker and persistent assignment. Date order/custom text controls are currently editor-local; only the preset date format is persisted and applied to the lockscreen. The wallpaper Foto action is wired to Android's photo picker; Color/Gradien/Cuaca categories still need functional source pickers. Widget options currently expose the existing battery, music and notification sources; weather/calendar widget placement and real forecast fields are not yet implemented. The rainbow swatch currently maps to a representative tint in the clock renderer rather than a multicolor text shader. Exact frame-by-frame animation matching and device-level tests remain outstanding.

## Build verification

A Kotlin syntax pass found no parser errors in the changed Kotlin files. A full Gradle build could not run in this environment: the wrapper could not download Gradle 9.8.1 because `services.gradle.org` was unreachable, and no Android SDK is configured here. Therefore this archive is **not build-verified**. Run from the project root in Termux or GitHub Actions:

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Review any compile output before installing the APK. Do not merge this phase into the production repo until CI passes and the remaining items above are completed.
