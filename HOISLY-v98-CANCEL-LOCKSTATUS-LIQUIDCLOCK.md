# v98 = v95 + v96 (fixed) + cancel app opening by home/back + lock status bar fix + Hiosly liquid glass clock

1. iOS 26 animation: REMOVED (back to Hoisly Signature / Flagship Glide / Dynamic Island, defaults as in v95).
2. Cancel while opening: KEPT. Home swipe or back before the app started -> launch cancelled, window runs back into its icon
   (MainActivity.cancelLaunchIfPending, LauncherViewModel.cancelAppLaunch, AppTransitionPhase.Cancelled).
3. Lock screen status bar (strip + hidden clock): v96 keyed it on the SYSTEM keyguard flag, which is false while Hoisly's own
   lock activity is showing, so nothing happened. Now LockUiBus.showing (set by LockScreenRoot) drives StatusBarView.lockMode:
   clock hidden, silver strip under the right icons, both follow the lock sheet lift / unlock progress.
4. Clock look "Kaca (preset)" (Liquid Fake) removed: the lock screen clock and the Notification Center lock clock always use the
   Hiosly liquid glass (the Prismal lens + silver relief used until now). Stored "glass" values are ignored. The look picker shows one chip.
5. v96 patch fix: StatusBarView.kt had the lock block pasted between `islandOn` and its setter (Kotlin syntax error).

NOT built here (no Gradle / network): build with GitHub Actions.
