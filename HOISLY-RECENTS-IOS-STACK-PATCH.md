# Patch: iOS-style stacked Recents

Double-tap the Recents strip -> stacked card switcher (instead of the phone's own Recents).

- `controlcenter/RecentTasks.kt`: task list, thumbnails, close task, open task via Shizuku
  (hidden `IActivityTaskManager`, reached through `ShizukuBinderWrapper`, + HiddenApiBypass).
- `controlcenter/RecentsSwitcher.kt`: Compose UI. Drag sideways = move through the stack, flick a card up = close
  it, tap a card = open it, tap empty space / Back = leave, "Tutup semua" = close all.
- `ShadeService.kt`: new overlay window, live screenshot for the app on screen, fallback to
  `GLOBAL_ACTION_RECENTS` when Shizuku is not granted or the hidden API fails.
- Setting: Control Center > "Strip aplikasi terbaru" > "Tampilan bertumpuk ala iOS" (+ Shizuku permission button).
- New dependency: `org.lsposed.hiddenapibypass:hiddenapibypass:4.3`.

Not built here (no network). Run CI before installing.
Not included: taking over the system swipe-up/3-button Recents; only the strip opens the new switcher.

## v2
- Background: blurred system wallpaper fades in behind the cards (falls back to window blur if wallpaper access is missing).
- Smoother motion: front card grows out of the app on screen (it is a screenshot of it), other cards slide in staggered;
  tapping a card zooms it to full screen; closing shrinks back; picking an app just fades the overlay.
- Tighter stack on both sides, round "X" button (close all) like HyperOS.

## v4
- Carousel like HyperOS: cards stay opaque and same size (no dim, no fade). The next card slides sideways over the
  focused one; passed cards pile up tightly behind on the left. Higher index = on top.
- No wallpaper access: the screenshot of the screen is blurred and used as backdrop instead of black.
