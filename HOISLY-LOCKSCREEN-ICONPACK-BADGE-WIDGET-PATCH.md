# HOISLY patch: lockscreen widget picker, deep settings search, Hoisly 2 (Frosted), badge colour, widget glass styles

NOT compiled or run (no Gradle network here). Run the GitHub Actions build first and send the log if anything fails.

## 1. Lock screen: hold -> tap the logos -> widget picker
- Hold the lock screen: the customise studio opens (`LockScreenRoot` long-press -> `LockScreenVisualEditor`).
- Under the clock preview is the real widget slot (hello widget, or the Spotify / TikTok logos). Tap it: the
  Widget page opens right there, in the studio, not in HOISLY settings.
- The Widget page shows cards with a picture of each widget (animated hello, the two logos, battery, music), not just names.
- The battery switch now really hides the battery strip (`LockBottomControls(showBattery)`).
- Settings > Lock Screen has a new row "Studio Layar Kunci" that opens the same studio.

## 2. Settings search goes deep
- New `SettingsDeepLink`. Typing "icon pack" lands on Icons and opens the picker; "widget layar kunci" opens the
  studio on the Widget page; "studio layar kunci" opens the studio.
- New entries: Icon pack, Hoisly 2 (Frosted), badge colour, icon size, lock widgets, lock studio, PIN & AOD,
  widget style, Performance mode, Liquid/Frosted glass, iOS Duo status bar. Search results are keyed by index (no duplicate-key crash).

## 3. Icon pack "Hoisly 2 · Frosted" (`hoisly:ios-frosted`)
- Frosted (blurred) tile tinted with the wallpaper colour (`AppIcon`), one pure white glyph, no light/dark detail.
- EVERY app changes: apps without pack art are redrawn from their own icon as the same glyph (edge highlight is off while doing so).
- Full-art icons (Google Maps etc.) become one colour too.
- Icon size fix (both Hoisly packs): `normalizeGlyph` crops each glyph and scales it to the same share of the tile,
  so no icon is bigger or smaller than the rest.

## 4. Notification badge colour
- Settings > Icons > Notification badges: "Merah" (default, unchanged) or "Sistem (ikut wallpaper)".
- System colour: light vivid box from the wallpaper colour, number in the same hue but much darker (`systemBadgePalette`).
  Follows the wallpaper live. Included in the backup keys.

## 5. Widget styles
- `WidgetVisualStyle` + FrostedDark, FrostedLight, LiquidDark, LiquidLight. Old layouts keep working (stored by name).
- The style picker is now two rows of four.

## Not verified / assumptions
- The glyph extraction is heuristic: check Maps, Calendar and a few unusual apps on the device.
- "Warna yang identik dengan merah" was read as: the red badge stays the default and one option.
