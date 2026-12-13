# Hoisly Lock Screen — Phase 11–15 integration work

This checkpoint is based on the uploaded Phase 10 Customizer source and merges the changes below into that same project.

## Phase 11 — Compile compatibility and editor migration
- Added `LockEditTarget` compatibility enum to the lockscreen model, addressing the unresolved enum name reported by the CI screenshot if a legacy editor source remains in the checkout.
- The Termux update script removes only the stale `LockScreenEditor.kt` file from the lockscreen package before copying the checkpoint; it does not clear unrelated repository files.

## Phase 12 — Customizer behavior
- Style presets continue to update clock style state.
- Cancel restores the settings snapshot captured when the editor was opened.
- Done closes the editor and keeps changes.
- Reset restores default lockscreen values.
- Clock, date, wallpaper and widget controls persist through the existing preference store.

## Phase 13 — Widgets and lockscreen controls
- Added selectable below-clock slot: Weather placeholder, Battery, or Off.
- Battery slot uses Android's battery broadcast state and shows charging status.
- Notification-card count can be selected from 1–6 and is normalized/persisted.
- Left and right shortcut selection supports Off, Flashlight, and Camera.

## Phase 14 — Gestures and visibility
- Preserves long-press to open customization and upward drag to invoke Android's secure dismiss-keyguard request.
- Unlock hint visibility is now controlled by the editor toggle.
- Shortcuts remain independently toggleable.

## Phase 15 — Integration and verification
- Added unit tests for preference normalization and notification-limit safety.
- CI workflows request Android API 37 platform package to match compileSdk/targetSdk.
- Source/archive checks are run for this checkpoint. Android Gradle compilation is not certified in this environment because Android SDK/Gradle dependencies are not available offline.

## Known limitation
- Weather slot is still a placeholder, not a live weather provider. The phase work does not claim live weather data or device testing.
