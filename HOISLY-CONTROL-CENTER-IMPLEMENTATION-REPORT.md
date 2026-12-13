# Hoisly Control Center — implementation pass

Date: 2026-12-03

## Source baseline

Applied changes directly to the supplied Hoisly project tree. No new Android project, HTML, or WebView was created. Existing launcher, tile repository, MediaSession integration, wallpaper source, and settings models were retained.

## Files changed

- `app/src/main/java/com/hoisly/launcher/controlcenter/Glass.kt`
  - Routes Control Center Liquid and Frosted surfaces through the shared Hoisly glass renderer.
  - Reduces tile-body tint to low-alpha state contrast; active tiles no longer paint an opaque white interior.
  - Keeps the shared renderer responsible for wallpaper sampling, edge highlight, and glass depth.
  - Removes the separate flat frosted-body path from the active surface rendering route.
- `app/src/main/java/com/hoisly/launcher/controlcenter/PageSwipe.kt`
  - Replaces horizontal Control Center page-swipe recognition with vertical recognition.
  - Down advances, up returns; uses touch slop, directional dominance, distance threshold, and velocity flick detection.
  - Continues to respect registered gesture-exempt controls and multi-touch.
- `app/src/main/java/com/hoisly/launcher/controlcenter/ShadePanel.kt`
  - Orders pages as Main → Connectivity → Music → Settings.
  - Replaces page crossfade with vertical spring/opacity transitions.
  - Leaves the settings page's vertical scrolling to the settings page rail instead of hijacking it.
  - Keeps the existing single wallpaper/glass source and backdrop pipeline.
- `app/src/main/java/com/hoisly/launcher/controlcenter/MusicPageUi.kt`
  - Marks the landscape music information scroll surface as gesture-exempt so page navigation does not steal its scroll.
- `app/src/main/java/com/hoisly/launcher/controlcenter/ShadeController.kt`
  - Uses a soft spring for programmatic open/close as well as the existing spring-based drag settle.

## Verification

- Archive extraction: passed.
- Source inspection of the shared glass renderer, Control Center page composition, media page, and shade controller: completed.
- Gradle unit-test/build attempt: blocked before Gradle could start. Wrapper attempted to download Gradle 9.8.1 from `services.gradle.org`, but the environment has no DNS/network access (`UnknownHostException`).
- No APK was generated.
- No device/emulator runtime test was possible; 60 FPS, visual transparency, touch arbitration, media playback, and lifecycle behavior remain unverified on TECNO POVA 5 / Android 14.

## Scope and known gaps

- The supplied source currently has four Control Center pages: Main, Music, Connectivity, and Settings. This pass reorders them to Main, Connectivity, Music, Settings. A distinct Additional Controls page was not added because the existing source does not expose a separate page model/screen for it; existing extra tiles remain available through the existing tile layout/editor.
- The notification shade remains a separate horizontal side-pager; only Control Center's page navigation was changed to vertical.
- Connectivity and Settings remain subject to Android's existing API/permission restrictions. No privileged system controls or unsupported permissions were introduced.
- The requested full device test matrix, screenshot/video parity review, and Release APK signing/build are not claimed as completed.
