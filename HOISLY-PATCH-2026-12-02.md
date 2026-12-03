# Hoisly patch — 2026-12-02

## Included in this source update
- Added persistent Control Center master switch.
- Added persistent independent Control Center strip switch.
- Turning Control Center off disables its strip through the master gate and closes an already-open panel; re-enabling restores the strip according to its saved independent preference.
- Added a landscape/game-mode switch that hides the Control Center and Recent Apps overlay windows (`GONE`), removing their touch targets instead of only setting the pill alpha to zero.
- Kept Recent Apps independently enabled/disabled when Control Center is switched off.
- Persisted Control Center background dim, background mode and blur intensity preferences, and exposed them in the appearance settings.
- Existing panel scale and X/Y position controls remain available.

## Not claimed as completed
The source update does not yet implement every item in the requested master list. In particular, extra Bluetooth/VPN/headphone/alarm status glyphs, full lock-screen Mix & Match, live wallpaper-backed preset preview, independent clock/font/date/notification style selectors, additional Control Center corner-radius/indicator-color controls, and device-level wake latency validation still need implementation and testing.

## Build verification
`:app:testDebugUnitTest` could not run in this environment because the Gradle wrapper distribution could not be downloaded (`UnknownHostException: services.gradle.org`). Run the GitHub Actions workflow before installing this build.
