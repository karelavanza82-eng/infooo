package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings of the Hoisly lock screen.
 *
 * Lock Screen configuration. Visual components are independently persisted so users can mix clock,
 * font, widgets, music and notification styles. Android remains the only authentication authority:
 * PIN, pattern and biometrics are never replaced here.
 */
data class LockScreenPreferences(
    val enabled: Boolean = true,
    /** Show the clock-only always-on display after a double tap on the Hoisly lock screen. */
    val aodEnabled: Boolean = true,
    /** Legacy field retained for migration only; Lock Screen always follows the Home/System wallpaper. */
    val wallpaperUri: String = "",
    /** 0 = almost fully transparent glass clock, 1 = bright solid white clock. */
    val clockBrightness: Float = DEFAULT_CLOCK_BRIGHTNESS,
    /**
     * How far (dp) the date + clock block is moved DOWN from the top of the lock screen.
     */
    val clockOffsetY: Float = DEFAULT_CLOCK_OFFSET_Y,
    /**
     * Distance (dp) from the top edge of the screen to the date + clock block, set freely in the lock-screen editor.
     * Independent of the status bar and the island clearance. [CLOCK_GAP_AUTO] (negative) = the old automatic position.
     */
    val clockGapDp: Float = HOISLY_CLOCK_GAP_DP,
    /** Width of the large glass clock as a fraction of the available screen width. */
    val clockWidthFraction: Float = DEFAULT_CLOCK_WIDTH_FRACTION,
    /** Height of the large glass clock as a fraction of the available screen height. */
    val clockHeightFraction: Float = DEFAULT_CLOCK_HEIGHT_FRACTION,
    /** Accent tint used by the custom Hoisly glass clock renderer. */
    val clockTint: String = DEFAULT_CLOCK_TINT,
    /** Look of the lock screen, see [LockPreset]. */
    val preset: String = LockPreset.IOS_GLASS.id,
    /** Show the clock-side widgets of the preset (battery, weather, day). */
    val showWidgets: Boolean = true,
    /** Show the glass music card. */
    val showMusic: Boolean = true,
    /** Show the notification stack. */
    val showNotifications: Boolean = true,
    /** Name shown by presets that print one ("Piannn`" in the originals). Empty = the phone's name. */
    val ownerName: String = "",
    /** Replaces the first banner line of presets that have one. Empty = the preset's own text. */
    val bannerText: String = "",
    /** Independently selectable clock typeface for the iOS glass clock. */
    val clockFont: String = "original",
    /** preset = use preset-native clock; glass/minimal can be mixed with any wallpaper. */
    val clockStyle: String = "preset",
    /** iOS glass or compact notification cards. */
    val notificationStyle: String = "glass",
    /** Date can be shown independently from the selected preset. */
    val showDate: Boolean = true,
    /** User-selected lock-screen clock format. */
    val is24Hour: Boolean = true,
    /** Render the lock-screen clock as two stacked hour/minute lines. */
    val clockVertical: Boolean = false,
    /** User-selected date presentation pattern. */
    val datePattern: String = "EEEE, d MMM",
    /** The "hello" widget replaces the two app shortcuts at the bottom right. */
    val showHello: Boolean = false,
    /** Package of the first / second app shortcut. Empty = the default one (Spotify / TikTok). */
    val shortcutApp1: String = "",
    val shortcutApp2: String = "",
    /** Notification Center: swiping down in a zone near the top of Home pulls down a copy of the lock screen (no PIN). */
    val ncEnabled: Boolean = true,
    /** Distance (dp) from the top edge of the screen to the top of the swipe zone. */
    val ncZoneTopDp: Float = DEFAULT_NC_ZONE_TOP_DP,
    /** Height (dp) of the swipe zone. */
    val ncZoneHeightDp: Float = DEFAULT_NC_ZONE_HEIGHT_DP,
    /** Draw a faint guide over the swipe zone on Home while the user is adjusting it. */
    val ncShowGuide: Boolean = false,
    /** Edit mode (double tap on the home bar): thickness of the clock digits. -1 = thinnest, 0 = the font as it is, 1 = boldest. */
    val clockWeight: Float = USER_DEFAULT_CLOCK_WEIGHT,
    /** Ukuran jam: 1 = selebar layar, lebih kecil = ada jarak di pinggir. */
    val clockScale: Float = 1f,
    /** Edit mode: finger-resized clock. 1 = the original size; width and height are stretched independently. */
    val clockStretchX: Float = 1f,
    val clockStretchY: Float = HOISLY_CLOCK_STRETCH_Y,
    /** Edit mode (hold the clock): the clock passes BEHIND the wallpaper's subject (cut out automatically). */
    val clockDepth: Boolean = true,
    /** Edit mode (tap the left widget): info | ring_battery | ring_storage | ring_day. */
    val lockWidgetKind: String = "info",
    /** Widget under the clock: "auto" (Hoisly 3 = its widget row, others = none), "none" or any id of [LockWidgetOptions]. */
    val clockWidget: String = LOCK_CLOCK_WIDGET_AUTO,
    /** glass (Liquid Fake preset: see-through frosted digits) or silver (polished silver digits). */
    val clockLook: String = "glass",
    /** Mode jam: false = solid, true = Hoisly Liquid Glass. */
    val clockLiquid: Boolean = false,
    val clockGlassBlur: Float = 0.45f,
    val clockGlassClarity: Float = 0.65f,
    /** Jam kecil, menyatu dengan tanggal. */
    val clockCompact: Boolean = false,
    /**
     * Clock size / thickness / position of the preset that is NOT on screen. Hoisly 1 (horizontal clock) and Hoisly 2
     * (stacked clock) each keep their own; switching preset swaps these with the live clock fields (see [switchPreset]).
     */
    val altClockStretchX: Float = 1f,
    val altClockStretchY: Float = 1f,
    val altClockWeight: Float = 0f,
    val altClockGapDp: Float = CLOCK_GAP_AUTO,
    /**
     * Clock size / thickness / position of every preset that is NOT on screen, by preset id (Hoisly 1, 2 and 3 each keep their own).
     * Replaces the single "alt" slot, which could only hold one other preset.
     */
    val parkedClocks: Map<String, ClockSlot> = emptyMap(),
) {
    /** The same settings with [presetId] on screen; the clock size / thickness / position are swapped with that preset's own. */
    fun withPreset(presetId: String): LockScreenPreferences {
        val target = LockPreset.from(presetId).id
        if (preset == target) return this
        val here = ClockSlot(clockStretchX, clockStretchY, clockWeight, clockGapDp, clockDepth)
        val there = parkedClocks[target] ?: ClockSlot()
        return copy(
            preset = target,
            clockStretchX = there.stretchX, clockStretchY = there.stretchY,
            clockWeight = there.weight, clockGapDp = there.gapDp,
            // Depth effect is separate per preset: Hoisly 1 / 2 / 3 each keep their own on / off.
            clockDepth = there.depth,
            parkedClocks = parkedClocks - target + (preset to here),
        )
    }

    fun normalized(): LockScreenPreferences = copy(
        clockBrightness = clockBrightness.coerceIn(MIN_CLOCK_BRIGHTNESS, MAX_CLOCK_BRIGHTNESS),
        clockOffsetY = clockOffsetY.coerceIn(MIN_CLOCK_OFFSET_Y, MAX_CLOCK_OFFSET_Y),
        clockGapDp = if (clockGapDp < 0f) CLOCK_GAP_AUTO else clockGapDp.coerceIn(0f, MAX_CLOCK_GAP_DP),
        clockWidthFraction = clockWidthFraction.coerceIn(MIN_CLOCK_WIDTH_FRACTION, MAX_CLOCK_WIDTH_FRACTION),
        clockHeightFraction = clockHeightFraction.coerceIn(MIN_CLOCK_HEIGHT_FRACTION, MAX_CLOCK_HEIGHT_FRACTION),
        clockTint = clockTint.takeIf { it in CLOCK_TINTS } ?: DEFAULT_CLOCK_TINT,
        clockWeight = clockWeight.coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT),
        clockScale = clockScale.coerceIn(0.5f, MAX_CLOCK_SCALE),
        clockStretchX = clockStretchX.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        clockStretchY = clockStretchY.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        clockLook = clockLook.takeIf { it == "glass" || it == "silver" } ?: "glass",
        altClockStretchX = altClockStretchX.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        altClockStretchY = altClockStretchY.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        altClockWeight = altClockWeight.coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT),
        altClockGapDp = if (altClockGapDp < 0f) CLOCK_GAP_AUTO else altClockGapDp.coerceIn(0f, MAX_CLOCK_GAP_DP),
        lockWidgetKind = lockWidgetKind.takeIf { it in LockWidgetIds } ?: "info",
        clockWidget = clockWidget.takeIf { it == LOCK_CLOCK_WIDGET_AUTO || it in LockWidgetIds } ?: LOCK_CLOCK_WIDGET_AUTO,
        parkedClocks = parkedClocks.mapValues { it.value.normalized() },
        preset = LockPreset.from(preset).id,
        ownerName = ownerName.take(MAX_LOCK_TEXT),
        bannerText = bannerText.take(MAX_LOCK_TEXT),
        clockFont = clockFont.takeIf { it in CLOCK_FONT_IDS } ?: "original",
        clockStyle = clockStyle.takeIf { it in setOf("preset", "glass", "minimal") } ?: "preset",
        notificationStyle = notificationStyle.takeIf { it in setOf("glass", "compact") } ?: "glass",
        shortcutApp1 = shortcutApp1.take(200),
        shortcutApp2 = shortcutApp2.take(200),
        ncZoneTopDp = ncZoneTopDp.coerceIn(MIN_NC_ZONE_TOP_DP, MAX_NC_ZONE_TOP_DP),
        ncZoneHeightDp = ncZoneHeightDp.coerceIn(MIN_NC_ZONE_HEIGHT_DP, MAX_NC_ZONE_HEIGHT_DP),
        datePattern = datePattern.takeIf { it in setOf("EEEE, d MMM", "EEEE, d MMMM yyyy", "EEEE, d MMMM", "EEE, d MMM", "dd/MM/yyyy", "MMMM d, yyyy") } ?: "EEEE, d MMM",
    )

    companion object {
        private const val FILE = "hoisly_lockscreen"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_AOD_ENABLED = "aod_enabled_v1"
        private const val KEY_WALLPAPER = "v2_wallpaper_uri"
        private const val KEY_BRIGHTNESS = "v3_clock_brightness"
        private const val KEY_CLOCK_OFFSET = "v4_clock_offset_y"
        private const val KEY_CLOCK_GAP = "v7_clock_gap_dp"
        private const val KEY_CLOCK_WIDTH = "v5_clock_width_fraction"
        private const val KEY_CLOCK_HEIGHT = "v5_clock_height_fraction"
        private const val KEY_CLOCK_TINT = "v6_clock_tint"
        /** Removed setting: navigation is no longer blocked. The stored value is dropped on first load. */
        private const val LEGACY_KEY_SHIZUKU_LOCK = "shizuku_lock"
        private const val KEY_PRESET = "preset"
        private const val KEY_SHOW_WIDGETS = "show_widgets"
        private const val KEY_SHOW_MUSIC = "show_music"
        private const val KEY_SHOW_NOTIFS = "show_notifications"
        private const val KEY_OWNER = "owner_name"
        private const val KEY_BANNER = "banner_text"
        private const val KEY_CLOCK_FONT = "clock_font"
        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_NOTIFICATION_STYLE = "notification_style"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_24_HOUR = "clock_24_hour_v2"
        private const val KEY_CLOCK_VERTICAL = "clock_vertical_v1"  // v2: old saved value was 12-hour by default; start fresh at 24-hour
        private const val KEY_DATE_PATTERN = "date_pattern_v1"
        private const val KEY_SHOW_HELLO = "show_hello"
        private const val KEY_SHORTCUT_1 = "shortcut_app_1"
        private const val KEY_SHORTCUT_2 = "shortcut_app_2"
        private const val KEY_NC_ENABLED = "nc_enabled_v1"
        private const val KEY_NC_ZONE_TOP = "nc_zone_top_dp_v1"
        private const val KEY_NC_ZONE_HEIGHT = "nc_zone_height_dp_v1"
        private const val KEY_NC_GUIDE = "nc_show_guide_v1"
        private const val KEY_CLOCK_WEIGHT = "clock_weight_v2"
        private const val KEY_CLOCK_STRETCH_X = "clock_stretch_x_v1"
        private const val KEY_CLOCK_STRETCH_Y = "clock_stretch_y_v1"
        private const val KEY_CLOCK_DEPTH = "clock_depth_v1"
        private const val KEY_WIDGET_KIND = "lock_widget_kind_v1"
        private const val KEY_CLOCK_WIDGET = "lock_clock_widget_v1"
        private const val KEY_CLOCK_LOOK = "clock_look_v2"
        private const val KEY_ALT_STRETCH_X = "alt_clock_stretch_x_v1"
        private const val KEY_ALT_STRETCH_Y = "alt_clock_stretch_y_v1"
        private const val KEY_ALT_WEIGHT = "alt_clock_weight_v1"
        private const val KEY_ALT_GAP = "alt_clock_gap_v1"
        private const val KEY_PARKED = "parked_clocks_v1"
        private const val LEGACY_KEY_PIN_HASH = "hoisly_pin_hash"

        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        /** Short diagnostic of the last attempt to show the lock screen (shown in settings). */
        val lastLaunch = MutableStateFlow("No attempt since the app was opened")

        /** True while the Hoisly lock screen is on screen. */
        @Volatile var visible = false

        /** True only while the minimal AOD surface is visible; consumed by the status-bar overlay. */
        @Volatile var aodActive = false
            private set
        val aodActiveState = MutableStateFlow(false)

        fun setAodActive(active: Boolean) {
            aodActive = active
            aodActiveState.value = active
        }

        /** True from the moment the lock screen was shown until the device is unlocked or the screen turns off. */
        @Volatile var sessionActive = false

        @Synchronized
        fun reload(context: Context) {
            initialized = false
            init(context)
        }

        /** Sekali saja: pasang tampilan bawaan baru (ukuran, tebal, depth, warna) untuk Hoisly 1. */
        private fun applyV201Look(app: Context, p: android.content.SharedPreferences) {
            if (p.getBoolean("v201_look", false)) return
            val edit = p.edit().putBoolean("v201_look", true)
            if (LockPreset.from(p.getString(KEY_PRESET, null) ?: LockPreset.IOS_GLASS.id) == LockPreset.IOS_GLASS) {
                edit.putFloat(KEY_CLOCK_WEIGHT, USER_DEFAULT_CLOCK_WEIGHT)
                    .putFloat(KEY_CLOCK_STRETCH_X, 1f)
                    .putFloat(KEY_CLOCK_STRETCH_Y, HOISLY_CLOCK_STRETCH_Y)
                    .putBoolean(KEY_CLOCK_DEPTH, true)
            }
            edit.apply()
            val colors = app.getSharedPreferences("widget_colors", Context.MODE_PRIVATE).edit()
            listOf("_text", "_text_base", "_text_shade").forEach {
                colors.remove("lock_clock$it").remove("lock_date$it")
            }
            colors.remove("lock_nc_clock_text").remove("lock_nc_clock_own")
            colors.putInt("lock_date_text", HOISLY_DATE_ARGB).apply()
            com.hoisly.launcher.ui.widgets.WidgetColors.reload(app)
        }

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val d = LockScreenPreferences()
            applyV201Look(context.applicationContext, p)
            // Sekali saja: pasang jarak tanggal/jam bawaan yang baru.
            if (!p.getBoolean("v202_gap", false)) {
                val edit = p.edit().putBoolean("v202_gap", true)
                if (LockPreset.from(p.getString(KEY_PRESET, null) ?: d.preset) == LockPreset.IOS_GLASS) {
                    edit.putFloat(KEY_CLOCK_GAP, HOISLY_CLOCK_GAP_DP)
                }
                edit.apply()
            }
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean(KEY_ENABLED, d.enabled),
                aodEnabled = p.getBoolean(KEY_AOD_ENABLED, d.aodEnabled),
                wallpaperUri = "",
                clockBrightness = p.getFloat(KEY_BRIGHTNESS, d.clockBrightness),
                clockOffsetY = p.getFloat(KEY_CLOCK_OFFSET, d.clockOffsetY),
                clockGapDp = p.getFloat(KEY_CLOCK_GAP, d.clockGapDp),
                clockWidthFraction = p.getFloat(KEY_CLOCK_WIDTH, d.clockWidthFraction),
                clockHeightFraction = p.getFloat(KEY_CLOCK_HEIGHT, d.clockHeightFraction),
                clockTint = p.getString(KEY_CLOCK_TINT, d.clockTint) ?: d.clockTint,
                preset = p.getString(KEY_PRESET, d.preset) ?: d.preset,
                showWidgets = p.getBoolean(KEY_SHOW_WIDGETS, d.showWidgets),
                showMusic = p.getBoolean(KEY_SHOW_MUSIC, d.showMusic),
                showNotifications = p.getBoolean(KEY_SHOW_NOTIFS, d.showNotifications),
                ownerName = p.getString(KEY_OWNER, d.ownerName) ?: d.ownerName,
                bannerText = p.getString(KEY_BANNER, d.bannerText) ?: d.bannerText,
                clockFont = p.getString(KEY_CLOCK_FONT, d.clockFont) ?: d.clockFont,
                clockStyle = p.getString(KEY_CLOCK_STYLE, d.clockStyle) ?: d.clockStyle,
                notificationStyle = p.getString(KEY_NOTIFICATION_STYLE, d.notificationStyle) ?: d.notificationStyle,
                showDate = p.getBoolean(KEY_SHOW_DATE, d.showDate),
                is24Hour = p.getBoolean(KEY_24_HOUR, d.is24Hour),
                clockVertical = p.getBoolean(KEY_CLOCK_VERTICAL, d.clockVertical),
                datePattern = p.getString(KEY_DATE_PATTERN, d.datePattern) ?: d.datePattern,
                showHello = p.getBoolean(KEY_SHOW_HELLO, d.showHello),
                shortcutApp1 = p.getString(KEY_SHORTCUT_1, d.shortcutApp1) ?: d.shortcutApp1,
                shortcutApp2 = p.getString(KEY_SHORTCUT_2, d.shortcutApp2) ?: d.shortcutApp2,
                ncEnabled = p.getBoolean(KEY_NC_ENABLED, d.ncEnabled),
                ncZoneTopDp = p.getFloat(KEY_NC_ZONE_TOP, d.ncZoneTopDp),
                ncZoneHeightDp = p.getFloat(KEY_NC_ZONE_HEIGHT, d.ncZoneHeightDp),
                ncShowGuide = p.getBoolean(KEY_NC_GUIDE, d.ncShowGuide),
                clockWeight = p.getFloat(KEY_CLOCK_WEIGHT, d.clockWeight),
                clockScale = p.getFloat("clock_scale_v1", d.clockScale),
                clockStretchX = p.getFloat(KEY_CLOCK_STRETCH_X, d.clockStretchX),
                clockStretchY = p.getFloat(KEY_CLOCK_STRETCH_Y, d.clockStretchY),
                clockDepth = p.getBoolean(KEY_CLOCK_DEPTH, d.clockDepth),
                lockWidgetKind = p.getString(KEY_WIDGET_KIND, d.lockWidgetKind) ?: d.lockWidgetKind,
                clockWidget = p.getString(KEY_CLOCK_WIDGET, d.clockWidget) ?: d.clockWidget,
                clockLook = p.getString(KEY_CLOCK_LOOK, d.clockLook) ?: d.clockLook,
                clockLiquid = p.getBoolean("clock_liquid", d.clockLiquid),
                clockGlassBlur = p.getFloat("clock_glass_blur", d.clockGlassBlur).coerceIn(0f, 1f),
                clockGlassClarity = p.getFloat("clock_glass_clarity", d.clockGlassClarity).coerceIn(0f, 1f),
                clockCompact = p.getBoolean("clock_compact", false),
                altClockStretchX = p.getFloat(KEY_ALT_STRETCH_X, d.altClockStretchX),
                altClockStretchY = p.getFloat(KEY_ALT_STRETCH_Y, d.altClockStretchY),
                altClockWeight = p.getFloat(KEY_ALT_WEIGHT, d.altClockWeight),
                altClockGapDp = p.getFloat(KEY_ALT_GAP, d.altClockGapDp),
                parkedClocks = ClockSlot.decodeAll(p.getString(KEY_PARKED, null)) ?: run {
                    // First start after the update: the old single "alt" slot belonged to the other of Hoisly 1 / Hoisly 2.
                    val activeId = LockPreset.from(p.getString(KEY_PRESET, d.preset) ?: d.preset).id
                    val otherId = if (activeId == LockPreset.HOISLY_2.id) LockPreset.IOS_GLASS.id else LockPreset.HOISLY_2.id
                    mapOf(otherId to ClockSlot(
                        p.getFloat(KEY_ALT_STRETCH_X, 1f), p.getFloat(KEY_ALT_STRETCH_Y, 1f),
                        p.getFloat(KEY_ALT_WEIGHT, 0f), p.getFloat(KEY_ALT_GAP, CLOCK_GAP_AUTO),
                    ))
                },
            ).normalized()
            // The Hoisly-only PIN was removed: drop any stored hash.
            if (p.contains(LEGACY_KEY_PIN_HASH) || p.contains(LEGACY_KEY_SHIZUKU_LOCK)) {
                p.edit().remove(LEGACY_KEY_PIN_HASH).remove(LEGACY_KEY_SHIZUKU_LOCK).apply()
            }
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (LockScreenPreferences) -> LockScreenPreferences) {
            init(context)
            val n = change(mutable.value).normalized()
            if (n == mutable.value) return
            mutable.value = n
            write(context, n)
        }

        /**
         * Chooses the lock-screen preset ("Hoisly 1" / "Hoisly 2" / "Hoisly 3"). Each preset keeps its own clock size, thickness and position:
         * the live values are put away and the other preset's values come back. Everything else (wallpaper, depth effect,
         * clock colour / look, date) is shared and stays as it is.
         */
        fun switchPreset(context: Context, presetId: String) = update(context) { it.withPreset(presetId) }

        /** Back to the default look (system wallpaper, default clock brightness); keeps the on/off switch. */
        fun reset(context: Context) = update(context) {
            LockScreenPreferences(
                enabled = it.enabled,
                ncEnabled = it.ncEnabled, ncZoneTopDp = it.ncZoneTopDp,
                ncZoneHeightDp = it.ncZoneHeightDp, ncShowGuide = it.ncShowGuide,
            )
        }

        private fun write(context: Context, n: LockScreenPreferences) {
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, n.enabled)
                .putBoolean(KEY_AOD_ENABLED, n.aodEnabled)
                .remove(KEY_WALLPAPER)
                .putFloat(KEY_BRIGHTNESS, n.clockBrightness)
                .putFloat(KEY_CLOCK_OFFSET, n.clockOffsetY)
                .putFloat(KEY_CLOCK_GAP, n.clockGapDp)
                .putFloat(KEY_CLOCK_WIDTH, n.clockWidthFraction)
                .putFloat(KEY_CLOCK_HEIGHT, n.clockHeightFraction)
                .putString(KEY_CLOCK_TINT, n.clockTint)
                .putString(KEY_PRESET, n.preset)
                .putBoolean(KEY_SHOW_WIDGETS, n.showWidgets)
                .putBoolean(KEY_SHOW_MUSIC, n.showMusic)
                .putBoolean(KEY_SHOW_NOTIFS, n.showNotifications)
                .putString(KEY_OWNER, n.ownerName)
                .putString(KEY_BANNER, n.bannerText)
                .putString(KEY_CLOCK_FONT, n.clockFont)
                .putString(KEY_CLOCK_STYLE, n.clockStyle)
                .putString(KEY_NOTIFICATION_STYLE, n.notificationStyle)
                .putBoolean(KEY_SHOW_DATE, n.showDate)
                .putBoolean(KEY_24_HOUR, n.is24Hour)
                .putBoolean(KEY_CLOCK_VERTICAL, n.clockVertical)
                .putString(KEY_DATE_PATTERN, n.datePattern)
                .putBoolean(KEY_SHOW_HELLO, n.showHello)
                .putString(KEY_SHORTCUT_1, n.shortcutApp1)
                .putString(KEY_SHORTCUT_2, n.shortcutApp2)
                .putBoolean(KEY_NC_ENABLED, n.ncEnabled)
                .putFloat(KEY_NC_ZONE_TOP, n.ncZoneTopDp)
                .putFloat(KEY_NC_ZONE_HEIGHT, n.ncZoneHeightDp)
                .putBoolean(KEY_NC_GUIDE, n.ncShowGuide)
                .putFloat(KEY_CLOCK_WEIGHT, n.clockWeight)
                .putFloat("clock_scale_v1", n.clockScale)
                .putFloat(KEY_CLOCK_STRETCH_X, n.clockStretchX)
                .putFloat(KEY_CLOCK_STRETCH_Y, n.clockStretchY)
                .putBoolean(KEY_CLOCK_DEPTH, n.clockDepth)
                .putString(KEY_WIDGET_KIND, n.lockWidgetKind)
                .putString(KEY_CLOCK_WIDGET, n.clockWidget)
                .putString(KEY_CLOCK_LOOK, n.clockLook)
                .putBoolean("clock_liquid", n.clockLiquid)
                .putFloat("clock_glass_blur", n.clockGlassBlur)
                .putFloat("clock_glass_clarity", n.clockGlassClarity)
                .putBoolean("clock_compact", n.clockCompact)
                .putFloat(KEY_ALT_STRETCH_X, n.altClockStretchX)
                .putFloat(KEY_ALT_STRETCH_Y, n.altClockStretchY)
                .putFloat(KEY_ALT_WEIGHT, n.altClockWeight)
                .putFloat(KEY_ALT_GAP, n.altClockGapDp)
                .putString(KEY_PARKED, ClockSlot.encodeAll(n.parkedClocks))
                .apply()
        }
    }
}

/** Clock size / thickness / position of one lock-screen preset, kept while another preset is on screen. */
data class ClockSlot(
    val stretchX: Float = 1f,
    val stretchY: Float = 1f,
    val weight: Float = USER_DEFAULT_CLOCK_WEIGHT,
    val gapDp: Float = CLOCK_GAP_AUTO,
    /** Depth effect of this preset (on / off). */
    val depth: Boolean = false,
) {
    fun normalized() = ClockSlot(
        stretchX.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        stretchY.coerceIn(MIN_CLOCK_STRETCH, MAX_CLOCK_STRETCH),
        weight.coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT),
        if (gapDp < 0f) CLOCK_GAP_AUTO else gapDp.coerceIn(0f, MAX_CLOCK_GAP_DP),
        depth,
    )

    companion object {
        /** "id=sx;sy;w;gap|id=..."; null when nothing was stored yet. */
        fun decodeAll(text: String?): Map<String, ClockSlot>? {
            if (text == null) return null
            return text.split('|').filter { it.contains('=') }.mapNotNull { entry ->
                val (id, v) = entry.split('=', limit = 2)
                val f = v.split(';').mapNotNull { it.toFloatOrNull() }
                when (f.size) { 4 -> id to ClockSlot(f[0], f[1], f[2], f[3]); 5 -> id to ClockSlot(f[0], f[1], f[2], f[3], f[4] > 0.5f); else -> null }
            }.toMap()
        }

        fun encodeAll(map: Map<String, ClockSlot>): String =
            map.entries.joinToString("|") { (id, c) -> "$id=${c.stretchX};${c.stretchY};${c.weight};${c.gapDp};${if (c.depth) 1 else 0}" }
    }
}

/** Longest owner / banner text the customiser accepts. */
const val MAX_LOCK_TEXT = 24

const val MIN_CLOCK_BRIGHTNESS = 0f
const val MAX_CLOCK_BRIGHTNESS = 1f
/** Matches the see-through glass clock of the "PRESET V11 iOS GLASS" reference. */
const val DEFAULT_CLOCK_BRIGHTNESS = 0.35f

/** Range of the clock height setting, in dp moved down from the top. 0 = the old (highest) position. */
const val MIN_CLOCK_OFFSET_Y = 0f
const val MAX_CLOCK_OFFSET_Y = 120f
const val DEFAULT_CLOCK_OFFSET_Y = 24f
/** Free clock position (dp from the top edge of the screen); negative = automatic. */
const val CLOCK_GAP_AUTO = -1f
/** Jarak bawaan tanggal + jam dari tepi atas layar (Hoisly 1), Lock Screen dan Notification Center. */
const val HOISLY_CLOCK_GAP_DP = 56f
const val MAX_CLOCK_GAP_DP = 260f
const val MIN_CLOCK_WIDTH_FRACTION = 0.45f
const val MAX_CLOCK_WIDTH_FRACTION = 1.0f
const val DEFAULT_CLOCK_WIDTH_FRACTION = 0.90f
const val MIN_CLOCK_HEIGHT_FRACTION = 0.18f
const val MAX_CLOCK_HEIGHT_FRACTION = 0.55f
const val DEFAULT_CLOCK_HEIGHT_FRACTION = 0.36f
const val DEFAULT_CLOCK_TINT = "white"

/** Edit-mode clock: thickness of the digits (-1 thin .. 1 bold) and the finger-resize stretch range. */
const val MIN_CLOCK_WEIGHT = -1f
const val MAX_CLOCK_WEIGHT = 1.6f
const val DEFAULT_CLOCK_WEIGHT = 0.6f
/** Tebal dan tinggi jam bawaan Hoisly 1. DEFAULT_CLOCK_WEIGHT tetap jadi acuan bentuk angka di SfVar. */
const val HOISLY_CLOCK_WEIGHT = 0.82f
/** Tebal bawaan pengguna (pendek dan tinggi): setara 45% di preview HTML, terbaca 30% di slider. */
const val USER_DEFAULT_CLOCK_WEIGHT = 0.17f
const val HOISLY_CLOCK_STRETCH_Y = 2.4f
/** Warna tanggal bawaan. */
const val HOISLY_DATE_ARGB = 0xFFE3DAD3.toInt()
const val MAX_CLOCK_SCALE = 1.14f
const val MIN_CLOCK_STRETCH = 0.35f
// v133: 3.69 = 480 / 130, the pull range of jam-tarik-sfpro.html (it was 2.6, so the thinnest wght 280 was never reached).
const val MAX_CLOCK_STRETCH = 3.69f

/** Tallest the big clock can be pulled, as a fraction of the screen height. */
const val MAX_CLOCK_SCREEN_HEIGHT = 0.62f
val CLOCK_TINTS = setOf("white", "black", "ice", "mint", "blue", "violet", "amber", "pink", "rose", "rainbow")

/** Notification Center swipe zone on Home (dp from the top edge). The default sits just under the status bar. */
const val MIN_NC_ZONE_TOP_DP = 24f
const val MAX_NC_ZONE_TOP_DP = 320f
const val DEFAULT_NC_ZONE_TOP_DP = 24f
const val MIN_NC_ZONE_HEIGHT_DP = 40f
const val MAX_NC_ZONE_HEIGHT_DP = 260f
const val DEFAULT_NC_ZONE_HEIGHT_DP = 70f

/** Font ids the clock editor can save. Anything else falls back to "original". */
internal val CLOCK_FONT_IDS = setOf("original", "tall", "custom")
