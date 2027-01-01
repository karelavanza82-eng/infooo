package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Notification Center look, stored SEPARATELY from the Lock Screen.
 *
 * The Lock Screen and the Notification Center used to share one set of options (clock, widgets, music, ...), so
 * changing one changed the other. Now the Notification Center has its own copy in its own file; the Lock Screen
 * settings no longer touch it. (Only the on/off switch and the swipe zone still live in [LockScreenPreferences],
 * because Home reads them; they are edited from the Notification Center settings page.)
 *
 * The very first time it is read it is seeded from the current Lock Screen look, so nothing visibly changes for
 * existing users until they edit it.
 */
data class NotificationCenterPreferences(
    /** While the sheet is being pulled it is see-through (Home visible); the wallpaper appears once fully open. */
    val seeThroughPull: Boolean = true,
    /** Closing (swipe up / Back): the sheet keeps its wallpaper while it slides away instead of going see-through again. */
    val closeKeepsWallpaper: Boolean = true,
    /** Own wallpaper of the Notification Center: 0 = none (uses the Home / Lock wallpaper), otherwise a stamp that changes whenever a new one is picked. */
    val wallpaperVersion: Long = 0L,
    /** Closing: a wallpaper (the Notification Center's own) stays behind the sheet; Home's apps only appear (spring) once the sheet is gone. */
    val closeBackdrop: Boolean = true,
    /** Closing over Home: the icons and widgets spring back in like after unlocking with the PIN. */
    val homeSpring: Boolean = true,
    // --- Pull feel ("sensitivity"). Lower gain / higher thresholds / lower stiffness = slower, heavier.
    /** How far the sheet follows the finger (1 = 1:1). */
    val pullGain: Float = DEFAULT_PULL_GAIN,
    /** Fraction of the screen the sheet must be pulled before it stays open when let go. */
    val openThreshold: Float = DEFAULT_OPEN_THRESHOLD,
    /** Release speed (dp/s) above which a flick opens / closes regardless of distance. Higher = harder to flick. */
    val flingThresholdDp: Float = DEFAULT_FLING_DP,
    /** Multiplies the touch slop: how far the finger must move before the pull starts. */
    val startSlopFactor: Float = DEFAULT_START_SLOP,
    /** Spring stiffness of the open / close animation. Lower = slower. */
    val springStiffness: Float = DEFAULT_STIFFNESS,
    // --- Everywhere (over every app, not only Home). Needs the Hoisly accessibility service.
    val globalEnabled: Boolean = true,
    /** Keep the pull strip in landscape. Off = no strip in landscape (like the Control Center strips). */
    val globalLandscape: Boolean = true,
    /** Height of the invisible pull strip at the very top of the screen. */
    val globalStripHeightDp: Float = DEFAULT_STRIP_HEIGHT_DP,
    /** Tint the strip so its size can be seen while adjusting it. */
    val globalShowStrip: Boolean = false,
    val preset: String = LockPreset.IOS_GLASS.id,
    val clockStyle: String = "preset",
    val clockFont: String = "original",
    val clockTint: String = DEFAULT_CLOCK_TINT,
    val clockBrightness: Float = DEFAULT_CLOCK_BRIGHTNESS,
    val clockOffsetY: Float = DEFAULT_CLOCK_OFFSET_Y,
    val showDate: Boolean = true,
    val datePattern: String = "EEEE, d MMM",
    val showWidgets: Boolean = true,
    val showMusic: Boolean = true,
    val showNotifications: Boolean = true,
    val notificationStyle: String = "glass",
    val showHello: Boolean = false,
    val shortcutApp1: String = "",
    val shortcutApp2: String = "",
    // --- Clock look of its own (same controls as the Lock Screen edit mode). Seeded from the Lock Screen the first time.
    /** Thickness of the clock digits. -1 = thinnest, 0 = the font as it is, 1 = boldest. */
    val clockWeight: Float = DEFAULT_CLOCK_WEIGHT,
    val clockStretchX: Float = 1f,
    val clockStretchY: Float = 1f,
    /** The clock passes BEHIND the subject of the Notification Center wallpaper (cut out automatically, like the Lock Screen). */
    val clockDepth: Boolean = true,
    /** "glass" or "silver" digits. */
    val clockLook: String = "glass",
    /** Left widget, see LockRingWidget. */
    val widgetKind: String = "info",
) {
    fun normalized(): NotificationCenterPreferences = copy(
        pullGain = pullGain.coerceIn(MIN_PULL_GAIN, MAX_PULL_GAIN),
        openThreshold = openThreshold.coerceIn(MIN_OPEN_THRESHOLD, MAX_OPEN_THRESHOLD),
        flingThresholdDp = flingThresholdDp.coerceIn(MIN_FLING_DP, MAX_FLING_DP),
        startSlopFactor = startSlopFactor.coerceIn(MIN_START_SLOP, MAX_START_SLOP),
        springStiffness = springStiffness.coerceIn(MIN_STIFFNESS, MAX_STIFFNESS),
        globalStripHeightDp = globalStripHeightDp.coerceIn(MIN_STRIP_HEIGHT_DP, MAX_STRIP_HEIGHT_DP),
        preset = LockPreset.from(preset).id,
        clockStyle = clockStyle.takeIf { it in setOf("preset", "glass", "minimal") } ?: "preset",
        clockFont = clockFont.takeIf { it in CLOCK_FONT_IDS } ?: "original",
        clockTint = clockTint.takeIf { it in CLOCK_TINTS } ?: DEFAULT_CLOCK_TINT,
        clockBrightness = clockBrightness.coerceIn(MIN_CLOCK_BRIGHTNESS, MAX_CLOCK_BRIGHTNESS),
        clockOffsetY = clockOffsetY.coerceIn(MIN_NC_CLOCK_OFFSET_Y, MAX_NC_CLOCK_OFFSET_Y),
        clockWeight = clockWeight.coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT),
        clockStretchX = clockStretchX.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        clockStretchY = clockStretchY.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        wallpaperVersion = wallpaperVersion.coerceAtLeast(0L),
        notificationStyle = notificationStyle.takeIf { it in setOf("glass", "compact") } ?: "glass",
        datePattern = datePattern.takeIf { it in DATE_PATTERNS } ?: "EEEE, d MMM",
        shortcutApp1 = shortcutApp1.take(200),
        shortcutApp2 = shortcutApp2.take(200),
    )

    /** Tampilan Notification Center sama dengan Lock Screen, kecuali Depth Effect. */
    fun applyTo(base: LockScreenPreferences): LockScreenPreferences = base

    /** Setelan NC (tarikan, wallpaper) dengan seluruh tampilan diambil dari Lock Screen. */
    fun mirror(l: LockScreenPreferences): NotificationCenterPreferences = copy(
        preset = l.preset, clockStyle = l.clockStyle, clockFont = l.clockFont, clockTint = l.clockTint,
        clockBrightness = l.clockBrightness, clockOffsetY = l.clockOffsetY, showDate = l.showDate,
        datePattern = l.datePattern, showWidgets = l.showWidgets, showMusic = l.showMusic,
        showNotifications = l.showNotifications, notificationStyle = l.notificationStyle,
        showHello = l.showHello, shortcutApp1 = l.shortcutApp1, shortcutApp2 = l.shortcutApp2,
        clockWeight = l.clockWeight, clockStretchX = l.clockStretchX, clockStretchY = l.clockStretchY,
        clockLook = l.clockLook, widgetKind = l.lockWidgetKind,
    )

    /** The pull feel as the gesture code wants it. */
    fun tuning(): NcTuning = NcTuning(
        pullGain = pullGain, openThreshold = openThreshold, flingThresholdDp = flingThresholdDp,
        startSlopFactor = startSlopFactor, stiffness = springStiffness,
    )

    /** Same prefs with the whole pull feel replaced by a ready-made profile. */
    fun withFeel(feel: NcFeel): NotificationCenterPreferences = copy(
        pullGain = feel.pullGain, openThreshold = feel.openThreshold, flingThresholdDp = feel.flingThresholdDp,
        startSlopFactor = feel.startSlopFactor, springStiffness = feel.stiffness,
    )

    /** Which ready-made profile the current values match exactly (null = custom). */
    fun matchingFeel(): NcFeel? = NcFeel.values().firstOrNull {
        it.pullGain == pullGain && it.openThreshold == openThreshold && it.flingThresholdDp == flingThresholdDp &&
            it.startSlopFactor == startSlopFactor && it.stiffness == springStiffness
    }

    companion object {
        /** The clock can also be moved UP (negative) from the Notification Center settings. */
        const val MIN_NC_CLOCK_OFFSET_Y = -90f
        const val MAX_NC_CLOCK_OFFSET_Y = 120f
        const val DEFAULT_PULL_GAIN = 1.2f
        const val MIN_PULL_GAIN = 0.5f
        const val MAX_PULL_GAIN = 2.2f
        const val DEFAULT_OPEN_THRESHOLD = 0.30f
        const val MIN_OPEN_THRESHOLD = 0.10f
        const val MAX_OPEN_THRESHOLD = 0.60f
        const val DEFAULT_FLING_DP = 330f
        const val MIN_FLING_DP = 120f
        const val MAX_FLING_DP = 900f
        const val DEFAULT_START_SLOP = 1f
        const val MIN_START_SLOP = 1f
        const val MAX_START_SLOP = 4f
        const val DEFAULT_STIFFNESS = 380f
        const val MIN_STIFFNESS = 120f
        const val MAX_STIFFNESS = 900f
        const val DEFAULT_STRIP_HEIGHT_DP = 12f
        const val MIN_STRIP_HEIGHT_DP = 12f
        const val MAX_STRIP_HEIGHT_DP = 60f

        private const val FILE = "hoisly_notification_center"
        private const val KEY_SEEDED = "seeded_v1"
        private const val KEY_SEE_THROUGH = "see_through_pull_v1"
        private const val KEY_CLOSE_KEEPS_WALLPAPER = "close_keeps_wallpaper_v1"
        private const val KEY_HOME_SPRING = "home_spring_v1"
        private const val KEY_WALLPAPER_VERSION = "wallpaper_version_v1"
        private const val KEY_CLOSE_BACKDROP = "close_backdrop_v1"
        private const val KEY_PULL_GAIN = "pull_gain_v1"
        private const val KEY_OPEN_THRESHOLD = "open_threshold_v1"
        private const val KEY_FLING = "fling_threshold_dp_v1"
        private const val KEY_START_SLOP = "start_slop_v1"
        private const val KEY_STIFFNESS = "spring_stiffness_v1"
        private const val KEY_GLOBAL = "global_enabled_v1"
        private const val KEY_GLOBAL_LANDSCAPE = "global_landscape_v1"
        private const val KEY_STRIP_HEIGHT = "global_strip_height_dp_v1"
        private const val KEY_STRIP_SHOW = "global_show_strip_v1"
        private const val KEY_PRESET = "preset"
        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_CLOCK_FONT = "clock_font"
        private const val KEY_CLOCK_TINT = "clock_tint"
        private const val KEY_BRIGHTNESS = "clock_brightness"
        private const val KEY_OFFSET = "clock_offset_y"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_DATE_PATTERN = "date_pattern"
        private const val KEY_SHOW_WIDGETS = "show_widgets"
        private const val KEY_SHOW_MUSIC = "show_music"
        private const val KEY_SHOW_NOTIFS = "show_notifications"
        private const val KEY_NOTIF_STYLE = "notification_style"
        private const val KEY_SHOW_HELLO = "show_hello"
        private const val KEY_SHORTCUT_1 = "shortcut_app_1"
        private const val KEY_SHORTCUT_2 = "shortcut_app_2"
        private const val KEY_CLOCK_WEIGHT = "clock_weight_v1"
        private const val KEY_STRETCH_X = "clock_stretch_x_v1"
        private const val KEY_STRETCH_Y = "clock_stretch_y_v1"
        private const val KEY_CLOCK_DEPTH = "nc_clock_depth_v2"

        val DATE_PATTERNS = setOf("EEEE, d MMM", "EEEE, d MMMM yyyy", "EEEE, d MMMM", "EEE, d MMM", "dd/MM/yyyy", "MMMM d, yyyy")

        private val mutable = MutableStateFlow(NotificationCenterPreferences())
        val state: StateFlow<NotificationCenterPreferences> = mutable
        @Volatile private var initialized = false

        @Synchronized
        fun reload(context: Context) {
            initialized = false
            init(context)
        }

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            LockScreenPreferences.init(context)
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            // Sekali saja: nyalakan depth effect Notification Center di pemasangan lama.
            if (!p.getBoolean("v202_depth", false)) {
                p.edit().putBoolean("v202_depth", true).putBoolean(KEY_CLOCK_DEPTH, true).apply()
            }
            if (!p.getBoolean(KEY_SEEDED, false)) {
                // First run: start from the current Lock Screen look so the sheet looks the same as before.
                val l = LockScreenPreferences.state.value
                val seeded = NotificationCenterPreferences(
                    preset = l.preset, clockStyle = l.clockStyle, clockFont = l.clockFont, clockTint = l.clockTint,
                    clockBrightness = l.clockBrightness, clockOffsetY = l.clockOffsetY, showDate = l.showDate,
                    datePattern = l.datePattern, showWidgets = l.showWidgets, showMusic = l.showMusic,
                    showNotifications = l.showNotifications, notificationStyle = l.notificationStyle,
                    showHello = l.showHello, shortcutApp1 = l.shortcutApp1, shortcutApp2 = l.shortcutApp2,
                    clockWeight = l.clockWeight, clockStretchX = l.clockStretchX, clockStretchY = l.clockStretchY,
                    clockLook = l.clockLook, widgetKind = l.lockWidgetKind,
                ).normalized()
                write(context, seeded)
                p.edit().putBoolean(KEY_SEEDED, true).apply()
                mutable.value = seeded
            } else {
                val d = NotificationCenterPreferences()
                mutable.value = NotificationCenterPreferences(
                    seeThroughPull = p.getBoolean(KEY_SEE_THROUGH, d.seeThroughPull),
                    closeKeepsWallpaper = p.getBoolean(KEY_CLOSE_KEEPS_WALLPAPER, d.closeKeepsWallpaper),
                    homeSpring = p.getBoolean(KEY_HOME_SPRING, d.homeSpring),
                    wallpaperVersion = p.getLong(KEY_WALLPAPER_VERSION, d.wallpaperVersion),
                    closeBackdrop = p.getBoolean(KEY_CLOSE_BACKDROP, d.closeBackdrop),
                    pullGain = p.getFloat(KEY_PULL_GAIN, d.pullGain),
                    openThreshold = p.getFloat(KEY_OPEN_THRESHOLD, d.openThreshold),
                    flingThresholdDp = p.getFloat(KEY_FLING, d.flingThresholdDp),
                    startSlopFactor = p.getFloat(KEY_START_SLOP, d.startSlopFactor),
                    springStiffness = p.getFloat(KEY_STIFFNESS, d.springStiffness),
                    globalEnabled = p.getBoolean(KEY_GLOBAL, d.globalEnabled),
                    globalLandscape = p.getBoolean(KEY_GLOBAL_LANDSCAPE, d.globalLandscape),
                    globalStripHeightDp = p.getFloat(KEY_STRIP_HEIGHT, d.globalStripHeightDp),
                    globalShowStrip = p.getBoolean(KEY_STRIP_SHOW, d.globalShowStrip),
                    preset = p.getString(KEY_PRESET, d.preset) ?: d.preset,
                    clockStyle = p.getString(KEY_CLOCK_STYLE, d.clockStyle) ?: d.clockStyle,
                    clockFont = p.getString(KEY_CLOCK_FONT, d.clockFont) ?: d.clockFont,
                    clockTint = p.getString(KEY_CLOCK_TINT, d.clockTint) ?: d.clockTint,
                    clockBrightness = p.getFloat(KEY_BRIGHTNESS, d.clockBrightness),
                    clockOffsetY = p.getFloat(KEY_OFFSET, d.clockOffsetY),
                    showDate = p.getBoolean(KEY_SHOW_DATE, d.showDate),
                    datePattern = p.getString(KEY_DATE_PATTERN, d.datePattern) ?: d.datePattern,
                    showWidgets = p.getBoolean(KEY_SHOW_WIDGETS, d.showWidgets),
                    showMusic = p.getBoolean(KEY_SHOW_MUSIC, d.showMusic),
                    showNotifications = p.getBoolean(KEY_SHOW_NOTIFS, d.showNotifications),
                    notificationStyle = p.getString(KEY_NOTIF_STYLE, d.notificationStyle) ?: d.notificationStyle,
                    showHello = p.getBoolean(KEY_SHOW_HELLO, d.showHello),
                    shortcutApp1 = p.getString(KEY_SHORTCUT_1, d.shortcutApp1) ?: d.shortcutApp1,
                    shortcutApp2 = p.getString(KEY_SHORTCUT_2, d.shortcutApp2) ?: d.shortcutApp2,
                    // Existing installs shared these with the Lock Screen: keep that look until the user edits it here.
                    clockWeight = p.getFloat(KEY_CLOCK_WEIGHT, LockScreenPreferences.state.value.clockWeight),
                    clockStretchX = p.getFloat(KEY_STRETCH_X, LockScreenPreferences.state.value.clockStretchX),
                    clockStretchY = p.getFloat(KEY_STRETCH_Y, LockScreenPreferences.state.value.clockStretchY),
                    clockDepth = p.getBoolean(KEY_CLOCK_DEPTH, true),
                    clockLook = p.getString("clock_look_v2", LockScreenPreferences.state.value.clockLook) ?: "glass",
                    widgetKind = p.getString("widget_kind", null) ?: LockScreenPreferences.state.value.lockWidgetKind,
                ).normalized()
            }
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (NotificationCenterPreferences) -> NotificationCenterPreferences) {
            init(context)
            val n = change(mutable.value).normalized()
            if (n == mutable.value) return
            mutable.value = n
            write(context, n)
        }

        /** Back to the default Notification Center look (does not touch the Lock Screen). */
        fun reset(context: Context) {
            NotificationCenterWallpaper.remove(context)
            NotificationCenterSubject.remove(context)
            update(context) { NotificationCenterPreferences() }
        }

        private fun write(context: Context, n: NotificationCenterPreferences) {
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_SEE_THROUGH, n.seeThroughPull)
                .putBoolean(KEY_CLOSE_KEEPS_WALLPAPER, n.closeKeepsWallpaper)
                .putBoolean(KEY_HOME_SPRING, n.homeSpring)
                .putLong(KEY_WALLPAPER_VERSION, n.wallpaperVersion)
                .putBoolean(KEY_CLOSE_BACKDROP, n.closeBackdrop)
                .putFloat(KEY_PULL_GAIN, n.pullGain)
                .putFloat(KEY_OPEN_THRESHOLD, n.openThreshold)
                .putFloat(KEY_FLING, n.flingThresholdDp)
                .putFloat(KEY_START_SLOP, n.startSlopFactor)
                .putFloat(KEY_STIFFNESS, n.springStiffness)
                .putBoolean(KEY_GLOBAL, n.globalEnabled)
                .putBoolean(KEY_GLOBAL_LANDSCAPE, n.globalLandscape)
                .putFloat(KEY_STRIP_HEIGHT, n.globalStripHeightDp)
                .putBoolean(KEY_STRIP_SHOW, n.globalShowStrip)
                .putString(KEY_PRESET, n.preset)
                .putString(KEY_CLOCK_STYLE, n.clockStyle)
                .putString(KEY_CLOCK_FONT, n.clockFont)
                .putString(KEY_CLOCK_TINT, n.clockTint)
                .putFloat(KEY_BRIGHTNESS, n.clockBrightness)
                .putFloat(KEY_OFFSET, n.clockOffsetY)
                .putBoolean(KEY_SHOW_DATE, n.showDate)
                .putString(KEY_DATE_PATTERN, n.datePattern)
                .putBoolean(KEY_SHOW_WIDGETS, n.showWidgets)
                .putBoolean(KEY_SHOW_MUSIC, n.showMusic)
                .putBoolean(KEY_SHOW_NOTIFS, n.showNotifications)
                .putString(KEY_NOTIF_STYLE, n.notificationStyle)
                .putBoolean(KEY_SHOW_HELLO, n.showHello)
                .putString(KEY_SHORTCUT_1, n.shortcutApp1)
                .putString(KEY_SHORTCUT_2, n.shortcutApp2)
                .putFloat(KEY_CLOCK_WEIGHT, n.clockWeight)
                .putFloat(KEY_STRETCH_X, n.clockStretchX)
                .putFloat(KEY_STRETCH_Y, n.clockStretchY)
                .putBoolean(KEY_CLOCK_DEPTH, n.clockDepth)
                .putString("clock_look_v2", n.clockLook)
                .putString("widget_kind", n.widgetKind)
                .apply()
        }
    }
}

/** The numbers the pull / release gesture runs on. See [NotificationCenterPreferences] for what each one does. */
data class NcTuning(
    val pullGain: Float = NotificationCenterPreferences.DEFAULT_PULL_GAIN,
    val openThreshold: Float = NotificationCenterPreferences.DEFAULT_OPEN_THRESHOLD,
    val flingThresholdDp: Float = NotificationCenterPreferences.DEFAULT_FLING_DP,
    val startSlopFactor: Float = NotificationCenterPreferences.DEFAULT_START_SLOP,
    val stiffness: Float = NotificationCenterPreferences.DEFAULT_STIFFNESS,
) {
    /** Closing is judged from the open end: only a SHORT swipe up (about 7% of the screen) is needed to really close. */
    val closeKeepOpenAbove: Float get() = (1f - openThreshold * 0.25f).coerceIn(0.85f, 0.95f)
}

/** Ready-made pull feels for the settings page. */
enum class NcFeel(
    val label: String,
    val hint: String,
    val pullGain: Float,
    val openThreshold: Float,
    val flingThresholdDp: Float,
    val startSlopFactor: Float,
    val stiffness: Float,
) {
    SLOW("Lambat", "Berat, harus ditarik jauh, animasi pelan", 0.8f, 0.42f, 520f, 1.6f, 220f),
    NORMAL("Normal", "Bawaan", 1.2f, 0.30f, 330f, 1f, 380f),
    FAST("Cepat", "Ringan, sedikit tarikan langsung terbuka", 1.6f, 0.20f, 220f, 1f, 600f),
}
