# Real Lock Screen integration (Activity + native Keyguard)

## Flow
`ShadeService` (accessibility service) calls `ScreenStateController.start()` once. The controller owns the only
receiver (SCREEN_ON / SCREEN_OFF / USER_PRESENT) and starts `LockScreenActivity` only when the screen is
interactive, Android reports `isKeyguardLocked`, the feature is enabled and the screen is not already visible.
No polling: state is read from `PowerManager` / `KeyguardManager` on demand, plus one delayed re-check after
SCREEN_ON for ROMs that raise the keyguard flag late.

`LockScreenActivity`: `showWhenLocked` + `turnScreenOn` (API-guarded), `singleTask`, own `taskAffinity`,
`excludeFromRecents`, reused through `onNewIntent` (no CLEAR_TASK, no rebuild). Unlock goes through
`KeyguardManager.requestDismissKeyguard`; Android shows PIN / pattern / password / biometrics.

## Removed (conflicted with "do not take over the keyguard / do not disturb navigation")
- `LockScreenShizuku` ("strict mode": `cmd statusbar send-disable-flag home recents back`, Doze whitelist).
- `LockScreenGuard` (bounced Home / Recents back to the lock screen) and its hooks in `ShadeService` / `MainActivity`.
- The "Mode ketat (Shizuku)" switch and the stored `shizuku_lock` preference (dropped on first load).
- Back no longer blocked: it finishes the Activity and reveals Android's own keyguard.

## Limits
- This is a window above the keyguard, not the system keyguard. `excludeFromRecents` hides the task from the
  Recents list only; it does not protect the app.
- Android 10+ background-activity-start rules can make some ROMs refuse the launch; the native keyguard then stays.
- `minSdk` is 31 in `app/build.gradle.kts` (unchanged). The lock-screen code itself avoids APIs above 28 without
  a guard, but the app as a whole does not install below Android 12.
