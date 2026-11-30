# Hoisly Lock Screen Startup + Gallery Patch

- Wallpaper picker now uses Android Photo Picker (`PickVisualMedia.ImageOnly`) so the image selection opens the gallery/photo UI instead of browsing folders.
- The selected URI is still saved as the lock-screen wallpaper preference and a persistable read grant is attempted.
- Camera discovery is deferred until the flashlight is used. This removes a camera enumeration call from lock-screen Activity startup to reduce first-frame delay on slower/vendor Android builds.
- Unlock continues to invoke Android's native keyguard dismissal, keeping the real device PIN/pattern/biometric secure. Hoisly does not implement a fake PIN screen or bypass Android security.

Build validation could not be run in this environment because Gradle 9.8.1 is not cached and network access to services.gradle.org is unavailable. Please run the repository's GitHub Actions build after uploading this source.

Note: ordinary apps cannot reliably replace Android's keyguard or force-launch an Activity at boot on modern Android/HiOS. This patch does not claim to eliminate all startup timing or overlay limitations.
