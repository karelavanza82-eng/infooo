# v49o4 — lockscreen: music, stacked notifications, motion (per video 1001339117.mp4)

- LockScreenWidgets.kt  LockMusicWidget: full-width card like the reference screenshot (art + title/artist + level bars; elapsed-seek-remaining; prev / play-pause / next centred, bluetooth output at right). Album-tap expansion untouched.
- LockScreenNotifications.kt  CollapsedStack: cards behind are glass plates only (no overlapping text), narrower + darker per level, 9dp peek, no rotation. Feed anchored to bottom while collapsed (music sits above bottom controls, stack grows upward like the video). Soft spring on item move / fade.
- LockScreenRoot.kt  feed margin 14->10dp; music open/close springs retuned; swipe-up reveal handler no longer stale (pointerInput key); swipe-down hides the stack again.
Not compiled here (no network/Kotlin toolchain): build via GitHub Actions ci.yml.

## Correction (per video, full watch)
- Notification stack is ALWAYS directly under the music (no swipe / no tap-text gate). Tap the stack -> list spreads, music stays at the top and everything scrolls.
- Cards behind the stack show one small line (icon, title, text) of their own notification.
