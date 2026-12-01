# Control Center: same icons in every layout, live layout previews, adaptive notification text, lighter open animation

## Icons and on/off colours (layouts 1-4, connectivity page, landscape, editor)
- New `TileStyle.kt`: `tileIcon()` and `tileAccent()` are the only place that picks a tile's glyph and accent.
  Off = dark glass + white glyph, on = white + coloured glyph (Wi-Fi/Bluetooth blue, data/hotspot green,
  airplane orange, DND purple, rotation lock red ...).
- The connectivity block (layouts 2 and 3) used Material icons, coloured fills and an airplane rotated 45 deg.
  It now uses the same icons and colours as layout 1; the airplane is always upright.
- New `PresetCanvas.kt` draws a preset. The shade and the layout picker both call it, so they cannot drift apart.
  The + and power buttons are drawn last (on top, 40dp touch target) in every layout.

## Layout picker
- Each card is a live miniature of the real layout: tiles with icons and labels, connectivity block,
  music card, both sliders, + and power. A tap anywhere on a card selects it.

## Notification text colour
- `ShadeBackdrop.kt` reads the brightness behind the shade (accessibility screenshot taken just before the pull,
  wallpaper as fallback). Bright backdrop -> black text and light cards; dark -> white text and dark cards.
  The user's dim slider is taken into account.
- `cc_accessibility_service.xml` now declares `canTakeScreenshot`. After installing, switch the Hoisly
  accessibility service off and on once so Android grants it; until then the wallpaper brightness is used.
- Tiles keep their dark frosted glass with white text (as in the reference).

## Opening animation
- Ease-out on the motion, softer spring (380 / 300), no offscreen buffer for the whole panel (`ModulateAlpha`),
  and the window blur changes in 5 steps instead of an IPC call every few pixels.

Not build-verified (no Android SDK here): run ./gradlew assembleDebug testDebugUnitTest.

## Edit tiles <-> Control Center sync, landscape (v7)
- The Edit tiles lists now drive the shade: wide tiles fill the layout's wide slots in order, round tiles its round
  slots. Remove everything in the editor and those slots are empty in the shade. Slot counts come from the layout
  (`CcPreset.pillSlots/roundSlots`), so "n / max" in the editor is per layout.
- Each layout (Hiosly 1..4) keeps its own lists (`highlight_<layout>` / `grid_<layout>`); picking a layout in the picker
  reloads its lists. Reset in the editor restores the active layout's own tiles. Old saved lists are ignored once.
- Any tile can now be a wide tile (not only the old 9).
- Landscape draws the same preset (same tiles, icons, colours, + and power), scaled to the screen height; the page
  rail moves to the right edge. The old separate landscape layout was removed.
