# Hiosly widgets: removed 13 placeholders, added Hiosly 1 / Hiosly 2 + new widgets

## Removed (the 13 text-only placeholder widgets)
World Clock, Reminders, Battery Pro, Screen Time, Weather Forecast, Album Art, Activity Rings, Step Counter,
Countdown, Quick Notes, Calculator, Charging Status, Daily Quote. `ExtraWidgets.kt` and their strings (all locales)
are gone. Layouts that still contain them just drop them when loaded (unknown kinds were already skipped).
The built-in widgets (Clock, Bold Clock, Calendar, Weather, Photo, Battery, Suggestions, Music) are untouched.

## Hiosly 1 / Hiosly 2 (kinds that have two designs)
In the widget detail screen, above Light / Dark / Liquid Glass / Otomatis, there is now "Hiosly 1 | Hiosly 2".
Hiosly 1 = the existing widget. Hiosly 2 = new design. The style choice works the same on both.
- Clock    -> Hiosly 2 = Time Progress (ModularTimeProgress.js)   Small, Medium
- Calendar -> Hiosly 2 = Countdown (MyCountdowns.js)              Small, Medium
- Weather  -> Hiosly 2 = Minimal Weather (MinimalWeather.js)      Small, Medium
Saved per widget as `variant` in the layout JSON (missing = 1, so old layouts keep working).

## New widgets (no existing equivalent)
- Quote (MyQuotes.js), offline: daily quote.
- Colour of the Day (WearClrAccHindu.js), offline.
Both have a real live preview in the gallery like every other widget.

## Not ported
AQI, GitHub Stats, Toyota, Schedule, Birthday: they need an API key, a GitHub account, a car, a timetable or a
birth date typed in as a Scriptable parameter, so a placeholder would be empty again.

## Files
data/WidgetModel.kt, HomeLayout.kt, LayoutJson.kt, LauncherViewModel.kt, ui/home/HomeCallbacks.kt, HomeOverlays.kt,
HomeScreen.kt, ui/widgets/WidgetFrame.kt, WidgetGallery.kt, WidgetIcons.kt, WeatherWidgets.kt, NewWidgets.kt (new),
res/values*/strings.xml.

Not compiled here (no Gradle/network). Run the CI build.
