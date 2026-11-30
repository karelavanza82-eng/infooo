package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings of the Hoisly lock screen. Security is not touched: PIN, pattern and biometrics stay with Android.
 * Every value is clamped by [normalized], so a damaged preference file can never produce an unusable screen.
 */
data class LockScreenPreferences(
    val enabled: Boolean = false,
    // Date
    val showDate: Boolean = true,
    val dateOpacity: Float = 0.85f,
    val dateColor: Long = WHITE,
    // Clock
    val clockFont: String = ClockFont.SfBold.key,
    val clockAlign: String = ClockAlign.Center.key,
    val clockOpacity: Float = 0.9f,
    val clockColor: Long = WHITE,
    val clockAnimate: Boolean = true,
    val clockIndicator: Boolean = true,
    val clockVertical: Boolean = false,
    val glassClock: Boolean = true,
    val clockSize: Float = 1f,
    val clockStretch: Float = 1.7f,
    val verticalSpacing: Float = 0f,
    val horizontalSpacing: Float = 0f,
    /** Direct vertical offset of the whole clock element (the inline "Spacing" slider). */
    val clockOffsetY: Float = 0f,
    val clock24Hour: Boolean = true,
    /** Changes whenever the user imports a new clock font, so the cached typeface is reloaded. */
    val customFontStamp: Long = 0L,
    // Depth effect (iOS 16-style): a foreground cutout drawn above the clock, wallpaper below it.
    val depthEffectEnabled: Boolean = false,
    /** content:// URI of the user-picked transparent-background foreground cutout, or empty. */
    val depthForegroundUri: String = "",
    // Widget slot directly below the clock.
    val belowClockWidget: String = "WEATHER",
    /** Maximum visible notification cards (1–6). */
    val notificationLimit: Int = 3,
    // Utilities
    val showShortcuts: Boolean = true,
    val leftShortcut: String = LockShortcut.Flashlight.key,
    val rightShortcut: String = LockShortcut.Camera.key,
    val showUnlockRing: Boolean = true,
    val showBattery: Boolean = true,
    val showMedia: Boolean = true,
    val showNotifications: Boolean = true,
    // Background
    /** Wallpaper picked by the user; empty = the system wallpaper. */
    val wallpaperUri: String = "",
    val wallpaperBlur: Float = 0f,
    val dim: Float = 0.12f,
) {
    fun normalized(): LockScreenPreferences = copy(
        dateOpacity = dateOpacity.coerceIn(0.1f, 1f),
        clockOpacity = clockOpacity.coerceIn(0.1f, 1f),
        clockSize = clockSize.coerceIn(MIN_CLOCK_SIZE, MAX_CLOCK_SIZE),
        clockStretch = clockStretch.coerceIn(MIN_STRETCH, MAX_STRETCH),
        verticalSpacing = verticalSpacing.coerceIn(MIN_SPACING, MAX_SPACING),
        horizontalSpacing = horizontalSpacing.coerceIn(MIN_SPACING, MAX_SPACING),
        clockOffsetY = clockOffsetY.coerceIn(MIN_CLOCK_OFFSET, MAX_CLOCK_OFFSET),
        wallpaperBlur = wallpaperBlur.coerceIn(0f, 24f),
        dim = dim.coerceIn(0f, 0.6f),
        notificationLimit = notificationLimit.coerceIn(1, 6),
        belowClockWidget = belowClockWidget.takeIf { it in setOf("WEATHER", "BATTERY", "NONE") } ?: "WEATHER",
    )

    val font: ClockFont get() = ClockFont.fromKey(clockFont)
    val align: ClockAlign get() = ClockAlign.fromKey(clockAlign)
    val left: LockShortcut get() = LockShortcut.fromKey(leftShortcut, LockShortcut.Flashlight)
    val right: LockShortcut get() = LockShortcut.fromKey(rightShortcut, LockShortcut.Camera)

    companion object {
        private const val FILE = "hoisly_lockscreen"
        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        /** Short diagnostic of the last attempt to show the lock screen (shown in settings). */
        val lastLaunch = MutableStateFlow("No attempt since the app was opened")

        /** True while the Hoisly lock screen is on screen. */
        @Volatile var visible = false

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val d = LockScreenPreferences()
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean("enabled", d.enabled),
                showDate = p.getBoolean("v2_show_date", d.showDate),
                dateOpacity = p.getFloat("v2_date_opacity", d.dateOpacity),
                dateColor = p.getLong("v2_date_color", d.dateColor),
                clockFont = p.getString("v2_clock_font", d.clockFont) ?: d.clockFont,
                clockAlign = p.getString("v2_clock_align", d.clockAlign) ?: d.clockAlign,
                clockOpacity = p.getFloat("v2_clock_opacity", d.clockOpacity),
                clockColor = p.getLong("v2_clock_color", d.clockColor),
                clockAnimate = p.getBoolean("v2_clock_animate", d.clockAnimate),
                clockIndicator = p.getBoolean("v2_clock_indicator", d.clockIndicator),
                clockVertical = p.getBoolean("v2_clock_vertical", d.clockVertical),
                glassClock = p.getBoolean("v2_glass_clock", d.glassClock),
                clockSize = p.getFloat("v2_clock_size", d.clockSize),
                clockStretch = p.getFloat("v2_clock_stretch", d.clockStretch),
                verticalSpacing = p.getFloat("v2_vertical_spacing", d.verticalSpacing),
                horizontalSpacing = p.getFloat("v2_horizontal_spacing", d.horizontalSpacing),
                clockOffsetY = p.getFloat("v2_clock_offset_y", d.clockOffsetY),
                clock24Hour = p.getBoolean("v2_clock_24_hour", d.clock24Hour),
                customFontStamp = p.getLong("v2_custom_font_stamp", d.customFontStamp),
                depthEffectEnabled = p.getBoolean("v2_depth_effect_enabled", d.depthEffectEnabled),
                depthForegroundUri = p.getString("v2_depth_foreground_uri", d.depthForegroundUri) ?: d.depthForegroundUri,
                belowClockWidget = p.getString("v2_below_clock_widget", d.belowClockWidget) ?: d.belowClockWidget,
                notificationLimit = p.getInt("v2_notification_limit", d.notificationLimit),
                showShortcuts = p.getBoolean("v2_show_shortcuts", d.showShortcuts),
                leftShortcut = p.getString("v2_left_shortcut", d.leftShortcut) ?: d.leftShortcut,
                rightShortcut = p.getString("v2_right_shortcut", d.rightShortcut) ?: d.rightShortcut,
                showUnlockRing = p.getBoolean("v2_show_unlock_ring", d.showUnlockRing),
                showBattery = p.getBoolean("v2_show_battery", d.showBattery),
                showMedia = p.getBoolean("v2_show_media", d.showMedia),
                showNotifications = p.getBoolean("v2_show_notifications", d.showNotifications),
                wallpaperUri = p.getString("v2_wallpaper_uri", d.wallpaperUri) ?: d.wallpaperUri,
                wallpaperBlur = p.getFloat("v2_wallpaper_blur", d.wallpaperBlur),
                dim = p.getFloat("v2_dim", d.dim),
            ).normalized()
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

        /** Puts back the values captured when the editor was opened (the Cancel button). */
        fun restore(context: Context, saved: LockScreenPreferences) = update(context) { saved }

        /** Resets the look but keeps the on/off switch and the imported font stamp. */
        fun reset(context: Context) = update(context) { LockScreenPreferences(enabled = it.enabled, customFontStamp = it.customFontStamp) }

        private fun write(context: Context, n: LockScreenPreferences) {
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean("enabled", n.enabled)
                .putBoolean("v2_show_date", n.showDate).putFloat("v2_date_opacity", n.dateOpacity).putLong("v2_date_color", n.dateColor)
                .putString("v2_clock_font", n.clockFont).putString("v2_clock_align", n.clockAlign)
                .putFloat("v2_clock_opacity", n.clockOpacity).putLong("v2_clock_color", n.clockColor)
                .putBoolean("v2_clock_animate", n.clockAnimate).putBoolean("v2_clock_indicator", n.clockIndicator)
                .putBoolean("v2_clock_vertical", n.clockVertical).putBoolean("v2_glass_clock", n.glassClock)
                .putFloat("v2_clock_size", n.clockSize).putFloat("v2_clock_stretch", n.clockStretch)
                .putFloat("v2_vertical_spacing", n.verticalSpacing).putFloat("v2_horizontal_spacing", n.horizontalSpacing)
                .putFloat("v2_clock_offset_y", n.clockOffsetY)
                .putBoolean("v2_clock_24_hour", n.clock24Hour).putLong("v2_custom_font_stamp", n.customFontStamp)
                .putBoolean("v2_depth_effect_enabled", n.depthEffectEnabled).putString("v2_depth_foreground_uri", n.depthForegroundUri)
                .putString("v2_below_clock_widget", n.belowClockWidget)
                .putInt("v2_notification_limit", n.notificationLimit)
                .putBoolean("v2_show_shortcuts", n.showShortcuts)
                .putString("v2_left_shortcut", n.leftShortcut).putString("v2_right_shortcut", n.rightShortcut)
                .putBoolean("v2_show_unlock_ring", n.showUnlockRing).putBoolean("v2_show_battery", n.showBattery)
                .putBoolean("v2_show_media", n.showMedia).putBoolean("v2_show_notifications", n.showNotifications)
                .putString("v2_wallpaper_uri", n.wallpaperUri).putFloat("v2_wallpaper_blur", n.wallpaperBlur)
                .putFloat("v2_dim", n.dim)
                .apply()
        }
    }
}
