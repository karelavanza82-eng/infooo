# HOISLY Lock Screen Simplification Patch

Changes in this patch:
- Long-pressing the lock screen no longer opens the full-screen customization Studio.
- Removed the Studio entry point from Lock Screen settings.
- Replaced the broad visual customization controls with one vertical clock-position slider (0–120 dp).
- Kept wallpaper selection and Lock Screen preview.
- Added wallpaper-sampled adaptive clock tint for the main glass clock: it derives a hue from the selected wallpaper and chooses a contrasting light/dark value.
- Preserved PIN settings and the existing lock-screen unlock path.

Build status: source archive updated; Gradle build could not be run in this environment because services.gradle.org could not resolve (network/DNS unavailable). Build and device verification are still required.
