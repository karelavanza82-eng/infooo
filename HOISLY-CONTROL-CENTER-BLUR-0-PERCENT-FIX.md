# HOISLY Control Center — Blur 0% behavior

- The Control Center blur slider now controls backdrop visibility as well as blur strength.
- At exactly 0%, the wallpaper fallback layer is not drawn, so the shade background remains transparent and the real content behind the overlay is visible.
- Above 0%, devices with Android cross-window blur use the configured live blur radius; devices without it use the wallpaper fallback blurred in proportion to the slider.
- The separate panel opacity and background-dim settings remain independent.
- No PIN, notification, Dynamic Island, or Liquid Glass surface geometry/security logic was changed in this patch.

Build verification: not completed; Gradle 9.8.1 could not be downloaded because services.gradle.org was unreachable in the build environment.
