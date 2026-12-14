# Hoisly v47 — QR Preset Sharing

## What is included

- Share a saved Home setup as a sequence of Hoisly QR frames.
- Scan QR frames live with the rear camera using CameraX.
- Scan a QR sheet or multiple images from the gallery using ZXing.
- Reassemble frames in any order and show progress until the complete preset is decoded.
- Save the QR sheet to `Pictures/Hoisly` or share it with Android's share sheet.
- Import as a new preset, then either save it for later or apply it immediately.

## Share privacy rules

QR presets carry only the Home layout, widget placement, icon-pack selection and appearance settings.

They intentionally do not carry:

- wallpaper;
- widget photos or videos;
- custom icon image files;
- personal quote text/author;
- Android-hosted AppWidget IDs;
- hidden-app lists, custom labels, app-library data, onboarding state, credentials or unknown settings.

Photo widgets arrive without a selected photo so the receiver can choose their own image. Applying an imported QR preset preserves the receiver's existing widget photos, custom icons and wallpaper.

## Reliability and safety

- QR frames are limited to 600 payload bytes and 60 frames per share.
- Camera QR frames rotate every 850 ms to give another phone time to focus.
- Gallery QR sheets use four columns to keep image dimensions and memory use manageable.
- Invalid frame counts, oversized chunks and malformed compressed payloads are rejected.
- Decompression is capped at 6 MB; duplicate frames cannot overwrite an already accepted frame.
- Imported settings use a strict visual-settings allowlist.

## Verification

Added JVM tests for frame round-tripping, out-of-order assembly, frame validation, duplicate protection, private-setting filtering and layout sanitization.

A full Gradle build could not be run in the current environment because the Gradle 9.8.1 distribution was not cached and external network access was unavailable. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` in GitHub Actions or an environment with Gradle network access before publishing.
