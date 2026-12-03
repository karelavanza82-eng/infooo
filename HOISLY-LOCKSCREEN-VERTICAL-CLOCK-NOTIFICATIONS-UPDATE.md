# HOISLY Lockscreen — Vertical/Horizontal Clock & Notification Expansion

## Changes in this source update
- Added clock arrangement preferences: stacked default (minutes below), horizontal (`HH:mm`), and minutes above.
- Kept vertical scaling and raised its configurable maximum to 400%.
- Expanded clock size range to 200%.
- Added inline editor controls for clock arrangement and vertical length.
- Main lockscreen notification list now displays every active notification when expanded; no fixed five/six-card truncation is applied by the lockscreen.
- Collapsed notification preview shows two cards; swiping up on its header expands the panel. The expanded list is a vertically scrollable LazyColumn.
- Unlock swipe is restricted to the lower screen area so notification scrolling is less likely to trigger unlock.
- Removed the old six-card limit from the legacy notification page/preferences.

## Important limitations / verification
- “Unlimited” means HOISLY does not impose an artificial card-count cap; Android itself controls which notifications remain active and accessible to NotificationListenerService.
- The app still requires Notification Access permission.
- Clock and notification changes have not been build-verified in this environment: Gradle wrapper download failed because `services.gradle.org` was unreachable. Run `./gradlew :app:compileDebugKotlin` in an environment with network access before producing an APK.
- Device testing is still required for gesture arbitration, layout fit on different screen sizes, and lockscreen behavior on the target TECNO device.
