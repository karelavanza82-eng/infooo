package com.hoisly.launcher.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Motion tokens: every spring and duration of the launcher comes from here, so surfaces that
 * open, settle or react to a touch move with the same character, like iOS.
 *
 * Springs are interruptible: a new target keeps the current velocity instead of restarting.
 * Compose scales them with the system animator duration scale.
 */
object Motion {
    @Volatile private var speedPercent: Int = 50

    /** 0% is deliberately slow (2.5x duration); 50% is default; 100% is fast (0.35x). */
    fun setSpeedPercent(value: Int) { speedPercent = value.coerceIn(0, 100) }

    // Snapshot state so composables that read it recompose when Performance mode is toggled.
    private var performance: Boolean by mutableStateOf(false)

    /** True while Performance mode is on: springs settle without overshoot and decorative loops stop. */
    val isPerformance: Boolean get() = performance

    fun applyPerformance(value: Boolean) { performance = value }

    /** Springs that overshoot are critically damped in Performance mode: less work, no wobble. */
    private fun damp(ratio: Float): Float = if (performance) 1f else ratio

    private val durationMultiplier: Float
        get() = 2.5f - (speedPercent / 100f * 2.15f)

    private fun scaledDuration(baseMs: Int): Int = (baseMs * durationMultiplier).toInt().coerceAtLeast(1)

    private val stiffnessMultiplier: Float
        get() = 1f / (durationMultiplier * durationMultiplier)

    // Damping/stiffness pairs; see the spec functions below for where each is used.
    private const val EXPAND_DAMPING = 0.86f
    private const val EXPAND_STIFFNESS = 380f
    private const val POP_DAMPING = 0.8f
    private const val POP_STIFFNESS = 500f
    private const val SHEET_DAMPING = 0.9f
    private const val SHEET_STIFFNESS = 400f
    private const val SETTLE_DAMPING = 0.82f
    private const val SETTLE_STIFFNESS = 420f
    private const val CONTROL_DAMPING = 0.75f
    private const val CONTROL_STIFFNESS = 500f
    private const val BOUNCY_DAMPING = 0.6f
    private const val BOUNCY_STIFFNESS = 400f
    private const val PRESS_STIFFNESS = 600f
    private const val FADE_STIFFNESS = 400f
    private const val GEL_DAMPING = 0.5f
    private const val GEL_STIFFNESS = 300f

    /** Short fade of small helpers (jiggle amount, merge halo). */
    val QUICK_FADE_MS: Int get() = MotionCurves.tweenMs("quick_fade", scaledDuration(150))
    /** The surface of an app growing out of its icon, and shrinking back into it. */
    val APP_OPEN_MS: Int get() = scaledDuration(430)
    val APP_CLOSE_MS: Int get() = scaledDuration(380)
    /**
     * The app is started this long after the tap (just enough for the surface's first frame), so the
     * app's own cold start runs in parallel with the animation instead of after it. Deliberately not
     * scaled by the animation speed: it is latency, not choreography.
     */
    const val APP_LEAD_MS: Long = 300
    /** If no app covers the home screen by then, the surface returns to its icon. */
    const val APP_START_TIMEOUT_MS: Long = 2500
    /** Corner of the full-screen surface. */
    const val APP_WINDOW_CORNER_DP: Float = 36f
    /** How much the home screen shrinks behind the surface. */
    const val APP_HOME_SHRINK: Float = 0.075f
    /** Fade-in of the drop marker under a dragged item. */
    const val MARKER_FADE_MS: Int = 180
    /** How much an item grows when a drag lifts it off the grid, like iOS. */
    val LIFT_SCALE: Float get() = MotionCurves.value("lift.scale")
    /** Push/pop between settings screens. */
    const val PUSH_MS: Int = 420
    /** Island shape: a soft spring with a little overshoot, like the Dynamic Island. */
    const val ISLAND_DAMPING_DEFAULT: Float = 0.72f
    const val ISLAND_STIFFNESS_DEFAULT: Float = 260f
    /** Edited curve of the island shape (Spring), else the built-in spring. */
    val ISLAND_DAMPING: Float get() = MotionCurves.prop("island.motion").curve.let { if (MotionCurves.isCustom("island.motion") && it.type == CurveType.Spring) it.damping else ISLAND_DAMPING_DEFAULT }
    val ISLAND_STIFFNESS: Float get() = MotionCurves.prop("island.motion").curve.let { if (MotionCurves.isCustom("island.motion") && it.type == CurveType.Spring) it.stiffness * MotionCurves.speed("island") * MotionCurves.speed("island") else ISLAND_STIFFNESS_DEFAULT }
    /** Island content: the old one fades out first, the new one unblurs while the shape grows. */
    val ISLAND_OUT_MS: Int get() = MotionCurves.tweenMs("island_out", scaledDuration(120))
    val ISLAND_IN_MS: Int get() = MotionCurves.tweenMs("island_in", scaledDuration(280))
    val ISLAND_IN_DELAY_MS: Int get() = scaledDuration(80)

    /** UIKit's default navigation curve: a fast start and a long, soft landing. */
    val IosEasing: Easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)

    /** A surface growing out of its source and back: folders, App Library categories, returning home. */
    fun <T> expand(): FiniteAnimationSpec<T> = MotionCurves.spec("expand", spring(damp(EXPAND_DAMPING), EXPAND_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /**
     * A folder opening: a livelier spring than [expand] with a soft overshoot, so the panel "pops" out of its
     * tile and settles. Springs run on the render thread from graphicsLayer lambdas, so it stays at the
     * display's full frame rate; Performance mode makes it critically damped (no overshoot).
     */
    fun <T> folderOpen(): FiniteAnimationSpec<T> = MotionCurves.spec("folder", spring(damp(0.72f), 330f * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** The long-press menu and a dragged item lifting off: quicker than [expand], with a hint of overshoot. */
    fun <T> pop(): FiniteAnimationSpec<T> = MotionCurves.spec("pop", spring(damp(POP_DAMPING), POP_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Bottom sheets sliding in and out: the widget gallery, the stack editor. */
    fun <T> sheet(): FiniteAnimationSpec<T> = MotionCurves.spec("sheet", spring(SHEET_DAMPING, SHEET_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Content moving to a new place: grid slots, the drop marker, the edit-mode inset. */
    fun <T> settle(): FiniteAnimationSpec<T> = MotionCurves.spec("settle", spring(damp(SETTLE_DAMPING), SETTLE_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Toggles and segment highlights. */
    fun <T> control(): FiniteAnimationSpec<T> = MotionCurves.spec("control", spring(damp(CONTROL_DAMPING), CONTROL_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Playful feedback that overshoots: a folder or stack inviting a drop. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = MotionCurves.spec("bouncy", spring(damp(BOUNCY_DAMPING), BOUNCY_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Press-down scale of buttons: no overshoot. */
    fun <T> press(): FiniteAnimationSpec<T> = MotionCurves.spec("press", spring(stiffness = PRESS_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Liquid glass under a finger: springy, it overshoots and wobbles back like a gel. */
    fun <T> gel(): FiniteAnimationSpec<T> = MotionCurves.spec("gel", spring(damp(GEL_DAMPING), GEL_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    /** Scrims, the home blur and fades of overlays, so dimming keeps pace with blurring. */
    fun <T> fade(): FiniteAnimationSpec<T> = MotionCurves.spec("fade", spring(stiffness = FADE_STIFFNESS * stiffnessMultiplier), stiffnessMultiplier, durationMultiplier)

    fun <T> quickFade(): FiniteAnimationSpec<T> = MotionCurves.spec("quick_fade", tween<T>(QUICK_FADE_MS), 1f, durationMultiplier)

    fun <T> push(): FiniteAnimationSpec<T> = MotionCurves.spec("push", tween<T>((PUSH_MS * durationMultiplier).toInt().coerceAtLeast(1), easing = IosEasing), 1f, durationMultiplier)
}

/**
 * What each kind of touch feels like. The system maps these to the device's vibrator and
 * honors the user's touch feedback setting; constants newer than the running Android
 * fall back to the closest older one.
 */
object Haptics {
    /** An item lifts off the screen: long press, drag start. */
    val Lift: HapticFeedbackType = HapticFeedbackType.LongPress
    /** A drop target becomes active, a stack snaps to another widget, a segment changes. */
    val Tick: HapticFeedbackType = HapticFeedbackType.SegmentTick
    /** A swipe passed the point where it will open something (search). */
    val Threshold: HapticFeedbackType = HapticFeedbackType.GestureThresholdActivate
    /** A mode was entered: jiggle mode. */
    val Confirm: HapticFeedbackType = HapticFeedbackType.Confirm
    val ToggleOn: HapticFeedbackType = HapticFeedbackType.ToggleOn
    val ToggleOff: HapticFeedbackType = HapticFeedbackType.ToggleOff
}
