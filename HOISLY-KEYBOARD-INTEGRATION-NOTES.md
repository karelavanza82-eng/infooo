# Hoisly Keyboard Integration

This build integrates the open-source keyboard engine from `qxmcu/ios-keyboard-android`
into the Hoisly app module. The upstream project is licensed under Apache License 2.0;
its license and third-party notices are preserved alongside this source.

## Hoisly changes
- Keyboard service and emoji picker are included in the Hoisly app package.
- The upstream launcher/settings customization UI is not exposed.
- The keyboard settings activity contains only a keyboard-height slider (55%–100%).
- The keyboard height preference remains stored under `ios_keyboard_prefs`.
- Upstream drawable and raw resources are prefixed with `kb_` to avoid resource-name
  collisions with Hoisly.
- Android's system emoji font is used. The upstream Apple Color Emoji font file is
  intentionally not redistributed.
- Hoisly PIN keypad buttons are enlarged to 82dp and the top-left back arrow is removed.

## Activation
After installing the built Hoisly APK, enable Hoisly Keyboard in Android Settings >
System > Keyboard > On-screen keyboard (wording varies by Android/OEM), then select it
as the current keyboard. The gear/settings action opens the height-only settings screen.

## Verification status
The source archive is assembled and ZIP integrity is checked. An Android/Gradle build and
on-device IME activation test have not yet been run; compile/runtime compatibility must
be verified before treating this as a release.
