# Hoisly Dynamic Island — recording and charging indicator patch

Changes are intentionally limited to the Dynamic Island compact presentation:

- Screen recording (`ChronoInfo.screenRecording`) uses a 250 dp compact pill so the reddish-orange recording dot stays at the left with more room, without changing the full-width overlay window or status-bar layout.
- While charging, a 3 dp green status dot is drawn at the right edge of the compact pill. It can coexist with the screen-recording dot.
- The existing Dynamic Island card settings (`cardRecording` and `cardCharging`) remain the controls for these indicators. No settings serialization keys or unrelated launcher features were changed.

Build verification: `:app:compileDebugKotlin` could not be run in this environment because the Gradle 9.8.1 distribution was not cached and network access to services.gradle.org was unavailable. Please run the repository GitHub Actions workflow to verify compilation.
