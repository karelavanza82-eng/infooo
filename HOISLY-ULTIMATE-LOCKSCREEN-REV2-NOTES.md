# HOISLY Ultimate Lockscreen — Revision 2

## Implemented in source
- Added a four-page horizontal pager: existing lockscreen, music, notifications, and lockscreen editor.
- Music page uses the existing `MediaRepo` / Android MediaSession data and real media artwork, with transport controls and live position display.
- Notifications page reads the existing `NotifListener` flow, shows at most six cards (configurable 1–6), and offers open/dismiss actions without changing Android's actual notification limit.
- Added lockscreen editor controls for clock style toggle, clock size, 12/24-hour display, clock tint presets, wallpaper dim/blur, notification card style/count, music card style, and theme selection.
- Settings persist through `LockScreenPreferences` SharedPreferences and update the lockscreen reactively.
- Added a system Live Wallpaper chooser entry point. This delegates actual live wallpaper playback to Android; it does not claim to render arbitrary video/live wallpaper inside the Hoisly activity.
- Wallpaper blur is applied to the selected wallpaper bitmap at render time; Photo Picker and sampled background-thread bitmap decoding remain in place.
- Android Keyguard remains responsible for PIN, pattern, password, swipe and biometrics.

## Not implemented / device-dependent
- Arbitrary video wallpaper rendered inside Hoisly's lockscreen is not implemented.
- Android's live wallpaper chooser changes the system wallpaper; embedding all third-party live wallpapers as a Hoisly lockscreen surface needs a separate WallpaperService integration and per-device validation.
- Notification cards require the user to have granted Notification Access to Hoisly. This patch does not bypass or silently grant that permission.
- Exact status-bar icon filtering is not exposed through ordinary public Android APIs; this patch does not add a hidden/system-level workaround.
- Drag-to-position editor, crop/zoom handles, notification typography/layout presets, and arbitrary font packs remain future work.

## Validation
- Source-level delimiter checks completed for the three modified Kotlin files.
- Attempted `./gradlew :app:compileDebugKotlin --no-daemon`; Gradle could not download Gradle 9.8.1 because `services.gradle.org` could not resolve (`UnknownHostException`).
- Therefore Kotlin compilation, unit tests, APK generation, emulator/device behavior, restart behavior, RAM, and battery tests are **not verified**.
