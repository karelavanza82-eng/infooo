# Control Center v2 patch

- Background: new "Gelap latar" slider (0-85%) — scrim darkness only, glass stays see-through. Old slider capped at 10% so it did nothing visible.
- Glass in Control Center + its setup/edit/add screens now follows launcher settings (Liquid/Frosted, edge, refraction, blur on/off) instead of forcing Liquid.
- Layout presets (settings page, gear icon): music Atas / Tengah / Bawah. Default = original layout. Landscape unchanged.
- Photo widget: tap opens the widget's photo directly in the gallery/viewer (FileProvider, falls back to opening the gallery app).
- Not compiled here (no Android SDK): run ./gradlew :app:assembleDebug :app:testDebugUnitTest.

## iOS rework (v3)
- New default layout `CcLayout.Ios` (matches the reference screenshot): 2x2 wide tiles, rotation lock / music card / dark mode, brightness + volume sliders, DND pill, Shazam / airplane / torch, then 2 rows of wide tiles. + (edit) and power buttons on top. No status row inside Control Center (Hoisly's own status bar stays).
- Tiles of this layout are fixed in `IosSlots` (TileLayout.kt). The old tile editor still edits the old layouts (Atas/Tengah/Bawah chips in the gear page).
- New icon set in `IosIcons` (Wifi, Cellular, Bluetooth, Contrast, Moon, Flashlight, Sun + existing Battery/Record/Shazam/RotationLock); `IosIcons.forTile(id)`.
- Shade is frosted, not Liquid: `LocalCcFrost` makes `Modifier.glass` draw a dark translucent fill + rim. Liquid glass is untouched in Hoisly settings, setup/editor screens and the launcher.
- Backdrop: no black wall. The window's cross-window blur (FLAG_BLUR_BEHIND) blurs whatever app is behind (wallpaper on home, TikTok in TikTok). Devices without window blur fall back to the blurred wallpaper. Darkness is the "Gelap latar" slider (default 10%).
- Not compiled here: run ./gradlew :app:assembleDebug :app:testDebugUnitTest.

## v4: presets + notification backdrop
- Layouts are now 4 built-in presets (Hiosly 1-4, `CcPresets.kt`), data only: each block has a reference-dp position. Old Atas/Tengah/Bawah removed. Old stored names map to Hiosly 1.
- Picker: Hoisly settings -> new tile "Layout Pusat Kontrol" under "Pusat Kontrol" -> `CcLayoutPickerActivity`, with a miniature of each preset drawn from the same data.
- Notification side now shares the Control Center backdrop (live blur / wallpaper fallback + dim) and fades the same way; its cards use the same dark frosted fill.
- Icons untouched.
- v5: + and power buttons on every preset; presets 2-4 shifted down 24dp to make room.
- Not compiled here.
