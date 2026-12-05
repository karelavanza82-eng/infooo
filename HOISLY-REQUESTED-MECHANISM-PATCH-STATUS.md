# Hoisly lockscreen request patch status

Applied to this source:
- Lock screen Activity requests immersive fullscreen (hide status/navigation bars; transient swipe reveal).
- Wallpaper selection in Lock Screen settings uses Android Photo Picker rather than document/folder browsing.
- Removed the delayed Full Screen Notification fallback that created the recurring lockscreen notification/popup.

Not yet implemented in this patch:
- Hoisly-local PIN storage/settings/keypad and unlock gate.
- A reliable lockscreen launch before the launcher after screen-on/reboot. Android/HiOS background-activity launch restrictions prevent a normal app from guaranteeing this without privileged/system integration or user-approved special access. Existing screen-on launcher remains and may be delayed/blocked by the ROM.
- Full replacement of Android Keyguard. This app is an Activity displayed above Keyguard; a local app PIN is cosmetic/behavioral when Android security is disabled and cannot secure other apps or system surfaces.

This patch is source-level and has not been Gradle-built in this environment.
