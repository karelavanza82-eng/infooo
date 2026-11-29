# HOISLY — icon size up to 300%, icon pack fixes, 3 bundled iOS packs

## Icon size
- `MAX_ICON_SCALE` 1.25 → 3.0 (300%). Slider in Settings > Icons and per-area (Home/Dock/Folder).
- The general slider now also clears the per-area overrides (Home/Dock/Folder). Before, an
  area with its own size silently ignored the general slider = "setting doesn't change".
- Grid still clamps an icon to its cell (width/height). Above 125% the settings screen says so;
  use fewer columns for really big icons.
- Preview row is capped at 112dp so 300% doesn't overflow the card. Icon cache 36 -> 72 MB.

## Icon pack not being read
- Choosing a pack didn't redraw icons until another icon setting changed (pack was not snapshot
  state). `iconPack` is now snapshot state in IconLoader.
- appfilter.xml was parsed once per icon, concurrently. Now parsed once per pack, serialised.
- A failed parse used to be cached as the default icon forever. A failure is no longer cached.
- Added fallback by package name when the exact activity isn't in appfilter.xml.

## Picker (was a plain AlertDialog, slow)
- Old picker opened a package context for every installed app on the main thread. New one:
  intent-based discovery (instant) + background scan, off the main thread, cards appear one by one.
- New full-screen animated picker (`IconPackPicker.kt`): staggered entrance, animated aurora
  header/borders, spring press + select animation, live previews with your own apps, icon count
  per pack ("Tidak terbaca" shows when appfilter.xml can't be opened).

## Bundled packs (iOS)
- iOS Light: iOS 26 artwork as is.
- iOS Dark: light backdrops inverted, coloured backdrops darkened, white glyph kept.
- iOS Liquid Glass: backdrop becomes a see-through tint, glyph stays opaque; Hoisly's AGSL
  Liquid Glass shader (`Modifier.glass`, Tile profile) is drawn under each icon (forced to Liquid).
- Stored in `iconPackPackage` as `hoisly:ios-light|dark|liquid`.

## Not verified
Not compiled or run (no Gradle network here). Run the GitHub Actions build first. Dark/Liquid are
procedural heuristics on the PNGs and may look off on some icons.

## Update: build fix, Control Center swipe zone, photo widget
- Build fix: missing `animateFloat` import in IconPackPicker.kt.
- Control Center: the swipe-down zone now starts `triggerTop` dp below the top edge (default 40 dp,
  0..300 dp slider on the Control Center settings page), so the phone's own shade keeps the very
  top and the two no longer stack. Applies live (ShadeService.applyCatcherGeometry).
- Photo widget: tapping a widget that already has a photo opens the gallery app
  (`LauncherActions.openGallery`); an empty widget still opens the photo picker.
