# Hoisly Liquid Glass App PIN

## Implemented
- Added a four-digit Hoisly-only PIN gate displayed as a circular Liquid Glass keypad.
- First unlock gesture provisions a PIN and asks for confirmation; subsequent unlock gestures verify it.
- PIN is never stored in plaintext. A random 128-bit salt and PBKDF2-HMAC-SHA256 (180,000 iterations, 256-bit output) are stored in app-private SharedPreferences; comparison uses MessageDigest.isEqual.
- Android's keyguard-unlocked callback no longer closes the Hoisly lock surface before the custom PIN is entered.
- Back does not dismiss the active app-level gate (preview can still be closed).

## Security boundary / bypass disclosure
This is an app-level convenience gate, NOT an Android system lock screen or a secure Keyguard replacement. It cannot guarantee protection of the device or other apps. Home/Recents, force-stop, reboot, safe mode, uninstall, debugging/root/ADB, notification/quick-settings paths, vendor-specific task management, and app-data clearing may bypass or disable it. Keep Android's own PIN/pattern/password/biometrics enabled for actual device security. The Hoisly PIN protects only the Hoisly UI flow.

## UX
- Four-digit PIN is used in this initial implementation. The first unlock attempt creates and confirms it.
- The keypad is non-dismissible by outside tap or Back while active.
- This implementation does not yet include a PIN-change/reset screen; clearing app data resets it. A future settings flow should require current PIN before changing it and provide a recovery path.

## Verification
- ZIP structure and source edits checked.
- Gradle compilation was attempted but could not start because `services.gradle.org` was unreachable (`UnknownHostException`). No build or device test is claimed.
