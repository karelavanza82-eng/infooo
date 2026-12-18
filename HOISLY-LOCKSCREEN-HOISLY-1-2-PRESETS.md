# Lock screen: Hoisly 1 / Hoisly 2

## What changed
- The lock screen now has exactly two presets in its picker: **Hoisly 1** (the old default, renamed from "iOS Glass") and **Hoisly 2** (new).
  The old ColorOS presets stay in code but are not offered anywhere on the lock screen.
- **Hold the lock screen** to open the picker (replaces the "Collections" screen idea): both presets are shown side by side on the
  user's wallpaper with the real time. Swipe to choose, tap a card to use it, or tap **Customize** to use it and open the existing
  lock-screen editor. The title text is `lock_picker_title`.
- **Hoisly 2**
  - Clock stacked: `02` over `27`, same Hoisly clock font and the same glass renderer as Hoisly 1.
  - Clock block sits between the date and the bottom row: left edge 20 %, right edge 50 % of the width (the sketch's lines).
  - No notifications, no notification feed, no music card (the music capsule between torch and camera stays, but does not turn into a card).
  - The old bottom widgets (battery strip, Spotify / TikTok) are gone from the bottom; the Spotify and TikTok logos sit in the two
    circles (centres 72 % / 89 % of the width, 28.5 % of the height) and the device battery widget in the box (61.5 %–92 % wide, 35 %–45.5 % high).
  - Depth effect, clock look (glass / silver), colour, thickness, resize handle, position slider and the wallpaper picker all work as before.
- Each preset remembers its own clock size, thickness and position (`altClock*` fields, swapped by `LockScreenPreferences.withPreset`).
- The Notification Center always keeps the Hoisly 1 look (it needs notifications), and its settings list does not offer Hoisly 2.

## Files
- `lockscreen/LockScreenHoisly2.kt` – layout fractions, stacked clock, right-side widgets.
- `lockscreen/LockPresetPicker.kt`, `lockscreen/LockPresetThumbs.kt` – the picker and the miniatures.
- `lockscreen/LockScreenRoot.kt` – wiring (hold gesture, stacked branch, no feed / old bottom widgets in Hoisly 2).
- `LockScreenPreferences.kt`, `LockScreenPresets.kt`, `LockMusicCapsule.kt`, `LockScreenWidgets.kt`, `NotificationCenter*.kt` – small changes.
- `strings.xml` in every locale: `lock_picker_title`, `lock_picker_customize`.

## Not verified
Gradle could not run where this was written (no network), so `./gradlew :app:compileDebugKotlin` and the unit tests
(`LockPresetTest`) still have to be run. Check on the device: layout on other screen sizes, the hold gesture next to the
existing gestures, and the clock proportions of Hoisly 2.
