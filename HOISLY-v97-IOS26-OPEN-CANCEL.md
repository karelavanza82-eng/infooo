# v97 = v95 + v96 (glass clock strip patch) + iOS 26 app animation + cancel by home/back

## Merge
v96 is a patch (6 files under app/src/main/java/com/hoisly/launcher/{statusbar,lockscreen}). It is applied on top of v95: 5 files replaced, LockUiBus.kt added.

## iOS 26 open / close (new style "iOS 26", now the default for open and close)
Files: ui/home/Ios26Motion.kt (new), AppMotionStyles.kt, AppTransition.kt, settings (defaults), PreferenceScreens (texts).
Measured on the slow-motion recording (1001339905.mp4, 30 fps):
- Starts AT the icon: the window is the icon rectangle; left/right/top/bottom edges each travel to the matching screen edge on their own clock.
- Lead edge (moves away from the icon) ~0.33 s, sides ~0.47 s, trailing edge (icon side) ~0.65 s. Keystone (lead side narrower) relaxes to a rectangle at the end.
- Close: trailing edge returns first (~0.13 s), lead edge slides back over ~0.34 s.
- Dock / lower-half icons grow UPWARDS. Icons in the upper half are mirrored: they grow DOWNWARDS from the icon, keystone narrower at the bottom.
- Home blur is done by ~45 % of the motion.
Old styles (Hoisly Signature, Flagship Glide, Dynamic Island) are still selectable in Settings > Animations; phones that already saved a style keep it.

## Cancel while opening (full-gesture navigation)
While the card is still growing (the app is not started yet):
- swipe up to Home (system sends the HOME intent) or the back swipe -> `MainActivity.cancelLaunchIfPending()`;
- the launch job is cancelled (the app never starts) and the phase becomes `Cancelled`;
- the SAME drawing runs with progress going back to 0, so the window retraces its path and lands in the icon (Home blur clears along with it);
- tapping another icon during the shrink-back works like during a close.
Once the app has really been started (last moments of the opening) the normal return path (shrink into icon) is used.
Live open (LaunchFx.enabled = true, off by default) is not cancellable: its app is already running behind the card.

NOT built here (no Gradle / network). Build with GitHub Actions: unit test added: Ios26MotionTest.
