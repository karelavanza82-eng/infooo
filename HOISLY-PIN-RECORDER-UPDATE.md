# HOISLY PIN Motion and Screen Recording Detection Update

## Changes
- The PIN sheet keeps the existing PIN storage, confirmation, and verification flow in `HoislyPinSecurity`.
- The four existing PIN dots now reveal in a short staggered spring cascade when the PIN gate appears.
- The active dot receives a small pop animation as digits are entered. A failed PIN shakes the indicator row without translating the keypad or changing input/verification behavior.
- The existing notification-based recorder classifier now recognizes additional common third-party recorder package IDs, including AZ Screen Recorder, XRecorder, Mobizen, and other recorder variants.
- The existing Dynamic Island presentation and timer path are unchanged. Screen recording continues to use the existing recording icon/status and elapsed-time display.

## Android permission and limitations
HOISLY uses its existing `NotificationListenerService` (`com.akira.island.service.NotifListener`) to observe recorder notifications. No new runtime permission or manifest permission was added for this patch. The user must enable **Notification access** for HOISLY in Android Settings (the exact menu path varies by device).

Android does not expose a general public API that lets an ordinary launcher reliably query whether every other app is capturing the screen. Detection therefore depends on notifications exposed by the recorder:
- Built-in Android/OEM recorders and supported third-party recorders are recognized by package and notification evidence.
- Unknown recorder apps may still be recognized when their ongoing notification contains recording text, a timer/chronometer, or pause/stop actions.
- A recorder that hides its notification, uses an inaccessible/private notification format, or does not expose recording state may not be detectable.
- Elapsed time is shown when the notification provides a chronometer or a parseable elapsed-time value; otherwise HOISLY estimates from the notification start/post time.
- Package matching by itself does not mark an app as recording; active notification evidence is still required.

## Verification
A Gradle Kotlin compile was attempted with the project wrapper. It could not run because this environment could not resolve `services.gradle.org` to download the configured Gradle 9.8.1 distribution. The source changes were inspected, but a successful Android build is **not verified** in this environment.
