# Settings redesign in the Glasmio style (version stays 2.2.1)

- Page: pure black, solid dark cards (0xFF1C1C1E, 28dp), blue glyphs, round dark back button. No wallpaper behind lists.
- Settings home (`MainSettingsScreen.kt`): hero card over the blurred wallpaper, "Explore settings" with one card per category, floating bar (Home / All / About + search).
- Categories (`SettingsCategory.kt`): Icons & Icon Packs, Home Screen, Lock Screen & Notifications, Control Center & Island, Appearance & Effects, Animations, Keyboard, Gestures & Behavior, Backup & Presets, About & Info. Each opens a page where every row has a one-line explanation (`DetailNavRow`).
- Single list of destinations: `SettingsEntries.kt` feeds category pages, the "All" tab and the search.
- Inner screens (icon size preview, icon pack picker with preview icons, animation previews, folder preview) are unchanged and inherit the new cards, headers, rows and buttons from `SettingsComponents.kt` / `SettingsScaffold.kt`.
- Not restyled: Dynamic Island setup (`com.akira.island`) and Control Center setup activities, which are separate screens.
- UI Lab "dim wallpaper" no longer affects the settings pages (there is no wallpaper behind them now).
