package com.hoisly.launcher.controlcenter

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Expansion of the shade: 0 = closed, 1 = notification shade with quick tiles,
 * 2 = full control center. This mirrors OxygenOS's combined (non-separate) mode,
 * where a first pull shows notifications and a second pull expands the tiles.
 *
 * [scope] must run on AndroidUiDispatcher.Main so animations have a frame clock.
 */
class ShadeController(
    private val scope: CoroutineScope,
    /** Finger travel, in px, that takes the shade from closed to the notification stage. */
    private val openDistance: Float,
    /** Finger travel, in px, from the notification stage to the full control center. */
    private val expandDistance: Float,
    /** Velocity, in px/s, above which a release counts as a fling. */
    private val flingVelocity: Float,
    private val onShownChange: (Boolean) -> Unit,
) {
    val expansion = Animatable(0f)

    /**
     * Opening animation on its OWN clock (0 -> 1 in ~0.5 s), started the instant the pull / tap begins. The panel and
     * its tiles follow max(finger, entrance), so the "tiles grow out of a blur, top rows first" animation of the
     * reference video plays from the very first frame, not only after the finger has already finished swiping.
     * Reset to 0 as soon as a close starts, so closing keeps following [expansion] exactly as before.
     */
    val entrance = Animatable(0f)
    private var entranceJob: Job? = null

    /** True while the opening clock is still running (see [openProgress]). */
    @Volatile private var entranceRunning = false

    /** Jari sedang mendorong panel ke atas: panel ikut jari, tombol tetap terlihat. */
    @Volatile private var closingDrag = false

    /**
     * Opening progress of the panel. While the entrance clock runs, the panel can never be AHEAD of it, so a fast swipe
     * no longer makes the panel appear fully at once (only the tiles animating afterwards); everything plays together.
     * Slower pulls still follow the finger. Once the clock is done (or a close started) it behaves as before.
     */
    fun openProgress(fingerProgress: Float): Float =
        if (closingDrag) fingerProgress
        else if (entranceRunning) minOf(fingerProgress, entrance.value)
        else maxOf(fingerProgress, entrance.value)

    /**
     * Frame-driven (not wall-clock): each frame advances the clock by at most ~18 ms. The first frames of a freshly shown
     * panel are heavy (compose + blur) and used to eat the animation, so it looked like it only started at the bottom.
     */
    private fun startEntrance() {
        entranceJob?.cancel()
        entranceRunning = true
        closingDrag = false
        entranceJob = scope.launch {
            entrance.snapTo(0f)
            val ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            var t = 0f
            var last = -1L
            while (t < 1f) {
                val now = withFrameNanos { it }
                if (last >= 0L) t += ((now - last) / 1_000_000f).coerceAtMost(18f) / ENTRANCE_MS
                last = now
                entrance.snapTo(ease.transform(t.coerceAtMost(1f)))
            }
            entranceRunning = false
        }
    }

    private fun resetEntrance() {
        entranceJob?.cancel()
        entranceRunning = false
        closingDrag = false
        entranceJob = scope.launch { entrance.snapTo(0f) }
    }
    private var job: Job? = null
    private var shown = false
    // Drag positions are applied by coroutines that may be cancelled before they run,
    // so the logical position during a drag is kept here, synchronously.
    private var dragValue = -1f

    val isOpen: Boolean get() = shown

    /**
     * False the moment a close (tap, fling, back) has started, true again as soon as a pull or open starts.
     * [isOpen] only turns false when the close spring has completely ended, so the swipe / tap strips used to wait
     * for that before coming back. They follow this instead, so they are usable again right away.
     */
    @Volatile var wantsOpen: Boolean = false
        private set(value) {
            field = value
            wantsOpenState.value = value
        }

    /**
     * Compose-observable twin of [wantsOpen]. The panel watches it to pull the blurred backdrop out the moment a
     * close starts, instead of letting the old picture ride the close spring down over the live app.
     */
    val wantsOpenState = mutableStateOf(false)

    /**
     * True for a split second while we take over from SystemUI's own shade (it was started by the same
     * swipe). The panel draws a dark cover so the phone's shade is never seen under ours.
     */
    val systemCover = mutableStateOf(false)

    private fun show(v: Boolean) {
        if (v != shown) {
            shown = v
            onShownChange(v)
        }
    }

    /** Drag by [dy] px; positive pulls the shade further open. [maxStage] caps how far a drag may go. */
    fun dragBy(dy: Float, maxStage: Float = 2f) {
        job?.cancel()
        val cur = if (dragValue >= 0f) dragValue else expansion.value
        val dist = if (cur < 1f || (cur == 1f && dy < 0)) openDistance else expandDistance
        var next = cur + dy / dist
        // Crossing stage 1 switches to the other distance; split the step so the rate stays right.
        if (cur < 1f && next > 1f) next = 1f + (next - 1f) * openDistance / expandDistance
        if (cur > 1f && next < 1f) next = 1f - (1f - next) * expandDistance / openDistance
        next = next.coerceIn(0f, maxStage)
        if (cur <= 0f && next > 0f) startEntrance()
        else if (next < cur - 0.01f && entrance.value >= 0.999f) closingDrag = true
        else if (next > cur) {
            closingDrag = false
            // Panel ditarik lagi saat sedang menutup: jam animasi sudah nol, harus dijalankan ulang.
            if (!entranceRunning && entrance.value < 0.999f) startEntrance()
        }
        dragValue = next
        if (next > 0f) { wantsOpen = true; show(true) }
        job = scope.launch { expansion.snapTo(next) }
    }

    /** Release after a drag. [velocity] is px/s, positive meaning "more open". */
    fun settle(velocity: Float, maxStage: Float = 2f) {
        val cur = if (dragValue >= 0f) dragValue else expansion.value
        val stageVel = velocity / (if (cur < 1f) openDistance else expandDistance)
        val target = when {
            velocity > flingVelocity -> ceil(cur + 0.001f)
            velocity < -flingVelocity -> floor(cur - 0.001f)
            else -> cur.roundToInt().toFloat()
        }.coerceIn(0f, maxStage)
        animateTo(target, stageVel, from = cur)
    }

    /** Opening and closing from a tap or a take-over use a short eased tween, so the animation is always visible. */
    fun open(stage: Float = 1f) = animateTo(stage, 0f, smooth = true)

    fun close() = animateTo(0f, 0f, smooth = true)

    fun closeNow() {
        wantsOpen = false
        job?.cancel()
        resetEntrance()
        dragValue = -1f
        job = scope.launch {
            expansion.snapTo(0f)
            if (shown) show(false) else onShownChange(false)
        }
    }

    private fun animateTo(target: Float, velocity: Float, from: Float = -1f, smooth: Boolean = false) {
        job?.cancel()
        dragValue = -1f
        wantsOpen = target > 0f
        if (target > 0f) show(true)
        if (target == 0f) resetEntrance()
        else {
            closingDrag = false
            // Panel akan terbuka: jam animasi wajib sampai 1, kalau tidak semua tombol tetap tak terlihat.
            val stalled = !entranceRunning && entrance.value < 0.999f
            if (stalled || (expansion.value < 0.05f && from < 0.05f)) startEntrance()
        }
        val opening = target >= expansion.value
        val stiffness = if (opening) 320f else 290f
        job = scope.launch {
            if (from >= 0f) expansion.snapTo(from)
            val spec = when {
                // Closing: normal-looking, about 0.2 s, critically damped (no bounce, no long tail). The window already
                // lets touches through the moment the close starts, so nothing underneath is blocked meanwhile.
                target == 0f -> spring<Float>(dampingRatio = 1f, stiffness = CLOSE_STIFFNESS, visibilityThreshold = CLOSE_THRESHOLD)
                smooth -> spring<Float>(dampingRatio = 0.82f, stiffness = 340f, visibilityThreshold = 0.001f)
                else -> spring<Float>(dampingRatio = 0.76f, stiffness = stiffness, visibilityThreshold = 0.001f)
            }
            expansion.animateTo(target, spec, initialVelocity = velocity)
            if (target == 0f) {
                expansion.snapTo(0f)
                show(false)
            }
        }
    }

    fun isSettled(): Boolean = !expansion.isRunning && abs(expansion.value - expansion.value.roundToInt()) < 0.001f

    private companion object {
        const val ENTRANCE_MS = 600f
        const val CLOSE_STIFFNESS = 900f
        const val CLOSE_THRESHOLD = 0.02f
    }
}
