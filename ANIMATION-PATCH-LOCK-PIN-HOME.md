# Hoisly unlock motion patch (Lock Screen → PIN → Home)

This patch keeps the existing project architecture and changes animation behavior only.

## Changed
- `app/src/main/java/com/hoisly/launcher/lockscreen/HoislyPinGate.kt`
  - Adds a one-shot authenticated exit transition (170 ms).
  - The PIN surface fades, scales down slightly, and moves upward before calling the existing unlock callback.
  - Prevents additional keypad input while the authenticated exit is running.
  - This stages the hand-off cleanly: PIN exit → existing lock-screen exit → existing Home spring.

## Existing motion path retained
- `UnlockMotion.kt` remains the shared source of lock/home timing and spring curves.
- `LockScreenRoot.kt` continues to run the lock-screen half.
- `UnlockHandoff.kt`, `LockScreenActivity.kt`, and `MainActivity.kt` continue to pass the one-shot hand-off.
- `HomeScreen.kt`, `HomeIcon.kt`, and `UnlockLayers.kt` continue the Home half with the existing row stagger and wallpaper blur/scale matching.

## Verification
The source was inspected and patched, but a Gradle Android build could not be run in this environment because an Android SDK / configured `ANDROID_HOME` is not available. Please run `./gradlew :app:assembleDebug` in Android Studio or an Android SDK-equipped environment.

The animation is designed to reproduce the motion language of the supplied reference, but exact frame-for-frame equivalence cannot be guaranteed without running the app on the target device and comparing a screen recording.
