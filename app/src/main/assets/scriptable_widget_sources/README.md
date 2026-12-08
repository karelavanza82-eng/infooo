# Hoisly Scriptable widget source import (staging)

This directory contains the original JavaScript source files and matching preview images imported from the supplied Scriptable-IOSWidgets repository.

IMPORTANT:
- These `.js` files run in the iOS Scriptable app; Android Hoisly cannot execute Scriptable APIs.
- The preview images are authentic reference artwork from the supplied repository, not proof of a working Android widget.
- Each entry must be ported to Kotlin/Jetpack Compose and connected to real Android data/services before being exposed in WidgetGallery.
- Do not render placeholder cards as functional widgets.
- Do not create a duplicate Clock/Calendar variant until an actual second design implementation exists.
- Preserve existing Hoisly widget renderers and visual style options (Light, Dark, LiquidGlass, Auto).
- `catalog.json` records source file and preview image mapping for the next integration stage.

Imported source widgets:
- AQI + Temperature: aqi.js | previews: preview_1.png, preview_2.png
- Dynamic Weather: weather.js | previews: preview_1.png
- Countdown: countdown.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png
- Birthday Life Progress: birthday.js | previews: preview_1.png, preview_2.png
- Modular Time Progress: time_progress.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png
- Class Schedule: schedule.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png
- My Quotes: quotes.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png
- GitHub Stats: github_stats.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png
- Hindu Color Wear: hindu_color_calendar.js | previews: preview_1.png, preview_2.png, preview_3.png, preview_4.png

Not imported as a functional widget:
- Toyota Widget: its supplied README says “Coming Soon”, and no runnable source is included.
- The repository's ZenQuotes light variant is a separate script variant; it can be considered during the Quotes Kotlin port.
