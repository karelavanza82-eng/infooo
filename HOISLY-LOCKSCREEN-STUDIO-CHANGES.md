# Hoisly lock-screen studio and keyboard removal

## Changes

- Removed the embedded Hoisly input-method and spell-checker services, their implementation package, keyboard-only assets, language dictionaries, and keyboard-only translation/voice dependencies.
- Removed the small English PIN-screen disclaimer requested for removal. Android remains the authority for device authentication; the Hoisly overlay does not replace Android's keyguard.
- Replaced the lock-screen long-press text/toggle clock customizer with a visual editor that includes a live wallpaper-backed preview, rendered font samples, clock style selection, glass tint swatches, and independent width, height, vertical position, and glass brightness controls.
- Reused Hoisly's existing `GlassClock` path renderer for the large glass clock; the editor does not substitute a generic Android glass component.
- Persisted new width, height, and tint settings in the existing lock-screen preferences with normalization bounds and defaults. Existing preference values migrate automatically by using defaults for the new keys.
- Added the same visual editor entry point to the Lock Screen settings page.

## Boot behavior

Hoisly cannot run before Android itself has powered on and completed booting. The existing `IslandService` accessibility service starts `ScreenStateController` when Android binds that service; it also calls `showIfNeeded` after a service restart. Therefore, automatic Hoisly lock-screen display after reboot depends on the Hoisly accessibility service remaining enabled and the Hoisly lock-screen switch being enabled. Android's own keyguard remains responsible for PIN, pattern, password, and biometrics.

## Verification

- All Android XML files parsed successfully after edits.
- Searches found no remaining references to the removed Hoisly IME service or its removed voice/translation libraries in app source or Gradle dependencies.
- Gradle `:app:assembleDebug` could not run because the environment could not resolve `services.gradle.org` to download the configured Gradle 9.8.1 distribution. The edited source is therefore not claimed to be build-verified or device-tested.
