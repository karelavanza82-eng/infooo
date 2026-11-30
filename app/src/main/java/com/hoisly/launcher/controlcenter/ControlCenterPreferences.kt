package com.hoisly.launcher.controlcenter

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** User-adjustable geometry and translucency for the Hoisly Control Center. */
data class ControlCenterPreferences(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** How dark the see-through backdrop behind the glass is: 0 = clear, 0.85 = very dark (the glass stays see-through). */
    val backgroundDim: Float = DEFAULT_DIM,
    /** 0 = transparent wallpaper, 1 = frosted/blurred backdrop. */
    val backgroundMode: Int = 1,
    /** Strength of the system blur-behind effect, 0..1. */
    val blurIntensity: Float = 0.72f,
    /** 0 = iOS spring-like ease, 1 = HyperOS smooth ease. */
    val animationStyle: Int = 0,
    /** Which built-in tile arrangement the shade uses, see [CcLayout]. */
    val layout: CcLayout = CcLayout.Hiosly1,
    /** Where the swipe-down zone starts, in dp below the top edge (0 = the very top, as the system shade). */
    val triggerTop: Float = 40f,
) {
    companion object {
        const val DEFAULT_DIM = 0.10f
        const val MAX_DIM = 0.85f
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
                backgroundDim = p.getFloat("background_dim", DEFAULT_DIM).coerceIn(0f, MAX_DIM),
                backgroundMode = p.getInt("background_mode", 1).coerceIn(0, 1),
                blurIntensity = p.getFloat("blur_intensity", 0.72f).coerceIn(0f, 1f),
                animationStyle = p.getInt("animation_style", 0).coerceIn(0, 1),
                layout = CcLayout.fromStored(p.getString("layout", null)),
                triggerTop = p.getFloat("trigger_top", 40f).coerceIn(0f, 300f),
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
                    backgroundDim = it.backgroundDim.coerceIn(0f, MAX_DIM),
                    backgroundMode = it.backgroundMode.coerceIn(0, 1),
                    blurIntensity = it.blurIntensity.coerceIn(0f, 1f),
                    animationStyle = it.animationStyle.coerceIn(0, 1),
                    triggerTop = it.triggerTop.coerceIn(0f, 300f),
                )
            }
            mutable.value = next
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putFloat("scale", next.scale)
                .putFloat("offset_x", next.offsetX)
                .putFloat("offset_y", next.offsetY)
                .putFloat("background_dim", next.backgroundDim)
                .putInt("background_mode", next.backgroundMode)
                .putFloat("blur_intensity", next.blurIntensity)
                .putInt("animation_style", next.animationStyle)
                .putString("layout", next.layout.name)
                .putFloat("trigger_top", next.triggerTop)
                .apply()
        }

        fun reset(context: Context) {
            update(context) { ControlCenterPreferences() }
            TileLayoutStore.reload(context)
        }
    }
}
