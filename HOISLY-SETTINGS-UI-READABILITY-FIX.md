# Hoisly settings readability patch

## Included in this patch
- Rebuilt `ControlCenterAppearanceSettingsScreen` with explicit high-contrast text colors.
- Grouped controls into compact sections: animation, background, swipe gesture, panel size/position.
- Added visible labels and live values to every slider.
- Reduced unnecessary vertical spacing and made Reset/Selesai share the available width.
- Kept the existing preference keys and update/reset behavior compatible with existing installs.

## Important scope notes
- This patch fixes the settings screen layout/readability only. It does not claim to fix the separate swipe interception issue on every HiOS/Android version.
- The project already contains `Clock` and `Bold Clock` in Add Widget. They are not yet the exact lock-screen `GlassClock` copied into a dedicated widget.
- True wallpaper depth requires a foreground subject mask/segmentation layer and a user-adjustable layer compositor. This patch does not fake that effect by simply moving the clock over the wallpaper.
- Build verification was not possible in this environment because the Gradle distribution host could not be reached. Run the GitHub Actions build before installing.
