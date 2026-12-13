# Live open ("instant")

The app starts the moment the icon is tapped and loads while the Hoisly animation plays.
The animation is drawn by an overlay window of the accessibility service (above the app window):
picture of Home (tapped icon hidden) + the normal open card carrying the app's last picture.
When the card is full the overlay fades out and the running app is there.

Files: ui/home/LaunchFx.kt (new), MainActivity.liveOpen, ShadeService.showLaunchFx/hideLaunchFx/captureScreenFull/frontPackage,
LauncherViewModel.liveSurface, AppTransition.kt (Home draws nothing while live).
Switch: LaunchFx.enabled (true = live open, false = old path). Needs the accessibility service; otherwise the old path is used.
Build NOT run (no Gradle/network in the authoring environment): build with GitHub Actions and test on the phone.
