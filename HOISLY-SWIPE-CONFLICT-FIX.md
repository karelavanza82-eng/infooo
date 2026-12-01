# Hoisly swipe conflict fix (targeted)

This patch intentionally preserves the existing Control Center and Settings UI.

## Changes
- The gesture catcher remains the existing narrow 8dp strip; its visual design and panel layout are untouched.
- A deliberate single-finger downward gesture that receives ACTION_CANCEL is recovered.
- SystemUI dismissal and Hoisly opening are now serialized: Hoisly is shown only after the system shade reports closed. If the ROM refuses to dismiss its shade, Hoisly does not stack another shade on top.
- Removed the previous rapid repeated-dismiss/cover loop, which could race with SystemUI transitions and produce flicker or competing panels.
- Existing recording pill remains unchanged; only its recording dot hue is changed to a subdued red. No equalizer or extra graphic is added.

## Device verification still required
Android OEM gesture arbitration differs by ROM. Build and test on the target phone, including swipe from the top edge, swipe from the configured trigger zone, quick settings expansion, touch-through outside the catcher, and screen recording start/stop. This source patch is not a claim of device-tested behavior.
