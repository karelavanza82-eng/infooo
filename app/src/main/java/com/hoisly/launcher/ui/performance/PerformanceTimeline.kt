package com.hoisly.launcher.ui.performance

/**
 * Pure timing of the Performance mode switch-on effect, as a function of the milliseconds since it
 * started. Everything that takes part (the island, the home screen, the status bar) reads the same
 * clock ([PerformanceFx.elapsedMs]) and derives its own frame from here, so the three never drift apart.
 *
 *  1. Morph  - the island turns into the big rounded shape with the light along its bottom edge.
 *  2. Suck   - the whole screen (icons, widgets, status bar) is pulled up into the island.
 *  3. Wave   - the screen is thrown back out of the island as a wave travelling down.
 */
object PerformanceTimeline {
    enum class Phase { Idle, Morph, Suck, Wave }

    const val MORPH_MS = 2600L
    const val SUCK_MS = 1300L
    const val WAVE_MS = 1300L
    const val TOTAL_MS = MORPH_MS + SUCK_MS + WAVE_MS

    /** The island reaches its big shape this quickly. */
    private const val BLOB_IN_MS = 480L

    /** The island shrinks back to its normal pill this long after the suck ended. */
    private const val BLOB_OUT_MS = 520L

    private const val GLOW_IN_MS = 420L
    private const val GLOW_OUT_MS = 380L

    private const val SUCK_START = MORPH_MS
    private const val WAVE_START = MORPH_MS + SUCK_MS

    fun phase(ms: Long): Phase = when {
        ms < 0L || ms >= TOTAL_MS -> Phase.Idle
        ms < SUCK_START -> Phase.Morph
        ms < WAVE_START -> Phase.Suck
        else -> Phase.Wave
    }

    /** 0 = normal island pill, 1 = the big rounded shape. No overshoot: the shape never bounces. */
    fun blob(ms: Long): Float {
        if (ms < 0L || ms >= TOTAL_MS) return 0f
        val grow = easeOutCubic(ms / BLOB_IN_MS.toFloat())
        val shrink = 1f - easeInOutCubic((ms - WAVE_START) / BLOB_OUT_MS.toFloat())
        return minOf(grow, shrink).coerceIn(0f, 1f)
    }

    /** Intensity of the coloured light along the bottom of the big island shape. */
    fun glow(ms: Long): Float {
        if (ms < 0L || ms >= MORPH_MS) return 0f
        val rise = smooth(ms / GLOW_IN_MS.toFloat())
        val fall = 1f - smooth((ms - (MORPH_MS - GLOW_OUT_MS)) / GLOW_OUT_MS.toFloat())
        return minOf(rise, fall)
    }

    /**
     * How far the screen is pulled into the island: 0 = untouched, 1 = a speck at the island.
     * Rises during the suck, is held for an instant, and is released fast (a hard throw) at the start of the wave.
     */
    fun pull(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> easeInOutCubic((ms - SUCK_START) / SUCK_MS.toFloat())
        Phase.Wave -> 1f - easeOutQuart((ms - WAVE_START) / WAVE_MS.toFloat())
    }

    /** Progress 0..1 of the ring that travels down the screen while it comes back, or -1 outside the wave. */
    fun ring(ms: Long): Float =
        if (phase(ms) == Phase.Wave) easeOutCubic((ms - WAVE_START) / WAVE_MS.toFloat()) else -1f

    /** Strength of the blur / dimming / bloom: follows the pull, so the screen is clear at both ends. */
    fun intensity(ms: Long): Float {
        val p = pull(ms)
        return p * p * (3f - 2f * p)
    }

    /**
     * The status bar sits right at the island, so it is the last thing pulled in and the first thing
     * to come back: its own pull is delayed on the way in and early on the way out.
     */
    fun statusBarPull(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> easeInOutCubic(((ms - SUCK_START) / SUCK_MS.toFloat() - 0.12f) / 0.88f)
        Phase.Wave -> 1f - easeOutCubic(((ms - WAVE_START) / WAVE_MS.toFloat()) * 2.2f)
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun easeOutCubic(x: Float): Float {
        val c = 1f - x.coerceIn(0f, 1f)
        return 1f - c * c * c
    }

    private fun easeOutQuart(x: Float): Float {
        val c = 1f - x.coerceIn(0f, 1f)
        return 1f - c * c * c * c
    }

    private fun easeInOutCubic(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return if (c < 0.5f) 4f * c * c * c else 1f - run { val k = -2f * c + 2f; k * k * k } / 2f
    }
}
