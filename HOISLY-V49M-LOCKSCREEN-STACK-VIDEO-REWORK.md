# Hoisly v49m — Lock Screen notification/music rework

Applied to the existing lock-screen Compose implementation:

- Re-enabled the collapsed iOS-style notification stack (newest card on top, up to two cards peeking behind).
- Restored the expanded Notification Center header and the existing spring/fade item placement animations.
- While media is actively playing, notifications are hidden by default; an upward swipe on the feed reveals the notification center. The bottom notification control remains an alternate reveal action.
- Increased notification app icons from 36dp to 44dp, title text from 14sp to 16sp, body text from 13sp to 15sp, and card padding.
- Preserved the existing shared wallpaper-glass renderer and the existing small-art-to-full-player morph implementation.

## Build verification

Kotlin compilation was attempted with `./gradlew :app:compileDebugKotlin --no-daemon`, but this environment could not download the Gradle 9.8.1 distribution because outbound DNS/network access is unavailable. Compile and device runtime verification therefore remain required in GitHub Actions / Termux.
