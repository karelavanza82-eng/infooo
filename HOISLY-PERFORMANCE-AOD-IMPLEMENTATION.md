# Performance Island and Lock Screen AOD update

## Performance Mode island
- Updated only the Performance Mode morph geometry to a wider, flatter lens.
- Kept the effect scoped to `PerformanceFx` / `PerformanceTimeline`; the resting Dynamic Island and normal mode are unchanged.
- Added animated lower-glass specular reflections to the performance morph, alongside the existing moving RGB flare and rim.
- Updated the timeline geometry regression test.

## Lock Screen AOD
- Added a persisted `Aktifkan AOD` switch to the Lock Screen settings.
- Double-tap on an empty Lock Screen surface toggles AOD while the setting is enabled.
- AOD composes only the existing Hoisly clock over pure black: no wallpaper, date, lock icon, widgets, music, notifications, shortcuts, or bottom controls.
- The clock uses a white fill while retaining its existing numeral relief/outline.
- A short crossfade transitions between the regular Lock Screen and AOD.
- Disabling the setting exits AOD immediately.

## Validation
- Source changes and regression assertions are included.
- Gradle compilation could not be run in this environment because the wrapper distribution was not cached and network access to `services.gradle.org` was unavailable.
- Device visual verification is still required, especially for the exact reference match and IPS panel black level.
