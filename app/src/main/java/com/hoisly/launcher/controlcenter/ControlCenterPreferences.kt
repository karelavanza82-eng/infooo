package com.hoisly.launcher.controlcenter

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * User-adjustable settings of the Hoisly Control Center: panel size/position and the opacity of the
 * tap strip. The look (blur, dim, animation curve) is fixed; those fields only keep their defaults.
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
    val animationStyle: Int = 0,
    /** Which built-in tile arrangement the shade uses, see [CcLayout]. */
    val layout: CcLayout = CcLayout.Hiosly1,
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
    /** Landscape (games): both strips are removed completely, so nothing can be tapped by accident. */
    val stripsOffInLandscape: Boolean = false,
) {
    companion object {
        const val DEFAULT_DIM = 0.10f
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
                stripsOffInLandscape = p.getBoolean("strips_off_landscape", false),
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
                )
            }
            mutable.value = next
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putFloat("scale", next.scale)
                .putFloat("offset_x", next.offsetX)
                .putFloat("offset_y", next.offsetY)
                .putFloat("handle_alpha", next.handleAlpha)
                .putFloat("handle_length", next.handleLength)
                .putString("layout", next.layout.name)
                .putBoolean("recents_enabled", next.recentsEnabled)
                .putFloat("recents_alpha", next.recentsAlpha)
                .putFloat("recents_length", next.recentsLength)
                .putInt("recents_position", next.recentsPosition)
                .putBoolean("recents_switcher", next.recentsSwitcher)
                .putBoolean("strips_off_landscape", next.stripsOffInLandscape)
                .apply()
        }

        fun reset(context: Context) {
            update(context) { ControlCenterPreferences() }
            TileLayoutStore.reload(context)
        }
    }
}
