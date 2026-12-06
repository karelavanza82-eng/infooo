# Hoisly music landscape and wallpaper-depth request

## Implemented in this source update
- Landscape Music page now uses the full available landscape area instead of the fixed 360dp portrait column.
- Landscape player uses a side-by-side album-art and controls layout so artwork, title, seek bar, transport controls, and volume fit the available height.
- Portrait Music page remains on its existing tall-card design.

## Wallpaper depth clock
The requested partial clock occlusion is a foreground-mask feature, not a simple text layering change. The current lock-screen wallpaper renderer draws one wallpaper bitmap and the clock above it. To place selected wallpaper objects in front of clock digits without hiding the whole wallpaper, Hoisly needs a foreground segmentation mask (or a user-provided foreground cutout) and a masked second wallpaper layer. This update does not claim that depth occlusion is implemented. It must be added as a separate, opt-in feature with a fallback for wallpapers that have no usable foreground mask.

## Validation
Source ZIP integrity can be checked with unzip -t. Kotlin/Android build verification still requires GitHub Actions or an Android SDK/Gradle environment.
