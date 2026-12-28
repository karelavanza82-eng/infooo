package com.hoisly.launcher.controlcenter

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * User-adjustable settings of the Hoisly Control Center: panel size/position, backdrop appearance,
 * and independently controlled edge strips. All values are persisted across process/device restarts.
 */
data class ControlCenterPreferences(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** Opacity of the strip under the status bar: 0 = invisible (still tappable), 1 = solid. */
    val handleAlpha: Float = DEFAULT_HANDLE_ALPHA,
    /** Length of the strip in dp. */
    val handleLength: Float = DEFAULT_HANDLE_LENGTH,
    /** Fixed look, no longer configurable. */
    val backgroundDim: Float = DEFAULT_DIM,
    val backgroundMode: Int = 1,
    val blurIntensity: Float = 0.72f,
    /** Blur isi kaca Liquid Control Center, terpisah dari setelan Hoisly. */
    val liquidBlur: Float = 0.35f,
    val lgRefraction: Float = 1.0f,
    val lgEmboss: Float = 0.0f,
    val lgDispersion: Float = 0.0f,
    val lgShine: Float = 1.0f,
    val lgEdge: Float = 2.0f,
    val lgMilk: Float = 0.0f,
    val lgSaturation: Float = 1f,
    val lgDepth: Float = 0f,
    val capsuleBulge: Float = 0.03f,
    /** Kecerahan kaca khusus Control Center; 0.5 = netral. */
    val glassBrightness: Float = 0.5f,
    /** Corner radius for the large Control Center glass cards, in dp. */
    val panelCornerRadius: Float = 34f,
    /** Overall glass-panel opacity. 1 = fully visible, lower values reveal more of the backdrop. */
    val panelOpacity: Float = 1f,
    /** 0 = automatic wallpaper/system theme, 1 = blue, 2 = green, 3 = orange. */
    val indicatorColor: Int = 0,
    val animationStyle: Int = 0,
    /** Which built-in tile arrangement the shade uses, see [CcLayout]. */
    val layout: CcLayout = CcLayout.Hiosly,
    /** Strip that opens the system Recents with a double tap (same idea as the Control Center strip). */
    val recentsEnabled: Boolean = true,
    /** Opacity of the Recents strip: 0 = invisible (still works), 1 = solid. */
    val recentsAlpha: Float = DEFAULT_RECENTS_ALPHA,
    /** Length of the Recents strip in dp. */
    val recentsLength: Float = DEFAULT_RECENTS_LENGTH,
    /** Where the Recents strip sits under the status bar: [RECENTS_LEFT] or [RECENTS_CENTER]. */
    val recentsPosition: Int = RECENTS_LEFT,
    /** Opens the iOS-style stacked app switcher instead of the phone's own Recents (needs Shizuku). */
    val recentsSwitcher: Boolean = true,
    /** Master switch for the Control Center panel and its launcher strip. */
    val controlCenterEnabled: Boolean = true,
    /** Master switch for the Control Center edge strip. */
    val handleEnabled: Boolean = false,
    /** Disable both touch overlays in landscape (gaming) mode. */
    val disableStripsInLandscape: Boolean = true,
    /** Free placement of the Control Center strip: centre of the strip as a fraction (0..1) of the screen. */
    val handleFree: Boolean = false,
    val handleX: Float = 0.8f,
    val handleY: Float = 0.05f,
    /** Free placement of the Recent Apps strip, same idea. */
    val recentsFree: Boolean = false,
    val recentsX: Float = 0.2f,
    val recentsY: Float = 0.05f,
    /** Swipe down from the top edge opens the Control Center in EVERY app (not only on the home screen). */
    val swipeEnabled: Boolean = true,
    /** Height of the invisible swipe zone along the top edge, in dp. */
    val swipeHeight: Float = DEFAULT_SWIPE_HEIGHT,
    /** Share of the screen width (from the right edge) the swipe zone covers: 0.3 .. 1. */
    val swipeWidth: Float = DEFAULT_SWIPE_WIDTH,
    /** Tint the swipe zone so its place can be seen while adjusting it. */
    val swipeShowZone: Boolean = false,
    /** Hoisly's own iOS-style volume HUD (portrait: left edge, landscape: top centre). */
    val volumeHudEnabled: Boolean = true,
    /** Swipe area of Recent Apps in the bottom-left corner. */
    val recentsZoneWidth: Float = 72f,
    val recentsZoneHeight: Float = 24f,
    val recentsShowZone: Boolean = false,
    /** Gap between the swipe area and the bottom of the screen, in dp. */
    val recentsZoneBottom: Float = 0f,
) {
    companion object {
        const val DEFAULT_DIM = 0.10f
        const val DEFAULT_SWIPE_HEIGHT = 44f
        const val MIN_SWIPE_HEIGHT = 20f
        const val MAX_SWIPE_HEIGHT = 140f
        const val DEFAULT_SWIPE_WIDTH = 0.5f
        const val MAX_DIM = 0.85f
        const val DEFAULT_HANDLE_ALPHA = 0.45f
        const val DEFAULT_HANDLE_LENGTH = 92f
        const val MIN_HANDLE_LENGTH = 40f
        const val MAX_HANDLE_LENGTH = 200f
        const val DEFAULT_RECENTS_ALPHA = 0.35f
        const val DEFAULT_RECENTS_LENGTH = 92f
        const val RECENTS_LEFT = 0
        const val RECENTS_CENTER = 1
        private const val FILE = "hoisly_control_center"
        private val mutable = MutableStateFlow(ControlCenterPreferences())
        val state: StateFlow<ControlCenterPreferences> = mutable
        @Volatile private var initialized = false

        @Synchronized
        fun reload(context: Context) {
            initialized = false
            init(context)
        }

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            mutable.value = ControlCenterPreferences(
                scale = p.getFloat("scale", 1f).coerceIn(0.75f, 1.2f),
                offsetX = p.getFloat("offset_x", 0f).coerceIn(-48f, 48f),
                offsetY = p.getFloat("offset_y", 0f).coerceIn(-48f, 48f),
                handleAlpha = p.getFloat("handle_alpha", DEFAULT_HANDLE_ALPHA).coerceIn(0f, 1f),
                handleLength = p.getFloat("handle_length", DEFAULT_HANDLE_LENGTH).coerceIn(MIN_HANDLE_LENGTH, MAX_HANDLE_LENGTH),
                layout = CcLayout.fromStored(p.getString("layout", null)),
                recentsEnabled = p.getBoolean("recents_enabled", true),
                recentsAlpha = p.getFloat("recents_alpha", DEFAULT_RECENTS_ALPHA).coerceIn(0f, 1f),
                recentsLength = p.getFloat("recents_length", DEFAULT_RECENTS_LENGTH).coerceIn(MIN_HANDLE_LENGTH, MAX_HANDLE_LENGTH),
                recentsPosition = p.getInt("recents_position", RECENTS_LEFT).coerceIn(RECENTS_LEFT, RECENTS_CENTER),
                recentsSwitcher = p.getBoolean("recents_switcher", true),
                controlCenterEnabled = p.getBoolean("cc_enabled", true),
                handleEnabled = false, // the Control Center strip was removed: swipe only
                recentsZoneWidth = p.getFloat("recents_zone_w", 72f).coerceIn(48f, 400f),
                recentsZoneBottom = p.getFloat("recents_bottom_v2", 0f).coerceIn(0f, 200f),
                recentsZoneHeight = p.getFloat("recents_h_v2", 24f).coerceIn(12f, 240f),
                recentsShowZone = p.getBoolean("recents_zone_show", false),
                disableStripsInLandscape = p.getBoolean("strips_disable_landscape", true),
                handleFree = p.getBoolean("handle_free", false),
                handleX = p.getFloat("handle_x", 0.8f).coerceIn(0f, 1f),
                handleY = p.getFloat("handle_y", 0.05f).coerceIn(0f, 1f),
                recentsFree = p.getBoolean("recents_free", false),
                recentsX = p.getFloat("recents_x", 0.2f).coerceIn(0f, 1f),
                recentsY = p.getFloat("recents_y", 0.05f).coerceIn(0f, 1f),
                backgroundDim = p.getFloat("background_dim", DEFAULT_DIM).coerceIn(0f, MAX_DIM),
                backgroundMode = p.getInt("background_mode", 1).coerceIn(0, 2),
                blurIntensity = p.getFloat("blur_intensity", 0.72f).coerceIn(0f, 1f),
                liquidBlur = p.getFloat("liquid_blur", 0.35f).coerceIn(0f, 1f),
                lgRefraction = p.getFloat("lg_refraction", 1.0f).coerceIn(0f, 1f),
                lgEmboss = p.getFloat("lg_emboss", 0.0f).coerceIn(0f, 1f),
                lgDispersion = p.getFloat("lg_dispersion", 0.0f).coerceIn(0f, 1f),
                lgShine = p.getFloat("lg_shine", 1.0f).coerceIn(0f, 1f),
                lgEdge = p.getFloat("lg_edge", 2.0f).coerceIn(0f, 4f),
                lgMilk = p.getFloat("lg_milk", 0.0f).coerceIn(0f, 1f),
                lgSaturation = p.getFloat("lg_saturation", 1f).coerceIn(0f, 2f),
                lgDepth = p.getFloat("lg_depth", 0f).coerceIn(0f, 1f),
                capsuleBulge = p.getFloat("capsule_bulge", 0.03f).coerceIn(0f, 0.08f),
                glassBrightness = p.getFloat("glass_brightness", 0.5f).coerceIn(0f, 1f),
                panelCornerRadius = p.getFloat("panel_corner_radius", 34f).coerceIn(16f, 48f),
                panelOpacity = p.getFloat("panel_opacity", 1f).coerceIn(0.45f, 1f),
                indicatorColor = p.getInt("indicator_color", 0).coerceIn(0, 3),
                swipeEnabled = p.getBoolean("swipe_enabled", true),
                swipeHeight = p.getFloat("swipe_height", DEFAULT_SWIPE_HEIGHT).coerceIn(MIN_SWIPE_HEIGHT, MAX_SWIPE_HEIGHT),
                swipeWidth = p.getFloat("swipe_width", DEFAULT_SWIPE_WIDTH).coerceIn(0.3f, 1f),
                swipeShowZone = p.getBoolean("swipe_show_zone", false),
                volumeHudEnabled = p.getBoolean("volume_hud_enabled", true),
            )
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (ControlCenterPreferences) -> ControlCenterPreferences) {
            val next = change(mutable.value).let {
                it.copy(
                    scale = it.scale.coerceIn(0.75f, 1.2f),
                    offsetX = it.offsetX.coerceIn(-48f, 48f),
                    offsetY = it.offsetY.coerceIn(-48f, 48f),
                    handleAlpha = it.handleAlpha.coerceIn(0f, 1f),
                    handleLength = it.handleLength.coerceIn(MIN_HANDLE_LENGTH, MAX_HANDLE_LENGTH),
                    recentsAlpha = it.recentsAlpha.coerceIn(0f, 1f),
                    recentsLength = it.recentsLength.coerceIn(MIN_HANDLE_LENGTH, MAX_HANDLE_LENGTH),
                    recentsPosition = it.recentsPosition.coerceIn(RECENTS_LEFT, RECENTS_CENTER),
                    handleX = it.handleX.coerceIn(0f, 1f),
                    handleY = it.handleY.coerceIn(0f, 1f),
                    recentsX = it.recentsX.coerceIn(0f, 1f),
                    recentsY = it.recentsY.coerceIn(0f, 1f),
                    panelCornerRadius = it.panelCornerRadius.coerceIn(16f, 48f),
                    panelOpacity = it.panelOpacity.coerceIn(0.45f, 1f),
                    indicatorColor = it.indicatorColor.coerceIn(0, 3),
                    swipeHeight = it.swipeHeight.coerceIn(MIN_SWIPE_HEIGHT, MAX_SWIPE_HEIGHT),
                    swipeWidth = it.swipeWidth.coerceIn(0.3f, 1f),
                )
            }
            mutable.value = next
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putFloat("scale", next.scale)
                .putFloat("offset_x", next.offsetX)
                .putFloat("offset_y", next.offsetY)
                .putFloat("handle_alpha", next.handleAlpha)
                .putFloat("recents_zone_w", next.recentsZoneWidth)
                .putFloat("recents_h_v2", next.recentsZoneHeight)
                .putFloat("recents_bottom_v2", next.recentsZoneBottom)
                .putBoolean("recents_zone_show", next.recentsShowZone)
                .putFloat("handle_length", next.handleLength)
                .putString("layout", next.layout.name)
                .putBoolean("recents_enabled", next.recentsEnabled)
                .putFloat("recents_alpha", next.recentsAlpha)
                .putFloat("recents_length", next.recentsLength)
                .putInt("recents_position", next.recentsPosition)
                .putBoolean("recents_switcher", next.recentsSwitcher)
                .putBoolean("cc_enabled", next.controlCenterEnabled)
                .putBoolean("handle_enabled", next.handleEnabled)
                .putBoolean("strips_disable_landscape", next.disableStripsInLandscape)
                .putBoolean("handle_free", next.handleFree)
                .putFloat("handle_x", next.handleX)
                .putFloat("handle_y", next.handleY)
                .putBoolean("recents_free", next.recentsFree)
                .putFloat("recents_x", next.recentsX)
                .putFloat("recents_y", next.recentsY)
                .putFloat("background_dim", next.backgroundDim.coerceIn(0f, MAX_DIM))
                .putInt("background_mode", next.backgroundMode.coerceIn(0, 2))
                .putFloat("blur_intensity", next.blurIntensity.coerceIn(0f, 1f))
                .putFloat("liquid_blur", next.liquidBlur.coerceIn(0f, 1f))
                .putFloat("lg_refraction", next.lgRefraction.coerceIn(0f, 1f))
                .putFloat("lg_emboss", next.lgEmboss.coerceIn(0f, 1f))
                .putFloat("lg_dispersion", next.lgDispersion.coerceIn(0f, 1f))
                .putFloat("lg_shine", next.lgShine.coerceIn(0f, 1f))
                .putFloat("lg_edge", next.lgEdge.coerceIn(0f, 4f))
                .putFloat("lg_milk", next.lgMilk.coerceIn(0f, 1f))
                .putFloat("lg_saturation", next.lgSaturation.coerceIn(0f, 2f))
                .putFloat("lg_depth", next.lgDepth.coerceIn(0f, 1f))
                .putFloat("capsule_bulge", next.capsuleBulge.coerceIn(0f, 0.08f))
                .putFloat("glass_brightness", next.glassBrightness.coerceIn(0f, 1f))
                .putFloat("panel_corner_radius", next.panelCornerRadius.coerceIn(16f, 48f))
                .putFloat("panel_opacity", next.panelOpacity.coerceIn(0.45f, 1f))
                .putInt("indicator_color", next.indicatorColor.coerceIn(0, 3))
                .putBoolean("swipe_enabled", next.swipeEnabled)
                .putFloat("swipe_height", next.swipeHeight)
                .putFloat("swipe_width", next.swipeWidth)
                .putBoolean("swipe_show_zone", next.swipeShowZone)
                .putBoolean("volume_hud_enabled", next.volumeHudEnabled)
                .apply()
        }

        fun reset(context: Context) {
            update(context) { ControlCenterPreferences() }
            TileLayoutStore.reload(context)
        }
    }
}
