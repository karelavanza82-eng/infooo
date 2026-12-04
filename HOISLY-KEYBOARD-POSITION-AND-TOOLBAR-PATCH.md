# HOISLY Keyboard – Position and top toolbar patch

Changes in this patch:
- The docked keyboard view is translated down by 4dp. This changes only its displayed position; measured keyboard dimensions, key sizes, and spacing are unchanged.
- The orb/globe-like shortcut, clipboard shortcut, and overflow shortcut in the prediction strip are disabled.
- Floating keyboard positioning is unchanged.

Build verification:
- Source edits were applied to `keyboard/src/main/java/org/iosclone/keyboard/service/IOSInputMethodService.kt`.
- Gradle compilation could not be run in this environment because the Gradle 9.8.1 distribution could not be downloaded (network/DNS unavailable).
