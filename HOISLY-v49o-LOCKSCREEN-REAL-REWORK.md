# Hoisly v49o — Lock Screen Notification Stack & Music Morph

This patch is based on the supplied v49m source and the supplied lock-screen video reference.

## Implemented in source
- Resting notifications render as one collapsed iOS-style stack: newest notification in front, up to three offset glass cards peeking behind it.
- Tapping the collapsed stack opens the full Notification Center list; the header's Show less action returns to the collapsed stack.
- While media is actively playing, notifications are hidden from the resting feed. An upward swipe over the feed reveals the collapsed stack; tapping it opens the full list.
- Notification card app icons, title/body typography, spacing, and touch targets are larger.
- Album art expands from its measured mini-card bounds into a large cover. The expanded player now shows track title, artist, progress/time, and working previous/play-pause/next MediaSession controls.
- Music expansion uses a bouncier spring transition; the existing blurred-wallpaper transition remains in the root lock-screen renderer.

## Files changed
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenNotifications.kt`
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockMusicFull.kt`
- `app/src/main/java/com/hoisly/launcher/lockscreen/LockScreenRoot.kt`

## Verification
ZIP integrity was checked. Kotlin compilation could not be completed in this environment because Gradle 9.8.1 could not be downloaded (`services.gradle.org` DNS/network unavailable). Build and device interaction testing are still required.
