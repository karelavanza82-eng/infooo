# Hoisly Keyboard integration

## What changed
- Added `:keyboard` as an Android library module using the original `qxmcu/ios-keyboard-android` 1.6.3 source tree.
- Registered its InputMethodService as **Hoisly Keyboard**.
- Kept the existing Hoisly application id (`com.hoisly.launcher`) and all existing launcher code.
- Kept Gboard and every other installed IME available: this module adds an IME and does not replace or disable Android's other keyboards.
- The keyboard implementation is kept under its original `org.iosclone.keyboard` namespace to avoid Kotlin package collisions with Hoisly.
- Keyboard settings activity is internal to the Hoisly package and is not registered as a separate launcher app.

## User selection
Android controls which IME is active. The user can enable Hoisly Keyboard in Android Settings > System > Keyboard > On-screen keyboard (wording varies by OEM), then choose Hoisly Keyboard or Gboard from the system keyboard picker.

## Build status
This source integration has been statically assembled and checked for ZIP integrity and manifest XML well-formedness. It has **not** been compiled or installed in this environment because an Android SDK/Gradle installation is not available here. Run `./gradlew :app:assembleDebug` in an Android SDK-enabled environment before treating it as a tested APK.

## Source and license
Keyboard source: https://github.com/qxmcu/ios-keyboard-android
The upstream project declares Apache License 2.0. Its LICENSE and THIRD_PARTY_NOTICES are retained under `keyboard/UPSTREAM_LICENSES/`.
