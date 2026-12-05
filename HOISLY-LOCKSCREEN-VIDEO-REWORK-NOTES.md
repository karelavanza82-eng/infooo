# Lock screen rebuilt from the reference video (FIX4)

Old lock screen (activity, swipe pages, preferences, settings screen) was deleted and rewritten in
`lockscreen/`. External contract kept: `HoislyLockScreenActivity`, `LockScreenPreferences.{init,state,visible,lastLaunch}`,
`SettingsRoute.LockScreen`, the ShadeService wake hook.

## Features (as in the video)
- Long-press = edit mode with Cancel / Done. Cancel restores the values captured when editing began.
- Tap Date, Clock or the bottom row to open its sheet: Date (show, opacity, colour), Font & Color
  (alignment, 6 built-in fonts + imported .ttf/.otf, opacity, colour, size; Edit mode adds Animate, Indicator,
  Vertical, Glass clock, 24-hour, height, vertical/horizontal spacing), Utilities (corner buttons, ring,
  battery, music card, notifications, wallpaper, dim, blur).
- Tall glass clock, vertical (stacked) layout, animated digits, optional colon indicator.
- Flashlight (real torch state), secure camera, swipe up / ring to unlock through KeyguardManager.

## Also in this build
- Control Center backdrop restored to the blurred wallpaper (removed the "screenshot of the app behind" backdrop).
- Cover art for non-official players: `controlcenter/MediaArt.kt` (art URI, YouTube thumbnail from a video id,
  notification large icon). Used by Control Center, lock screen, music widget and the Island.

Not build-verified: no Android SDK where this was written. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`.
