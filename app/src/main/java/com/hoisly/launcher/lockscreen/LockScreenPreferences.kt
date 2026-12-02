package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings of the Hoisly lock screen — v2 (clock styles + flexible widgets).
 *
 * Semua field baru backward-compat: default tetap ke perilaku lama (iOS Glass) agar
 * upgrade tidak merusak pengguna yang sudah ada.
 */
data class LockScreenPreferences(
    val enabled: Boolean = false,

    // ── Wallpaper ─────────────────────────────────────────────────────────────
    val wallpaperUri: String = "",

    // ── Clock visual ─────────────────────────────────────────────────────────
    /** 0 = almost fully transparent glass clock, 1 = bright solid white clock. */
    val clockBrightness: Float = DEFAULT_CLOCK_BRIGHTNESS,
    /** Geser jam ke bawah dalam dp (hindari Dynamic Island). */
    val clockOffsetY: Float = DEFAULT_CLOCK_OFFSET_Y,
    /** Preset look (ios_glass, coloros_v1, dll). */
    val preset: String = LockPreset.IOS_GLASS.id,

    // ── Clock style (sistem baru) ─────────────────────────────────────────────
    /** ID dari ClockFontModel. */
    val clockFontModel: String = ClockFontModel.IOS_GLASS.id,
    /** ID dari ClockRenderStyle. */
    val clockRenderStyle: String = ClockRenderStyle.GLASS.id,
    /** ID dari ClockColorPreset untuk warna primer jam. */
    val clockColorPreset: String = ClockColorPreset.WHITE.id,
    /** Warna primer custom (ARGB int) — dipakai jika clockColorPreset == "custom". */
    val clockCustomColorPrimary: Int = 0xFFFFFFFF.toInt(),
    /** Warna sekunder custom (ARGB int) — untuk gradient/bevel. */
    val clockCustomColorSecondary: Int = 0xFFBFD9FF.toInt(),

    // ── Date/time format ─────────────────────────────────────────────────────
    /** Format tanggal — kosong = default "EEEE, d MMMM". */
    val dateFormat: String = "",
    /** Pakai 24 jam? null = ikuti sistem. */
    val use24Hour: Boolean? = null,

    // ── Widget system ─────────────────────────────────────────────────────────
    /** Serialisasi daftar LockWidgetSlot (pakai LockWidgetSlot.serialize()). */
    val widgetSlots: String = "",
    /** Master switch widget baru (slot-based). */
    val showWidgetSlots: Boolean = true,
    // Legacy widget flags (backward compat)
    val showWidgets: Boolean = true,
    val showMusic: Boolean = true,
    val showNotifications: Boolean = true,

    // ── Widget edit mode ─────────────────────────────────────────────────────
    /** true = tampilkan drag handle & resize di lock screen (edit mode). */
    val widgetEditMode: Boolean = false,

    // ── Fingerprint indicator ────────────────────────────────────────────────
    /** White by default; independently configurable from clock/widget colors. */
    val fingerprintColor: Int = 0xFFFFFFFF.toInt(),
    /** Visual glyph only; Android remains responsible for real biometric auth. */
    val fingerprintIcon: String = "fingerprint",

    // ── Teks ─────────────────────────────────────────────────────────────────
    val ownerName: String = "",
    val bannerText: String = "",
) {
    fun normalized(): LockScreenPreferences = copy(
        clockBrightness = clockBrightness.coerceIn(MIN_CLOCK_BRIGHTNESS, MAX_CLOCK_BRIGHTNESS),
        clockOffsetY = clockOffsetY.coerceIn(MIN_CLOCK_OFFSET_Y, MAX_CLOCK_OFFSET_Y),
        preset = LockPreset.from(preset).id,
        clockFontModel = ClockFontModel.from(clockFontModel).id,
        clockRenderStyle = ClockRenderStyle.from(clockRenderStyle).id,
        clockColorPreset = ClockColorPreset.from(clockColorPreset).id,
        fingerprintIcon = fingerprintIcon.takeIf { it in FINGERPRINT_ICON_IDS } ?: "fingerprint",
        ownerName = ownerName.take(MAX_LOCK_TEXT),
        bannerText = bannerText.take(MAX_LOCK_TEXT),
    )

    // ── Helpers untuk komponen ────────────────────────────────────────────────

    fun resolvedFontModel() = ClockFontModel.from(clockFontModel)
    fun resolvedRenderStyle() = ClockRenderStyle.from(clockRenderStyle)

    fun resolvedPrimaryColor(): androidx.compose.ui.graphics.Color {
        val preset = ClockColorPreset.from(clockColorPreset)
        return if (preset == ClockColorPreset.CUSTOM)
            androidx.compose.ui.graphics.Color(clockCustomColorPrimary)
        else preset.primary
    }

    fun resolvedSecondaryColor(): androidx.compose.ui.graphics.Color {
        val preset = ClockColorPreset.from(clockColorPreset)
        return if (preset == ClockColorPreset.CUSTOM)
            androidx.compose.ui.graphics.Color(clockCustomColorSecondary)
        else preset.secondary
    }

    fun resolvedWidgetSlots(): List<LockWidgetSlot> {
        if (widgetSlots.isBlank()) return DEFAULT_LOCK_WIDGETS
        val parsed = widgetSlots.deserializeSlots()
        return parsed.ifEmpty { DEFAULT_LOCK_WIDGETS }
    }

    companion object {
        private const val FILE = "hoisly_lockscreen"

        // ── Keys ─────────────────────────────────────────────────────────────
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WALLPAPER = "v2_wallpaper_uri"
        private const val KEY_BRIGHTNESS = "v3_clock_brightness"
        private const val KEY_CLOCK_OFFSET = "v4_clock_offset_y"
        private const val KEY_PRESET = "preset"
        private const val KEY_SHOW_WIDGETS = "show_widgets"
        private const val KEY_SHOW_MUSIC = "show_music"
        private const val KEY_SHOW_NOTIFS = "show_notifications"
        private const val KEY_OWNER = "owner_name"
        private const val KEY_BANNER = "banner_text"
        // Legacy
        private const val LEGACY_KEY_SHIZUKU_LOCK = "shizuku_lock"
        private const val LEGACY_KEY_PIN_HASH = "hoisly_pin_hash"
        // v2 keys
        private const val KEY_CLOCK_FONT = "v5_clock_font_model"
        private const val KEY_CLOCK_RENDER = "v5_clock_render_style"
        private const val KEY_CLOCK_COLOR_PRESET = "v5_clock_color_preset"
        private const val KEY_CLOCK_COLOR_PRIMARY = "v5_clock_color_primary"
        private const val KEY_CLOCK_COLOR_SECONDARY = "v5_clock_color_secondary"
        private const val KEY_DATE_FORMAT = "v5_date_format"
        private const val KEY_USE_24H = "v5_use_24h"
        private const val KEY_USE_24H_SET = "v5_use_24h_set"
        private const val KEY_WIDGET_SLOTS = "v5_widget_slots"
        private const val KEY_SHOW_WIDGET_SLOTS = "v5_show_widget_slots"
        private const val KEY_WIDGET_EDIT_MODE = "v5_widget_edit_mode"
        private const val KEY_FINGERPRINT_COLOR = "v6_fingerprint_color"
        private const val KEY_FINGERPRINT_ICON = "v6_fingerprint_icon"

        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        val lastLaunch = MutableStateFlow("No attempt since the app was opened")
        @Volatile var visible = false
        @Volatile var sessionActive = false

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val d = LockScreenPreferences()
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean(KEY_ENABLED, d.enabled),
                wallpaperUri = p.getString(KEY_WALLPAPER, d.wallpaperUri) ?: d.wallpaperUri,
                clockBrightness = p.getFloat(KEY_BRIGHTNESS, d.clockBrightness),
                clockOffsetY = p.getFloat(KEY_CLOCK_OFFSET, d.clockOffsetY),
                preset = p.getString(KEY_PRESET, d.preset) ?: d.preset,
                showWidgets = p.getBoolean(KEY_SHOW_WIDGETS, d.showWidgets),
                showMusic = p.getBoolean(KEY_SHOW_MUSIC, d.showMusic),
                showNotifications = p.getBoolean(KEY_SHOW_NOTIFS, d.showNotifications),
                ownerName = p.getString(KEY_OWNER, d.ownerName) ?: d.ownerName,
                bannerText = p.getString(KEY_BANNER, d.bannerText) ?: d.bannerText,
                // v2 fields
                clockFontModel = p.getString(KEY_CLOCK_FONT, d.clockFontModel) ?: d.clockFontModel,
                clockRenderStyle = p.getString(KEY_CLOCK_RENDER, d.clockRenderStyle) ?: d.clockRenderStyle,
                clockColorPreset = p.getString(KEY_CLOCK_COLOR_PRESET, d.clockColorPreset) ?: d.clockColorPreset,
                clockCustomColorPrimary = p.getInt(KEY_CLOCK_COLOR_PRIMARY, d.clockCustomColorPrimary),
                clockCustomColorSecondary = p.getInt(KEY_CLOCK_COLOR_SECONDARY, d.clockCustomColorSecondary),
                dateFormat = p.getString(KEY_DATE_FORMAT, d.dateFormat) ?: d.dateFormat,
                use24Hour = if (p.contains(KEY_USE_24H_SET)) p.getBoolean(KEY_USE_24H, false) else null,
                widgetSlots = p.getString(KEY_WIDGET_SLOTS, d.widgetSlots) ?: d.widgetSlots,
                showWidgetSlots = p.getBoolean(KEY_SHOW_WIDGET_SLOTS, d.showWidgetSlots),
                widgetEditMode = p.getBoolean(KEY_WIDGET_EDIT_MODE, d.widgetEditMode),
                fingerprintColor = p.getInt(KEY_FINGERPRINT_COLOR, d.fingerprintColor),
                fingerprintIcon = p.getString(KEY_FINGERPRINT_ICON, d.fingerprintIcon) ?: d.fingerprintIcon,
            ).normalized()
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

        fun reset(context: Context) = update(context) { LockScreenPreferences(enabled = it.enabled) }

        private fun write(context: Context, n: LockScreenPreferences) {
            val ed = context.applicationContext
                .getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, n.enabled)
                .putString(KEY_WALLPAPER, n.wallpaperUri)
                .putFloat(KEY_BRIGHTNESS, n.clockBrightness)
                .putFloat(KEY_CLOCK_OFFSET, n.clockOffsetY)
                .putString(KEY_PRESET, n.preset)
                .putBoolean(KEY_SHOW_WIDGETS, n.showWidgets)
                .putBoolean(KEY_SHOW_MUSIC, n.showMusic)
                .putBoolean(KEY_SHOW_NOTIFS, n.showNotifications)
                .putString(KEY_OWNER, n.ownerName)
                .putString(KEY_BANNER, n.bannerText)
                // v2
                .putString(KEY_CLOCK_FONT, n.clockFontModel)
                .putString(KEY_CLOCK_RENDER, n.clockRenderStyle)
                .putString(KEY_CLOCK_COLOR_PRESET, n.clockColorPreset)
                .putInt(KEY_CLOCK_COLOR_PRIMARY, n.clockCustomColorPrimary)
                .putInt(KEY_CLOCK_COLOR_SECONDARY, n.clockCustomColorSecondary)
                .putString(KEY_DATE_FORMAT, n.dateFormat)
                .putString(KEY_WIDGET_SLOTS, n.widgetSlots)
                .putBoolean(KEY_SHOW_WIDGET_SLOTS, n.showWidgetSlots)
                .putBoolean(KEY_WIDGET_EDIT_MODE, n.widgetEditMode)
                .putInt(KEY_FINGERPRINT_COLOR, n.fingerprintColor)
                .putString(KEY_FINGERPRINT_ICON, n.fingerprintIcon)
            if (n.use24Hour != null) {
                ed.putBoolean(KEY_USE_24H, n.use24Hour).putBoolean(KEY_USE_24H_SET, true)
            } else {
                ed.remove(KEY_USE_24H).remove(KEY_USE_24H_SET)
            }
            ed.apply()
        }
    }
}

/** Longest owner / banner text the customiser accepts. */
const val MAX_LOCK_TEXT = 24

const val MIN_CLOCK_BRIGHTNESS = 0f
const val MAX_CLOCK_BRIGHTNESS = 1f
const val DEFAULT_CLOCK_BRIGHTNESS = 0.35f

const val MIN_CLOCK_OFFSET_Y = 0f
const val MAX_CLOCK_OFFSET_Y = 120f
const val DEFAULT_CLOCK_OFFSET_Y = 24f

/** Supported visual fingerprint-button glyph choices. */
val FINGERPRINT_ICON_IDS = listOf("fingerprint", "lock", "touch", "shield", "radio", "blur", "lens", "waves")
