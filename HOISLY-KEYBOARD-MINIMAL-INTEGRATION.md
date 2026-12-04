# Hoisly Keyboard — minimal IME integration

This patch adds a keyboard service registered under the display name **Hoisly**. It is part of the existing `com.hoisly.launcher` application; it is not a separately installed keyboard app.

## Included
- Android `InputMethodService` with real `InputConnection` text insertion/deletion and editor action handling.
- Compact iOS-inspired QWERTY / number-symbol key surface.
- Emoji picker with category filtering, using the upstream `emoji.tsv` dataset.
- English (US) and Bahasa Indonesia IME subtypes.

## Deliberately excluded
- Dictionary, language models, prediction, autocorrect, spell checker.
- Theme packs, theme editor, key customization and layout editor.
- Clipboard, voice dictation, translation, AI writing tools, updater, downloadable packs, backup/import/export.
- Separate keyboard settings or onboarding activity.

## Source and attribution
The emoji dataset is taken from `ios-keyboard-android` (Apache License 2.0). The upstream license is retained in `THIRD_PARTY_NOTICES-HOISLY-KEYBOARD.md`. The minimal Hoisly IME implementation is a small standalone integration rather than importing the upstream feature-heavy service and its settings stack.

## Android setup
After installing a build containing this source, open Android Settings → System (or General management) → Keyboard → On-screen keyboard / Manage keyboards, enable **Hoisly**, then select it as the default keyboard. Exact menu names vary by device.

## Build status
Source integration is prepared. Compilation has not been verified in this environment because the Gradle wrapper distribution could not be downloaded (network DNS unavailable). Build and device testing are still required before treating this as a release APK.
