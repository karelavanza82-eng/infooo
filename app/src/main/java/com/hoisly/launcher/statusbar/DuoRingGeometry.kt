package com.hoisly.launcher.statusbar

/**
 * Pure geometry of the iOS Duo ring (no Android types, so it can be unit tested).
 *
 * The battery arc runs clockwise from [START] (lower left) over the top to the lower right. At the top it is
 * interrupted by a gap that holds the bolt / plug / percentage. All fill math happens in "arc space" `u`
 * (degrees of arc that are really drawn), so a fill of 50% covers exactly half of the visible arc, gap excluded.
 */
object DuoRingGeometry {
    const val START = 155f
    const val SWEEP = 232f
    /** Direction of the top of the ring (y points down). */
    const val TOP = 270f
    /** Width of the opening at the top, in degrees. Holds the bolt, the plug or two digits. */
    const val TOP_GAP = 56f

    /** Cellular dots / headset battery arc live on the bottom of the ring. */
    const val BOTTOM = 90f
    const val HEADSET_SWEEP = 76f

    /** Visible arc length for the given gap width. */
    fun total(gap: Float): Float = SWEEP - gap

    /** Arc-space length of the left half (everything before the gap). */
    fun leftLength(gap: Float): Float = (TOP - START) - gap / 2f

    /** Ring angle (degrees, 0 = right, clockwise) of arc-space position [u]. */
    fun angleAt(u: Float, gap: Float): Float =
        if (u < leftLength(gap)) START + u else START + u + gap

    /** Arc-space length filled by [percent], never shorter than [minSweep] so a nearly empty battery stays visible. */
    fun fillLength(percent: Float, gap: Float, minSweep: Float): Float {
        val p = percent.coerceIn(0f, 100f) / 100f
        return maxOf(minSweep, total(gap) * p).coerceAtMost(total(gap))
    }

    /** Start angle and sweep of the part of the headset arc that is filled (it fills from the left end). */
    fun headsetFill(percent: Float, openT: Float): Pair<Float, Float> {
        val sweep = HEADSET_SWEEP * openT.coerceIn(0f, 1f)
        val left = BOTTOM + sweep / 2f                       // the left end has the larger angle
        val fill = sweep * percent.coerceIn(0f, 100f) / 100f
        return (left - fill) to fill
    }
}
