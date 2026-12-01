# Hoisly lock screen patch

## Notification feed
- Removed the full-screen vertical drag detector that was competing with the notification LazyColumn.
- Kept the unlock swipe on the bottom controls, so vertical scrolling in the notification feed is no longer intercepted.
- Added horizontal swipe-to-dismiss for clearable notifications; non-clearable notifications remain protected.
- The collapsed notification stack still expands into the full scrolling list.

## Wallpaper apply panel
- After choosing an image from the gallery in the lock-screen editor, Hoisly opens its wallpaper settings panel automatically.
- Added a moving wallpaper toggle.
- Added a wallpaper blur slider from 0% to 100%.
- Added the same moving/blur controls to Lock Screen settings.
- Wallpaper settings are persisted in SharedPreferences and restored on next launch.

## Build note
The Kotlin compile task could not be run in this environment because the Gradle wrapper distribution could not be downloaded (network DNS unavailable). Please run `./gradlew :app:compileDebugKotlin` in an environment with Gradle distribution access before shipping.
