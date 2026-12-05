# HOISLY PIN Toggle + Settings Cleanup

## Changes in this patch

1. Removed the "Simpan Setup" row from the main Settings screen. Existing saved setup data and Backup/Restore remain untouched.
2. Added a persistent "Gunakan PIN saat unlock" switch under Settings > Lock Screen > Keamanan PIN Hoisly.
3. PIN gate enabled state is stored separately from the PIN hash/salt. Turning PIN OFF does not delete credentials.
4. PIN gate defaults to ON for existing installs, preserving previous behavior.
5. When PIN is OFF, the lock-screen unlock request continues through the existing `actions.unlock()` flow, preserving the normal lock-to-home handoff animation. It does not disable Android Keyguard.

## Files changed for this add-on

- `app/src/main/java/com/hoisly/launcher/lockscreen/HoislyPinSecurity.kt`
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenRoot.kt`
- `app/src/main/java/com/hoisly/launcher/ui/settings/LockScreenSettingsScreen.kt`
- `app/src/main/java/com/hoisly/launcher/ui/settings/MainSettingsScreen.kt`

## Verification

- ZIP structure and source edits checked.
- Gradle compilation attempted with `:app:compileDebugKotlin`.
- Compilation could not start because this environment could not resolve `services.gradle.org` to download Gradle 9.8.1 (`UnknownHostException`). This is an environment/network limitation; it is not a successful build.
- APK installation and physical-device testing have not been performed.
