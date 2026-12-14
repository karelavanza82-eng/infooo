# HOISLY patch 2026-12-14

Status: written by hand, NOT compiled (no Kotlin/Gradle in the editing environment). Build with
`./gradlew :app:assembleDebug` or the GitHub Actions workflow and test on the phone.

## 1. New menu: Settings > Tampilan > "Warna ikon & widget" (like iOS "Customize")
- `ui/settings/ColorLookScreen.kt` (new): live preview of icons + two widgets, and a bottom panel with tabs
  **Ikon | Widget**, four looks **Terang / Gelap / Otomatis / Berwarna**, a rainbow hue slider and an intensity slider.
  Icons use the existing `iconAppearance` / `iconTintColor` / `iconTintSaturation`; widgets use the new
  `widgetLook` / `widgetTintColor` / `widgetTintSaturation` (`SettingsState`, `LauncherSettings`).
- Home > hold screen > Edit > **Customize** now opens this screen (`SettingsActivity.ROUTE_COLORS`).
- Also listed in settings search.
- `ui/widgets/WidgetFrame.kt`: `WidgetBody` applies the global widget look (light / dark / auto / tinted card, ink picked
  by the tint's luminance). "Pakai gaya tiap widget" returns to the per-widget style. Widgets of other apps can't be recoloured.

## 2. Widget size: drag the edge handles (no more size picker)
- Edit mode: thick bars on the right edge, bottom edge and the corner of every widget (`HomeWidget.kt`, `ResizeHandles`).
  Drag = outline snaps to whole grid cells, widget resizes on release (`LauncherViewModel.resizeWidget`).
- `WidgetItem.customSpan` / `WidgetEntry.customSpan` (saved as `cols`/`rows` in the layout JSON); `size` keeps the
  closest preset (`WidgetKind.nearestSize`) so the widget still picks its design. Hosted widgets take any span too.
- The size row of the widget long-press menu is removed. Widgets with a free size can't join a Smart Stack.
- Not done: widgets on the Today page have no handles (that page isn't drag-arranged), so they keep their size.

## 3. Lock Screen clock colour: Putih / Hitam / Otomatis
- `LockScreenSettingsScreen.kt`: segmented control "Warna jam Lock Screen" (stored in `clockTint`: white / black / auto).
- Otomatis = black on a bright wallpaper, white on a dark one (`autoBlackWhiteClockTint`, samples the upper 45 %).
- Lock icon and date follow the same ink. Applies to the Lock Screen and the Notification Center.
