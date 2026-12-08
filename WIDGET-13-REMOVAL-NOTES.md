# Hoisly widget cleanup

Removed these 13 built-in widget kinds from the app's built-in widget registry and renderer:

- World Clock (the separate WorldClock widget kind; the medium Clock variant remains)
- Reminders
- Battery Pro
- Screen Time
- Weather Forecast
- Album Art
- Activity Rings
- Step Counter
- Countdown
- Quick Notes
- Calculator
- Charging Status
- Daily Quote

The remaining built-in widgets are Clock, Bold Clock, Calendar, Weather, Photo, Battery, Suggestions, and Music. Third-party Android AppWidget support and other launcher features are unchanged.

Previously saved layout entries using removed kinds are skipped by the existing JSON layout loader because their kind is no longer registered.
