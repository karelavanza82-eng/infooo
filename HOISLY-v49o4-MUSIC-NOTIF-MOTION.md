# v49o4 — lockscreen: music, stacked notifications, motion (per video 1001339117.mp4)

- LockScreenWidgets.kt  LockMusicWidget: full-width card like the reference screenshot (art + title/artist + level bars; elapsed-seek-remaining; prev / play-pause / next centred, bluetooth output at right). Album-tap expansion untouched.
- LockScreenNotifications.kt  CollapsedStack: cards behind are glass plates only (no overlapping text), narrower + darker per level, 9dp peek, no rotation. Feed anchored to bottom while collapsed (music sits above bottom controls, stack grows upward like the video). Soft spring on item move / fade.
- LockScreenRoot.kt  feed margin 14->10dp; music open/close springs retuned; swipe-up reveal handler no longer stale (pointerInput key); swipe-down hides the stack again.
Not compiled here (no network/Kotlin toolchain): build via GitHub Actions ci.yml.

## Correction (per video, full watch)
- Notification stack is ALWAYS directly under the music (no swipe / no tap-text gate). Tap the stack -> list spreads, music stays at the top and everything scrolls.
- Cards behind the stack show one small line (icon, title, text) of their own notification.

## v49o6 — swipe to spread (videos 1001339188 / 1001339187)
- LockScreenRoot.kt: with 2+ notifications, a swipe up anywhere above the bottom zone (190dp) spreads ALL notifications immediately; no tap needed. Unlock = swipe up that starts in the bottom zone (or anywhere when there is nothing to spread). Clock dims (0.22) while spread.
- LockScreenNotifications.kt: pull down at the top of the spread list tucks it away; scroll resets; spread rows are compact like the video. Music stays first item and scrolls with the list.

## v49o7 — fix: swipe over the feed did nothing
The LazyColumn covers the whole feed area and consumed vertical drags, so the root swipe handler never ran there. Spread/tuck is now detected inside LockFeed via a NestedScrollConnection (leftover upward scroll when collapsed -> spread; leftover downward scroll at top when spread -> tuck).

## v49o8 — spread motion (progress driven)
- One animated value (spreadT 0..1) in LockScreenRoot drives: clock/date rise and fade out as the list fills the screen; the feed grows upward over the clock area; no more clock-slot resize jump.
- Spread cards are the same size as the stack card (no compact rows, no "Notification Center" header).
- Swipe down: every card glides back into the stack position (front card + 2 plates under the music) and the real stack takes over, instead of fading out downward (LockFeed.stackMorph).

## v49o9 — finger-follow spread
- The spread (0..1) now follows the finger: dragging up over the music/stack unfolds the cards, dragging down at the top of the list glides them back into the stack. Works over the feed (NestedScrollConnection onPreScroll/onPreFling in LockFeed) and outside it (root pointerInput). On release it settles open/closed from distance (45%) or fling velocity (700 px/s).
- Closing while the list is scrolled far: the list animates back to item 0 while the cards converge, so the first cards are always on screen for the glide.
