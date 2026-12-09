# Hiosly widgets: Hiosly 2 removed, Colour of the Day removed, editable Quote, new Sun + Prayer Time

## Removed
- All "Hiosly 2" designs (Clock Time Progress, Calendar Countdown, Minimal Weather) and the Hiosly 1 | Hiosly 2 switch in the gallery.
  Old layouts that had a Hiosly 2 widget load it as the normal (Hiosly 1) widget.
- "Colour of the Day" widget. Old layouts that contain it simply drop it (unknown kinds were already skipped).
- Their strings in every locale.

## Quote (editable)
- Tap a Quote widget (not in edit mode) -> editor with the text and the author. "Daily quote" puts it back to the daily quote.
- Saved per widget in the layout JSON (`quoteText`, `quoteAuthor`). Sizes: Small, Medium, Large.

## New: Sun (Sun Progress) and Prayer Time
Both look like the other widgets (same rounded card, Light / Dark / Liquid Glass / Auto, Small 2x2, Medium 4x2 wide, Large 4x4).
- Real time: they tick every second while the screen is on. Everything is computed offline (`data/SolarTimes.kt`) from the place
  of the weather widget, so no API key and no internet. Without a place they ask to set a location (tap opens the place settings).
- Sun: countdown to the next sunrise / sunset, the sun's path today with a moving dot, sunrise / noon / sunset and daylight bar (Large).
- Prayer Time: Imsak, Subuh, Dzuhur, Ashar, Maghrib, Isya with the next one highlighted and a live countdown. Kemenag RI method
  (Fajr 20 deg, Isha 18 deg, Shafi'i Asr, +2 min ihtiyat, Imsak = Fajr - 10 min).
- Built from scratch in Compose (the KWGT presets are locked, only their look was used as reference).

## Files
data/SolarTimes.kt (new), data/WidgetModel.kt, HomeLayout.kt, LayoutJson.kt, LauncherViewModel.kt, ui/home/HomeCallbacks.kt,
HomeOverlays.kt, QuoteEditDialog.kt (new), ui/widgets/WidgetFrame.kt, WidgetGallery.kt, WidgetIcons.kt, NewWidgets.kt (Quote only),
SunWidgets.kt (new), PrayerWidgets.kt (new), res/values/strings.xml, values-in/strings.xml (+ obsolete strings removed everywhere),
tests: SolarTimesTest.kt, WidgetQuoteJsonTest.kt.

Not compiled here (no Gradle/network): run the CI build (`./gradlew :app:assembleDebug :app:testDebugUnitTest`).
