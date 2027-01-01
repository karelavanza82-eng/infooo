package com.hoisly.launcher.statusbar

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How the status bar picks the colour of its glyphs. */
enum class StatusBarColorMode { Auto, Black, White }

/**
 * Everything the user can change about the custom status bar. Only intent and look are
 * persisted; whether the overlay can actually be shown depends on live grants.
 */
data class StatusBarPreferences(
    val enabled: Boolean = true,
    val colorMode: StatusBarColorMode = StatusBarColorMode.Auto,
    val showSilent: Boolean = true,
    val showSignal: Boolean = true,
    val showNetworkLabel: Boolean = false,
    val showWifi: Boolean = true,
    val showBattery: Boolean = true,
    val showBluetooth: Boolean = true,
    val showAlarm: Boolean = true,
    val showHeadphones: Boolean = true,
    val showVpn: Boolean = true,
    /** iOS location arrow (shown while Android location services are on). */
    val showLocation: Boolean = true,
    /** iOS rotation-lock glyph (shown while auto-rotate is off). */
    val showRotationLock: Boolean = false,
    /** iOS service status: camera/microphone dots and the call / FaceTime / SharePlay / recording / navigation pills. */
    val showService: Boolean = true,
    /** Location arrow: 0 = Hiosly 1 (solid), 1 = Hiosly 2 (outline), 2 = Hiosly 3 (blue round). */
    val locationStyle: Int = 0,
    /** 0 = Hiosly 1 (original), 1 = Hiosly 2 (iOS reference). */
    val alarmStyle: Int = 0,
    val headphoneStyle: Int = 0,
    val moonStyle: Int = 0,
    val hideInLandscape: Boolean = true,
    /** Experimental: asks SystemUI to hide its own clock/signal/battery slots (needs WRITE_SECURE_SETTINGS). */
    val hideSystemIcons: Boolean = true,
    /**
     * Three fully independent layout sets. Nothing is shared between them:
     *  - clock*  : the clock (+ silent bell / DND moon) on the left
     *  - scale / sidePadding / verticalOffset : right-hand icons in the NORMAL row (these keys are the old
     *    single-set keys, so existing users keep what they had for the normal mode)
     *  - duo*    : right-hand icons while "Mode iOS Duo" is on
     */
    val clockScale: Float = 0.9f,
    val clockPadding: Float = 32f,
    val clockVerticalOffset: Float = 4f,
    val scale: Float = DEFAULT_SCALE,
    val sidePadding: Float = 25f,
    val verticalOffset: Float = 4f,
    val duoScale: Float = DEFAULT_SCALE,
    val duoPadding: Float = DEFAULT_SIDE_PADDING,
    val duoVerticalOffset: Float = 0f,
    /**
     * The clock's own set while "Mode iOS Duo" is on (size, distance from the ring, vertical position, weight).
     * Fully independent from [clockScale] / [clockPadding] / [clockVerticalOffset] / [clockWeight], which are the clock in normal mode.
     * In Duo the clock sits beside the ring, so [clockDuoPadding] is the distance to the ring (22 = the old spacing).
     */
    val clockDuoScale: Float = DEFAULT_SCALE,
    val clockDuoPadding: Float = DEFAULT_SIDE_PADDING,
    val clockDuoVerticalOffset: Float = 0f,
    val clockDuoWeight: Int = DEFAULT_CLOCK_WEIGHT,
    /** 400 regular, 500 medium, 600 semibold, 700 bold. */
    val clockWeight: Int = DEFAULT_CLOCK_WEIGHT,
    /** Legacy theme values are retained only to read older preferences; the UI now uses one fixed icon family. */
    val batteryTheme: Int = 2,
    val wifiTheme: Int = 2,
    val signalTheme: Int = 2,
    val clockTheme: Int = 2,
    val airplaneTheme: Int = 2,
    /** Icon design per element. 0 keeps the original glyph; 1 is the iOS reference glyph (see [ICON_STYLES]). */
    val signalStyle: Int = 1,
    /** Airplane design: 0 = Hiosly 1 (original), 1 = Hiosly 2 (iOS plane, slim), 2 = Hiosly 3 (iOS plane, thick). */
    val airplaneStyle: Int = 0,
    val wifiStyle: Int = 2,
    val batteryStyle: Int = 5,
    /** iOS "Duo" mode: Wi-Fi in the middle, ringed by the battery arc, signal as dots beneath. Morphs with an animation. */
    val duoMode: Boolean = false,
    /** Classic no-notch iOS bar. */
    val iosOld: Boolean = false,
    /**
     * Independent size of every single element (1 = default). Key = "<set>_<element>" where set is "n" (normal row)
     * or "d" (Mode iOS Duo) and element is one of [ELEMENT_KEYS]. Missing = 1. Changing one never touches another.
     */
    val elementScales: Map<String, Float> = mapOf("n_rotation" to 1.05f),
    /** Horizontal (sideways) and vertical nudge in dp of every single element, same keys as [elementScales]. Missing = 0. */
    val elementOffsetsX: Map<String, Float> = mapOf("n_rotation" to -7f),
    val elementOffsetsY: Map<String, Float> = emptyMap(),
) {
    /** Size multiplier of one element in the normal row ([duo] = false) or in Mode iOS Duo. */
    fun elementScale(element: String, duo: Boolean): Float = elementScales[(if (duo) "d_" else "n_") + element] ?: 1f

    fun withElementScale(element: String, duo: Boolean, value: Float): StatusBarPreferences =
        copy(elementScales = elementScales + ((if (duo) "d_" else "n_") + element to value.coerceIn(ELEMENT_SCALE_RANGE)))

    fun elementOffsetX(element: String, duo: Boolean): Float = elementOffsetsX[(if (duo) "d_" else "n_") + element] ?: 0f
    fun elementOffsetY(element: String, duo: Boolean): Float = elementOffsetsY[(if (duo) "d_" else "n_") + element] ?: 0f

    fun withElementOffsetX(element: String, duo: Boolean, value: Float): StatusBarPreferences =
        copy(elementOffsetsX = elementOffsetsX + ((if (duo) "d_" else "n_") + element to value.coerceIn(ELEMENT_OFFSET_X_RANGE)))

    fun withElementOffsetY(element: String, duo: Boolean, value: Float): StatusBarPreferences =
        copy(elementOffsetsY = elementOffsetsY + ((if (duo) "d_" else "n_") + element to value.coerceIn(ELEMENT_OFFSET_Y_RANGE)))

    fun storedValues(): Map<String, Any> = mapOf(
        ENABLED to enabled, COLOR_MODE to colorMode.name, SHOW_SILENT to showSilent,
        SHOW_SIGNAL to showSignal, SHOW_NETWORK to showNetworkLabel, SHOW_WIFI to showWifi, SHOW_BATTERY to showBattery,
        SHOW_BLUETOOTH to showBluetooth, SHOW_ALARM to showAlarm, SHOW_HEADPHONES to showHeadphones, SHOW_VPN to showVpn,
        HIDE_LANDSCAPE to hideInLandscape, HIDE_SYSTEM to hideSystemIcons, SCALE to scale,
        SIDE_PADDING to sidePadding, VERTICAL_OFFSET to verticalOffset, CLOCK_WEIGHT to clockWeight,
        CLOCK_SCALE to clockScale, CLOCK_PADDING to clockPadding, CLOCK_VERTICAL to clockVerticalOffset,
        DUO_SCALE to duoScale, DUO_PADDING to duoPadding, DUO_VERTICAL to duoVerticalOffset,
        CLOCK_DUO_SCALE to clockDuoScale, CLOCK_DUO_PADDING to clockDuoPadding, CLOCK_DUO_VERTICAL to clockDuoVerticalOffset,
        CLOCK_DUO_WEIGHT to clockDuoWeight,
        BATTERY_THEME to batteryTheme, WIFI_THEME to wifiTheme, SIGNAL_THEME to signalTheme, CLOCK_THEME to clockTheme, AIRPLANE_THEME to airplaneTheme,
        SIGNAL_STYLE to signalStyle, AIRPLANE_STYLE to airplaneStyle, WIFI_STYLE to wifiStyle, BATTERY_STYLE to batteryStyle, DUO_MODE to duoMode, IOS_OLD to iosOld,
        SHOW_LOCATION to showLocation, SHOW_ROTATION to showRotationLock, SHOW_SERVICE to showService,
        LOCATION_STYLE to locationStyle, ALARM_STYLE to alarmStyle, HEADPHONE_STYLE to headphoneStyle, MOON_STYLE to moonStyle,
    ) + ELEMENT_KEYS.flatMap { e -> listOf(true, false).map { duo ->
        ES_PREFIX + (if (duo) "d_" else "n_") + e to elementScale(e, duo)
    } } + ELEMENT_KEYS.flatMap { e -> listOf(true, false).flatMap { duo ->
        val k = (if (duo) "d_" else "n_") + e
        listOf(EX_PREFIX + k to elementOffsetX(e, duo), EY_PREFIX + k to elementOffsetY(e, duo))
    } }

    companion object {
        const val DEFAULT_SCALE: Float = 1f
        const val DEFAULT_SIDE_PADDING: Float = 22f
        const val DEFAULT_CLOCK_WEIGHT: Int = 600
        val SCALE_RANGE: ClosedFloatingPointRange<Float> = 0.8f..1.4f
        val SIDE_PADDING_RANGE: ClosedFloatingPointRange<Float> = 8f..48f
        val VERTICAL_OFFSET_RANGE: ClosedFloatingPointRange<Float> = -10f..10f
        val CLOCK_WEIGHTS: List<Int> = listOf(400, 500, 600, 700)
        val ELEMENT_SCALE_RANGE: ClosedFloatingPointRange<Float> = 0.6f..1.8f
        val ELEMENT_OFFSET_X_RANGE: ClosedFloatingPointRange<Float> = -30f..30f
        val ELEMENT_OFFSET_Y_RANGE: ClosedFloatingPointRange<Float> = -10f..10f
        /** Elements that have their own size. In Duo, "signal" and "battery" live inside the ring (sized by the Duo icon set). */
        val ELEMENT_KEYS: List<String> = listOf("bell", "label", "plane", "rotation", "bluetooth", "vpn", "alarm", "location", "headphones", "signal", "wifi", "battery")
        private const val ES_PREFIX = "sb_es_"
        private const val EX_PREFIX = "sb_ex_"
        private const val EY_PREFIX = "sb_ey_"
        private const val SHOW_LOCATION = "sb_show_location"
        private const val SHOW_ROTATION = "sb_show_rotation"
        private const val SHOW_SERVICE = "sb_show_service"
        private const val LOCATION_STYLE = "sb_location_style"
        private const val ALARM_STYLE = "sb_alarm_style"
        private const val HEADPHONE_STYLE = "sb_headphone_style"
        private const val MOON_STYLE = "sb_moon_style"

        private const val ENABLED = "sb_enabled"
        private const val COLOR_MODE = "sb_color_mode"
        private const val SHOW_SILENT = "sb_show_silent"
        private const val SHOW_SIGNAL = "sb_show_signal"
        private const val SHOW_NETWORK = "sb_show_network"
        private const val SHOW_WIFI = "sb_show_wifi"
        private const val SHOW_BATTERY = "sb_show_battery"
        private const val SHOW_BLUETOOTH = "sb_show_bluetooth"
        private const val SHOW_ALARM = "sb_show_alarm"
        private const val SHOW_HEADPHONES = "sb_show_headphones"
        private const val SHOW_VPN = "sb_show_vpn"
        private const val HIDE_LANDSCAPE = "sb_hide_landscape"
        private const val HIDE_SYSTEM = "sb_hide_system"
        private const val SCALE = "sb_scale"
        private const val SIDE_PADDING = "sb_side_padding"
        private const val VERTICAL_OFFSET = "sb_vertical_offset"
        private const val CLOCK_WEIGHT = "sb_clock_weight"
        private const val BATTERY_THEME = "sb_battery_theme"
        private const val WIFI_THEME = "sb_wifi_theme"
        private const val SIGNAL_THEME = "sb_signal_theme"
        private const val CLOCK_THEME = "sb_clock_theme"
        private const val AIRPLANE_THEME = "sb_airplane_theme"
        private const val SIGNAL_STYLE = "sb_signal_style"
        private const val AIRPLANE_STYLE = "sb_airplane_style"
        private const val WIFI_STYLE = "sb_wifi_style"
        private const val BATTERY_STYLE = "sb_battery_style"
        private const val DUO_MODE = "sb_duo_mode"
        private const val IOS_OLD = "sb_ios_old"
        private const val CLOCK_SCALE = "sb_clock_scale"
        private const val CLOCK_PADDING = "sb_clock_padding"
        private const val CLOCK_VERTICAL = "sb_clock_vertical"
        private const val DUO_SCALE = "sb_duo_scale"
        private const val DUO_PADDING = "sb_duo_padding"
        private const val DUO_VERTICAL = "sb_duo_vertical"
        private const val CLOCK_DUO_SCALE = "sb_clock_duo_scale"
        private const val CLOCK_DUO_PADDING = "sb_clock_duo_padding"
        private const val CLOCK_DUO_VERTICAL = "sb_clock_duo_vertical"
        private const val CLOCK_DUO_WEIGHT = "sb_clock_duo_weight"
        /** 0 = original, 1 = iOS reference design. */
        val ICON_STYLES: List<Int> = listOf(0, 1)
        val ICON_THEMES: List<Int> = (0..4).toList()

        /** Missing, legacy or wrongly typed values fall back to defaults; the overlay still needs the accessibility grant. */
        fun fromStored(values: Map<String, *>): StatusBarPreferences {
            val d = StatusBarPreferences()
            fun flag(key: String, default: Boolean): Boolean = values[key] as? Boolean ?: default
            fun number(key: String, default: Float, range: ClosedFloatingPointRange<Float>): Float =
                (values[key] as? Float)?.takeIf { it.isFinite() }?.coerceIn(range) ?: default
            // Normal set first: it keeps the legacy keys, and the clock / duo sets start from it
            // the first time they are missing so an upgrade never changes how the bar looks.
            val scale = number(SCALE, d.scale, SCALE_RANGE)
            val sidePadding = number(SIDE_PADDING, d.sidePadding, SIDE_PADDING_RANGE)
            val verticalOffset = number(VERTICAL_OFFSET, d.verticalOffset, VERTICAL_OFFSET_RANGE)
            val clockScale = number(CLOCK_SCALE, if (SCALE in values) scale else d.clockScale, SCALE_RANGE)
            val clockVertical = number(CLOCK_VERTICAL, if (VERTICAL_OFFSET in values) verticalOffset else d.clockVerticalOffset, VERTICAL_OFFSET_RANGE)
            val clockWeight = (values[CLOCK_WEIGHT] as? Int)?.takeIf { it in CLOCK_WEIGHTS } ?: d.clockWeight
            val scales = HashMap<String, Float>()
            for (e in ELEMENT_KEYS) for (duo in listOf(true, false)) {
                val k = (if (duo) "d_" else "n_") + e
                number(ES_PREFIX + k, d.elementScales[k] ?: 1f, ELEMENT_SCALE_RANGE).takeIf { it != 1f }?.let { scales[k] = it }
            }
            val offX = HashMap<String, Float>()
            val offY = HashMap<String, Float>()
            for (e in ELEMENT_KEYS) for (duo in listOf(true, false)) {
                val k = (if (duo) "d_" else "n_") + e
                number(EX_PREFIX + k, d.elementOffsetsX[k] ?: 0f, ELEMENT_OFFSET_X_RANGE).takeIf { it != 0f }?.let { offX[k] = it }
                number(EY_PREFIX + k, 0f, ELEMENT_OFFSET_Y_RANGE).takeIf { it != 0f }?.let { offY[k] = it }
            }
            return StatusBarPreferences(
                elementScales = scales,
                elementOffsetsX = offX,
                elementOffsetsY = offY,
                showLocation = flag(SHOW_LOCATION, d.showLocation),
                showRotationLock = flag(SHOW_ROTATION, d.showRotationLock),
                showService = flag(SHOW_SERVICE, d.showService),
                locationStyle = (values[LOCATION_STYLE] as? Int)?.takeIf { it in 0..2 } ?: d.locationStyle,
                alarmStyle = (values[ALARM_STYLE] as? Int)?.takeIf { it in ICON_STYLES } ?: d.alarmStyle,
                headphoneStyle = (values[HEADPHONE_STYLE] as? Int)?.takeIf { it in ICON_STYLES } ?: d.headphoneStyle,
                moonStyle = (values[MOON_STYLE] as? Int)?.takeIf { it in ICON_STYLES } ?: d.moonStyle,
                enabled = flag(ENABLED, d.enabled),
                colorMode = (values[COLOR_MODE] as? String)
                    ?.let { name -> StatusBarColorMode.entries.firstOrNull { it.name == name } } ?: d.colorMode,
                showSilent = flag(SHOW_SILENT, d.showSilent),
                showSignal = flag(SHOW_SIGNAL, d.showSignal),
                showNetworkLabel = flag(SHOW_NETWORK, d.showNetworkLabel),
                showWifi = flag(SHOW_WIFI, d.showWifi),
                showBattery = flag(SHOW_BATTERY, d.showBattery),
                showBluetooth = flag(SHOW_BLUETOOTH, d.showBluetooth),
                showAlarm = flag(SHOW_ALARM, d.showAlarm),
                showHeadphones = flag(SHOW_HEADPHONES, d.showHeadphones),
                showVpn = flag(SHOW_VPN, d.showVpn),
                hideInLandscape = flag(HIDE_LANDSCAPE, d.hideInLandscape),
                hideSystemIcons = flag(HIDE_SYSTEM, d.hideSystemIcons),
                clockScale = clockScale,
                clockPadding = number(CLOCK_PADDING, if (SIDE_PADDING in values) sidePadding else d.clockPadding, SIDE_PADDING_RANGE),
                clockVerticalOffset = clockVertical,
                scale = scale,
                sidePadding = sidePadding,
                verticalOffset = verticalOffset,
                duoScale = number(DUO_SCALE, scale, SCALE_RANGE),
                duoPadding = number(DUO_PADDING, if (SIDE_PADDING in values) sidePadding else d.duoPadding, SIDE_PADDING_RANGE),
                duoVerticalOffset = number(DUO_VERTICAL, if (VERTICAL_OFFSET in values) verticalOffset else d.duoVerticalOffset, VERTICAL_OFFSET_RANGE),
                clockWeight = clockWeight,
                // Upgrade: the Duo clock starts from what the clock already looked like, so nothing changes visually.
                clockDuoScale = number(CLOCK_DUO_SCALE, if (CLOCK_SCALE in values || SCALE in values) clockScale else d.clockDuoScale, SCALE_RANGE),
                clockDuoPadding = number(CLOCK_DUO_PADDING, d.clockDuoPadding, SIDE_PADDING_RANGE),
                clockDuoVerticalOffset = number(CLOCK_DUO_VERTICAL, if (CLOCK_VERTICAL in values || VERTICAL_OFFSET in values) clockVertical else d.clockDuoVerticalOffset, VERTICAL_OFFSET_RANGE),
                clockDuoWeight = (values[CLOCK_DUO_WEIGHT] as? Int)?.takeIf { it in CLOCK_WEIGHTS } ?: clockWeight,
                batteryTheme = (values[BATTERY_THEME] as? Int)?.takeIf { it in ICON_THEMES } ?: d.batteryTheme,
                wifiTheme = (values[WIFI_THEME] as? Int)?.takeIf { it in ICON_THEMES } ?: d.wifiTheme,
                signalTheme = (values[SIGNAL_THEME] as? Int)?.takeIf { it in ICON_THEMES } ?: d.signalTheme,
                clockTheme = (values[CLOCK_THEME] as? Int)?.takeIf { it in ICON_THEMES } ?: d.clockTheme,
                airplaneTheme = (values[AIRPLANE_THEME] as? Int)?.takeIf { it in ICON_THEMES } ?: d.airplaneTheme,
                signalStyle = (values[SIGNAL_STYLE] as? Int)?.takeIf { it in ICON_STYLES } ?: d.signalStyle,
                airplaneStyle = (values[AIRPLANE_STYLE] as? Int)?.takeIf { it in 0..2 } ?: d.airplaneStyle,
                wifiStyle = (values[WIFI_STYLE] as? Int)?.takeIf { it in 0..2 } ?: d.wifiStyle,
                batteryStyle = (values[BATTERY_STYLE] as? Int)?.takeIf { it in 0..5 } ?: d.batteryStyle,
                duoMode = flag(DUO_MODE, d.duoMode),
                iosOld = flag(IOS_OLD, d.iosOld),
            )
        }
    }
}

/**
 * Process-wide holder shared by the settings screen and the overlay (both live in the launcher's
 * process). Changes made in settings reach the overlay through [state] immediately.
 */
object StatusBarStore {
    private const val FILE = "status_bar_prefs"
    internal const val BACKUP_KEY = "sb_icon_blacklist_backup"

    private val mutable = MutableStateFlow(StatusBarPreferences())
    val state: StateFlow<StatusBarPreferences> = mutable

    // A landscape pull-down is the only time the custom bar should be revealed when
    // hideInLandscape is enabled. ShadeService updates this transient process-wide signal.
    private val mutableLandscapeGesture = MutableStateFlow(false)
    val landscapeGesture: StateFlow<Boolean> = mutableLandscapeGesture

    fun setLandscapeGestureActive(active: Boolean) {
        mutableLandscapeGesture.value = active
    }

    // True while Hoisly's Control Center is being pulled or is open. The Control Center draws its own status row
    // at the top of its panel (it travels with the panel), so the fixed overlay bar steps aside meanwhile.
    private val mutableControlCenterShown = MutableStateFlow(false)
    val controlCenterShown: StateFlow<Boolean> = mutableControlCenterShown

    fun setControlCenterShown(shown: Boolean) {
        mutableControlCenterShown.value = shown
    }
    private var prefs: SharedPreferences? = null

    @Synchronized
    fun reload(context: Context) {
        prefs = null
        init(context)
    }

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        mutable.value = StatusBarPreferences.fromStored(p.all)
    }

    @Synchronized
    fun update(change: (StatusBarPreferences) -> StatusBarPreferences) {
        val next = change(mutable.value)
        mutable.value = next
        prefs?.edit()?.apply {
            next.storedValues().forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Float -> putFloat(key, value)
                    is Int -> putInt(key, value)
                    is String -> putString(key, value)
                }
            }
        }?.apply()
    }

    internal fun sharedPreferences(): SharedPreferences? = prefs
}
