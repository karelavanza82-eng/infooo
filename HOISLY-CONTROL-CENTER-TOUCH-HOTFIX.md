# Hoisly Control Center touch hotfix

## Root cause found in the supplied source
`ShadeService.addCatcherWindow()` installed a full-width accessibility overlay whose height was at least 48dp. Its touch listener returned `true` for every event, including ordinary taps and horizontal gestures. With `triggerTop = 40dp`, that overlay occupied approximately y=40dp..88dp and swallowed touches in the top content area of apps. In addition, every `ACTION_CANCEL` unconditionally opened Hoisly's shade, even when no downward drag had started.

## Changes
- Reduced the full-width gesture catcher to an 8dp strip at the configured trigger position.
- Only perform the SystemUI takeover on `ACTION_CANCEL` if a downward drag was already recognized.
- Kept the existing start-swipe preference and panel animation implementation intact.

## Not yet changed in this hotfix
- Swipe-anywhere page navigation (beyond the existing page rail / notification pager).
- Separate user-selectable blur and transparent background modes.
- Moving all Control Center customization into the main Hoisly Settings screen.

These are separate UI/state changes and should be implemented with build/device testing so they do not break the current tile gestures or accessibility overlay lifecycle.
