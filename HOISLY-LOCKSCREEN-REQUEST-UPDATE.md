# HOISLY Lockscreen Update

- Clock now supports a wider size range, vertical height scaling (100–250%), font weights (Regular/Medium/Bold), and vertical alignment (Top/Center/Bottom).
- Long-pressing the lockscreen opens an in-place editor dialog. Clock controls open as a nested panel and update the live preview without navigating to Settings or using horizontal swipe pages.
- Notification cards are rendered directly on the lockscreen in a vertical stack (up to five), rather than on a swipe-left page. Notification access must be granted to HOISLY in Android settings.
- Camera shortcut tries the standard camera capture intent, then the Android camera app category.
- Flashlight continues to use CameraManager and requests CAMERA permission if needed.
- Device PIN, pattern, and biometrics remain Android Keyguard credentials. This launcher lockscreen intentionally does not store or replace the device PIN; Android's secure keyguard remains responsible for authentication.

Build verification: Gradle compilation could not be completed in this environment because the Gradle 9.8.1 distribution could not be downloaded (network/DNS unavailable). Run `./gradlew :app:compileDebugKotlin` in a connected build environment before installing.
