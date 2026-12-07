package com.hoisly.launcher.ui.performance


/**
 * Pure timing of the Performance mode switch-on effect, as a function of the milliseconds since it
 * started. Everything that takes part (the island, the home screen, the status bar) reads the same
 * clock ([PerformanceFx.elapsedMs]) and derives its own frame from here, so the three never drift apart.
 *
 *  1. Morph  - the island turns into the big rounded shape with the light along its bottom edge.
 *  2. Suck   - the top of the screen (status bar, widgets, first icon row) is pulled into the island with a white bloom.
 *  3. Wave   - the screen is thrown back out of the island as a water shockwave travelling down.
 */
object PerformanceTimeline {
    enum class Phase { Idle, Morph, Suck, Wave }

    const val MORPH_MS = 2600L
    const val SUCK_MS = 1500L
    const val WAVE_MS = 1800L
    const val TOTAL_MS = MORPH_MS + SUCK_MS + WAVE_MS

    /** The island reaches its big shape this quickly. */
    private const val BLOB_IN_MS = 480L

    /** The island shrinks back to its normal pill this long after the suck ended. */
    private const val BLOB_OUT_MS = 520L

    private const val GLOW_IN_MS = 420L
    private const val GLOW_OUT_MS = 380L

    private const val SUCK_START = MORPH_MS
    private const val WAVE_START = MORPH_MS + SUCK_MS
    private const val SHRINK_START = MORPH_MS + (SUCK_MS * 55L) / 100L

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
        val shrink = 1f - easeInOutCubic((ms - SHRINK_START) / BLOB_OUT_MS.toFloat())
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
     * How far the top of the screen is pulled into the island: 0 = untouched, 1 = a speck at the island.
     * Rises slowly at first (only haze and blur are visible) and then collapses fast at the end of the
     * suck, is held for an instant, and is released at once when the wave starts.
     */
    fun pull(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> {
            val u = ((ms - SUCK_START) / SUCK_MS.toFloat()).coerceIn(0f, 1f)
            u * u * u
        }
        Phase.Wave -> 1f - easeOutQuart((ms - WAVE_START) / WAVE_MS.toFloat())
    }

    /** Decay and throw of the impact. See [snap]: exactly one bounce, no second swing. */
    private const val SPRING_DECAY = 7f
    private const val SPRING_THROW = 5f

    /**
     * Signed displacement the home screen shader uses: +1 = fully sucked up, 0 = rest, a little below 0 = the
     * single bounce of the release. During the suck it is [pull]. During the wave it is a critically damped curve
     * with a kick, (1 - THROW * t) * e^(-DECAY * t): it starts at 1, passes rest ONCE (at t = 1 / THROW), dips about
     * 6% below it and then only creeps back up to 0, never crossing again. So the screen bounces one time, not more.
     * The last quarter is eased to exactly 0 so the settle ends softly.
     */
    fun snap(ms: Long): Float = when (phase(ms)) {
        Phase.Suck -> pull(ms)
        Phase.Wave -> {
            val t = ((ms - WAVE_START) / WAVE_MS.toFloat()).coerceIn(0f, 1f)
            val tail = 1f - smooth((t - 0.75f) / 0.25f)
            (1f - SPRING_THROW * t) * kotlin.math.exp(-SPRING_DECAY * t) * tail
        }
        else -> 0f
    }

    /** How far the big island shape has turned from a stadium into a full oval (0..1), used by overlay and shader alike. */
    fun oval(ms: Long): Float = 0.85f * blob(ms)

    /** Progress 0..1 of the water ring that travels down the screen while it comes back, or -1 outside the wave. */
    fun ring(ms: Long): Float =
        if (phase(ms) == Phase.Wave) {
            val u = (ms - WAVE_START) / WAVE_MS.toFloat()
            0.6f * easeOutQuad(u) + 0.4f * smooth(u)
        } else -1f

    /**
     * Strength of the blur and dimming of the pulled area. Unlike [pull] it grows from the very start of
     * the suck (the reference first goes hazy and only then collapses) and fades during the first part of the wave.
     */
    fun intensity(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> smooth((ms - SUCK_START) / SUCK_MS.toFloat())
        Phase.Wave -> 1f - smooth(((ms - WAVE_START) / WAVE_MS.toFloat()) * 1.8f)
    }

    /**
     * The white bloom around the island: it swells while the area is sucked in, peaks (a flash) when the
     * screen is a speck and is gone again shortly after the wave has started.
     */
    fun flash(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> {
            val u = ((ms - SUCK_START) / SUCK_MS.toFloat()).coerceIn(0f, 1f)
            smooth(u * 1.1f) * 0.55f + u * u * u * 0.45f
        }
        Phase.Wave -> {
            val k = 1f - ((ms - WAVE_START) / WAVE_MS.toFloat()) / 0.42f
            val c = k.coerceIn(0f, 1f)
            c * c
        }
    }

    /** Strength of the liquid-glass lens under the big island shape: it exists as long as the shape does. */
    fun lens(ms: Long): Float = blob(ms)

    /**
     * The status bar leaves with the sucked area (a little ahead of it) and, like in the reference, is the
     * last thing to reappear: it comes back only after the wave has passed the top of the screen.
     */
    fun statusBarPull(ms: Long): Float = when (phase(ms)) {
        Phase.Idle, Phase.Morph -> 0f
        Phase.Suck -> smooth(((ms - SUCK_START) / SUCK_MS.toFloat()) * 1.25f)
        Phase.Wave -> 1f - smooth((((ms - WAVE_START) / WAVE_MS.toFloat()) - 0.25f) / 0.6f)
    }

    /** The big island is this much wider than the resting pill, and this much as tall as it is wide (nearly a circle). */
    const val BLOB_WIDTH_GAIN = 0.30f
    const val BLOB_HEIGHT_PER_WIDTH = 0.82f

    /**
     * Where, as a share of the big island's height, the black ends and the glass begins: the rainbow flare
     * sits on this line. The island overlay (black / flare / rim) and the home screen shader (the lens that
     * magnifies what is behind the glass) both use it.
     */
    const val GLASS_LINE = 0.60f

    /**
     * Bounds of the big island shape for a resting pill (px) and a shape progress [k] (0..1), written to
     * [out] as left, top, right, bottom, corner radius. The corner radius is always half the height: a pill
     * at rest, a fully rounded egg at the end. The island overlay draws it and the home screen shader builds
     * its glass lens inside exactly the same box, so the two always agree.
     */
    fun blobBox(restL: Float, restT: Float, restR: Float, restB: Float, k: Float, out: FloatArray) {
        val w0 = restR - restL
        val h0 = restB - restT
        val w = w0 * (1f + BLOB_WIDTH_GAIN * k)
        val hFull = w0 * (1f + BLOB_WIDTH_GAIN) * BLOB_HEIGHT_PER_WIDTH
        val h = h0 + (hFull - h0).coerceAtLeast(0f) * k
        val cx = (restL + restR) / 2f
        out[0] = cx - w / 2f
        out[1] = restT
        out[2] = cx + w / 2f
        out[3] = restT + h
        out[4] = h / 2f
    }

    private fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun easeOutCubic(x: Float): Float {
        val c = 1f - x.coerceIn(0f, 1f)
        return 1f - c * c * c
    }

    private fun easeOutQuad(x: Float): Float {
        val c = 1f - x.coerceIn(0f, 1f)
        return 1f - c * c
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
