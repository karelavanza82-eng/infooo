# HOISLY patch: spring scale sliders + faster status bar colour

Status: written by hand, NOT compiled (no Kotlin/Gradle here). Build with `./gradlew :app:assembleDebug`. Version stays 2.2.1 (versionCode 20105).

## Spring scale (Settings > App Animations)
- Two new sliders, separate from "Animation speed" and from each other:
  - "Spring setelah buka PIN" (`unlockSpringPercent`): lock half + Home half of the unlock.
  - "Spring setelah Notification Center" (`notificationSpringPercent`): spring when the Notification Center closes.
- Default 20 %. `UnlockMotion.springFactor`: 20 % plays like 0 % of the app speed slider (1.3x as long); below 20 % slower (2.0x at 0 %); above faster (0.5x at 100 %).
- Stored as `unlock_spring_percent` / `notification_spring_percent` (also part of look codes).

## Status bar auto colour (BackdropSampler / StatusBarOverlay)
- A sample asked too early or while another was running used to be DROPPED; now it is queued and runs as soon as allowed (min gap 900 -> 350 ms).
- A refused/failed screenshot is retried (300 ms, up to 4 times); a stuck request is released after 2 s.
- After every window change extra samples at +0.2/0.45/0.8/1.3 s catch the page after its opening animation.
- Safety poll 2.5 s -> 1 s; icon colour fade 180 -> 110 ms.
