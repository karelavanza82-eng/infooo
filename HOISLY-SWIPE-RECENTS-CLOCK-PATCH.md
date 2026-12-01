# Patch: landscape swipe, Recents strip, big clock widget, lock screen clock height

Source-level patch; not Gradle-built here (no network). Run CI / build before installing.

## 1. Landscape page swipe (Control Center)
- New `controlcenter/PageSwipe.kt`. The old handler waited for an unconsumed finger-down, which tiles
  consume, so in landscape (tiles fill the screen) swiping did nothing. The new one watches the Initial
  pass and takes the gesture once it is clearly horizontal.
- Vertical drags, sliders, the seek bar and the page rail are left alone (`swipeExempt()` zones).
- On the first page a swipe to the right is no longer swallowed, so the notification side opens again.
- Landscape swipes reach all four pages (main, music, connectivity, settings).

## 2. Recents strip
- A second thin strip under the status bar (left by default, or centre). Double tap = system Recents
  (`GLOBAL_ACTION_RECENTS`). One tap does nothing. Hidden on the lock screen and while the panel is open.
- Settings > Control Center > "Strip aplikasi terbaru": on/off, opacity, length, left/centre.
- This opens the phone's own Recents screen. A custom iOS-style card switcher needs task thumbnails,
  which Android only gives to system apps (or via Shizuku), so it is not part of this patch.

## 3. Big clock widget
- `Bold Clock` now draws the lock screen's own `GlassClock` + `LockDate` (no new clock was written) and
  has a Large size too. Long-press: brightness, kept per widget.

## 4. Lock screen clock height
- New setting "Tinggi jam" (Settings > Lock Screen, and the long-press sheet on the lock screen).
  It only moves the date + clock down (0-120 dp, default 24); size and shape are unchanged.
