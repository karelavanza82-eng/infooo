# Control Center Hiosly + White Glass icon pack

## Control Center
- Renamed "OnePlus Control" -> **Control Center Hiosly** (setup screen, accessibility service label, activities).
- Background is now nearly transparent (scrim 0.10 instead of 0.62): the user's wallpaper shows through and every
  surface is Hoisly liquid glass (`GlassMode.Liquid`, falls back to Frosted below Android 13).
- **Large tiles: 5** (was 2). Two per row, a lone last one spans the full width.
- **Your tiles: 15** (was 8). Four per row, four rows. `TileLayoutStore.MAX_HIGHLIGHT / MAX_GRID`.
- **+ tile** after the last tile opens `AddShortcutActivity` straight away (dashed glass circle).
  The shade is scaled down on short screens so all rows fit (design height 830 dp).
- `AddShortcutActivity` (new): glass list of launchable apps with search; tap to add / remove, counter n / 15.
  Crash-proofing: the activity is started through `ShadeService.launch` (always FLAG_ACTIVITY_NEW_TASK), only labels
  are read up front, icons load lazily per row inside try/catch, no platform Dialog is used.
  The old picker built a 96px bitmap for every installed app in one go and an icon that threw crashed the whole list.
- `TileEditActivity`: rewritten in glass, 5 large slots (empty slots show "+ Pilih tile", "Kosongkan slot"),
  15 round tiles, a "Tambah shortcut" button. Dialogs replaced by an in-composition sheet.
- `ControlCenterSetupActivity`: glass cards and liquid-glass **On/Off switches** (`GlassToggle`).
- New `GlassKit.kt`: transparent wallpaper window scaffold, glass palette, `GlassToggle`, `GlassCircle`.
- Activities use `Theme.DeviceDefault.Wallpaper.NoTitleBar` so the wallpaper is the background.
- Saved layouts with 2 large tiles keep working; the empty large slots can be filled in the editor.
  Landscape keeps the old compact layout (2 large + 8 round, no + tile).

## Icon pack
- Removed the bundled Hoisly Default / iOS Light / iOS Dark / iOS Liquid cards.
- One bundled look: **Hoisly White Glass** (`hoisly:ios-white`). Every glyph is pure white, no colours, the coloured
  backdrop is dropped and the tile is see-through liquid glass over the wallpaper.
  Old stored ids (`hoisly:ios-light|dark|liquid`) map to it. Full-art icons (games) become a white luminance version.
- Picker screen: all text one colour (white), glass cards, no aurora gradient. "Pakai ikon asli aplikasi" resets.

## Not verified
Not compiled or run here (no Android SDK / Gradle network). Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`
or the GitHub Actions build first. White glyph extraction is a heuristic on the PNGs and may look off on some icons.
