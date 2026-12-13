# Strip & Recent Apps settings update

- Added a dedicated `Strip & Recent Apps` entry to the main Hoisly settings list.
- Exposed Control Center strip enablement, length, and opacity without hiding them behind an advanced expander.
- Exposed Recent Apps strip enablement, iOS-style switcher toggle, length, opacity, and position.
- Exposed the landscape strip behavior toggle.
- Kept the existing Control Center panel appearance and geometry settings on the same vertically scrolling settings page.
- Reused the existing `ControlCenterPreferences` persistence and `ShadeService` observers; no strip gesture or service behavior was rewritten.

Build verification: not completed in this environment because Gradle distribution download was blocked by unavailable network access.
