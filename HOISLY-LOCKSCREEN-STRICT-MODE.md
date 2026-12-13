# Hoisly Lock Screen - Strict mode (Shizuku) + faster startup

Switch "Mode ketat (Shizuku)" in Settings > Lock Screen:

- OFF: normal overlay. Nothing is forced; Home / Recents work like before.
- ON : Home / Recents / Back are disabled via `cmd statusbar send-disable-flag` (armed already on
  SCREEN_OFF, so there is no gap when the screen lights up) AND the lock screen is pulled back to the
  front if a ROM ignores the flags (accessibility window events, onStop, and the Home intent that lands
  in Hoisly's own launcher). The only exit is Android's unlock step (requestDismissKeyguard).

Startup speed:
- Service connect (reboot / restart): shows the lock screen immediately if the device is already locked
  and interactive (before, it waited for the next SCREEN_ON).
- Wallpaper decoded in the background on SCREEN_OFF (LockWallpaperCache) -> present in the first frame.
- Shizuku binder listener: strict mode is applied as soon as Shizuku starts after boot.
- Accessibility notificationTimeout 100 -> 0 (no throttling of window-change events).
- Shell: standby/doze whitelist commands merged into one process.

Safety: navigation flags are released on USER_PRESENT, on unlock, on activity destroy, on service start
and by a 2.5 s watchdog after SCREEN_ON when no keyguard is showing.
Emergency: adb shell cmd statusbar send-disable-flag none

Not built or tested on a device in this environment.
