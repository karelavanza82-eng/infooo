# Hoisly v49o3 – Lock Screen Video Layout Final Pass

This pass builds on v49o2 and keeps the existing Android MediaSession and NotificationListener data sources.

## Changes
- Added a softer shared-element spring transition for the album cover from the mini-player position to the expanded player.
- The date and large clock now lift, scale down slightly, and fade as the full music view opens.
- The mini-player card fades and slightly contracts as the expanded player takes over.
- Expanded music view uses a larger album cover, glass control panel, and can be dismissed by swiping down as well as tapping.
- Notification stack now shows up to three real notification cards behind the top card, with stronger vertical peeking, subtle depth/rotation, and scale.
- Tightened top/date/clock/feed spacing and horizontal feed insets to make the main screen composition more deliberate while keeping bottom controls anchored.
- Existing notification reveal swipe, PIN gate, unlock flow, real media controls, and real notification content remain in place.

## Build status
The Gradle compile task could not run in this environment because the Gradle wrapper distribution could not be downloaded (`UnknownHostException: services.gradle.org`). ZIP integrity is checked; Kotlin compilation and on-device visual matching remain unverified.
