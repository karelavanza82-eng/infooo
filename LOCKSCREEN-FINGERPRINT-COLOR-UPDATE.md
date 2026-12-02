# Hoisly Lock Screen — Fingerprint appearance update

- Fingerprint indicator and ring default to plain white (`#FFFFFF`).
- Added a dedicated **Sidik Jari** settings page, separate from clock colors.
- Added 8 visual glyph choices: fingerprint, lock, touch, shield, radio, blur, lens, waves.
- Added preset color swatches, custom `#RRGGBB` entry, and reset-to-white.
- Color and glyph preferences persist in SharedPreferences and are backward-compatible with existing installs.
- This changes only the lock-screen indicator artwork. Real biometric authentication remains handled by Android.

## Verification note

The source archive was assembled and ZIP integrity checked. A Gradle build could not be run in this environment because the Gradle distribution download was unavailable (network/DNS error). The app module currently declares `minSdk = 31`; this archive is **not verified for Android 9** and does not change that minimum.

The merged widget/font patch in this source contains the current available widget implementations and font definitions; it should not be interpreted as a complete replica of every iOS widget or as 20–30 bundled font files. Some font catalog entries still use system fallback until actual font assets are added.
