# Hoisly AOD + Dynamic Island capsule merge

- Carried forward the capsule geometry and curved RGB lens changes from the prior Dynamic Island patch.
- AOD now renders weekday + day number + month using the existing LockDate typography.
- AOD reserves the lock glyph's original 22dp + 6dp vertical slot, then uses the same date/clock gaps, top clearance, clock width, and clock height as the normal iOS-glass lock screen. This prevents the date/clock group from jumping upward when the lock glyph is hidden.
- The AOD surface remains pure black and composes no wallpaper, lock glyph, widgets, notifications, music, shortcuts, or controls.
- The custom accessibility status bar is hidden while AOD is active; SystemIconHider is also asked to hide native status-bar slots when WRITE_SECURE_SETTINGS is granted.

Source-only merge. Gradle compilation and physical-device visual verification have not been run in this environment.
