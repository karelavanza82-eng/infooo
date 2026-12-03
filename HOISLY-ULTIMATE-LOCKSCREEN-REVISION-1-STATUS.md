# HOISLY Ultimate Lockscreen — Revision 1 Status

Basis: `hoisly-output-v10.zip` (existing project retained; no new app scaffold).

## Changes in this revision
- Wallpaper selection in Lock Screen settings now uses Android Photo Picker (`PickVisualMedia`, image-only) rather than the generic document picker.
- Custom wallpaper decoding now runs on `Dispatchers.IO` and samples the bitmap based on display dimensions with RGB_565 to reduce peak memory use.
- Lock-screen media area now reads actual album artwork, title, artist, playback position/duration, and exposes Previous, Play/Pause, and Next using the existing `MediaRepo` / MediaSession integration.
- Updated the settings note to accurately describe the current status-bar behavior and Android API limitation.

## Confirmed from source inspection
- Existing lock-screen Activity and preference store are present.
- `ShadeService` listens for screen-off/screen-on and attempts to show the lock-screen Activity when the feature is enabled.
- Unlock gesture requests dismissal through Android `KeyguardManager`; it does not bypass PIN, pattern, password, or biometric security.
- Existing launcher, Control Center, Dynamic Island, notification listeners, and media repository files were retained in this revision.

## Not implemented yet
- Four-page horizontal swipe lockscreen (home/music/notifications/editor).
- Full direct-on-lockscreen editor with Apply/Reset/Preview.
- Expanded clock/date font, style, color, placement, and 12/24-hour controls.
- Moving/live/video wallpaper support, crop/zoom controls, wallpaper blur pipeline, and shader synchronization.
- Full lockscreen notification cards (up to six) and their customization.
- Full custom Hoisly lockscreen status bar. Current Activity hides Android's status bar; Android does not expose a supported API for hiding only selected notification icons.
- Full theme/layout/widget/shortcut catalog and the complete test matrix.

## Validation
- ZIP extraction succeeded and the archive was readable.
- `AndroidManifest.xml` parsed successfully as XML.
- Gradle build and unit tests were attempted with `./gradlew :app:assembleDebug testDebugUnitTest --no-daemon`.
- Build did not start: Gradle wrapper could not download Gradle 9.8.1 because `services.gradle.org` was unreachable (`UnknownHostException`). This is an environment/network limitation, not a successful build.
- No APK is included because compilation could not be verified.
