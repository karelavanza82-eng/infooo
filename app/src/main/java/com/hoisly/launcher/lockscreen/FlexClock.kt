package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.roundToInt

/** Sentinel "font resource" for the variable Roboto Flex clock (assets/fonts/RobotoFlex.ttf). */
internal const val FLEX_CLOCK_FONT = -7001

/**
 * Lock-screen clock from a VARIABLE font with a real width axis (Roboto Flex: wdth 25..151, wght 100..1000).
 * Pulling the clock taller does not scale glyphs non-uniformly: the box aspect picks a `wdth` value, the glyphs are
 * rendered by the font itself at that width, then scaled UNIFORMLY. Stems and bars keep the font's own thickness
 * (wght is fixed, never derived from the height), so the short and the tall state come from one rendering system.
 * Static fonts (SF UI Display Bold, SF Compressed) have no such axis, which is why they could not do this.
 */
internal object FlexClock {
    const val WDTH_MIN = 25f
    const val WDTH_MAX = 151f
    private const val STEP = 2f          // wdth quantisation: <= 64 cached typefaces
    private const val OPSZ = 144f        // display optical size: tight, crisp digits
    private val faces = HashMap<Int, Typeface>()
    private val outlines = HashMap<String, Pair<Path, RectF>>()

    /** -1..1 (editor slider) -> wght. 0 = 700, same value at every width. */
    fun wght(weight: Float): Int = (700f + weight.coerceIn(-1f, 1f) * 250f).roundToInt()

    @Synchronized
    private fun face(c: Context, wdth: Int, wght: Int): Typeface = faces.getOrPut(wdth * 10000 + wght) {
        runCatching {
            Typeface.Builder(c.applicationContext.assets, "fonts/RobotoFlex.ttf")
                .setFontVariationSettings("'wdth' $wdth, 'wght' $wght, 'opsz' $OPSZ, 'GRAD' 0, 'slnt' 0")
                .build()
        }.getOrNull() ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    /** Outline of [text] at 1000 px for the given width, with ink bounds. */
    @Synchronized
    fun outline(c: Context, text: String, wdth: Float, weight: Float): Pair<Path, RectF> {
        val q = ((wdth.coerceIn(WDTH_MIN, WDTH_MAX) / STEP).roundToInt() * STEP).roundToInt()
        val w = wght(weight)
        if (outlines.size > 400) outlines.clear() // time text changes every minute: keep the cache bounded
        return outlines.getOrPut("$text|$q|$w") {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face(c, q, w); textSize = 1000f }
            val path = Path()
            paint.getTextPath(text, 0, text.length, 0f, 0f, path)
            val b = RectF()
            @Suppress("DEPRECATION") path.computeBounds(b, true)
            path to b
        }
    }

    /** Width value whose ink aspect (w/h) is closest to [boxAspect]; ink aspect falls monotonically with wdth. */
    fun fit(c: Context, text: String, boxAspect: Float, weight: Float): Pair<Path, RectF> {
        var lo = WDTH_MIN; var hi = WDTH_MAX
        repeat(7) {
            val mid = (lo + hi) / 2f
            val b = outline(c, text, mid, weight).second
            if (b.width() / b.height() > boxAspect) hi = mid else lo = mid
        }
        return outline(c, text, (lo + hi) / 2f, weight)
    }

    /** Reference ink for sizing the default box (the width the clock has when it is not stretched). */
    fun referenceInk(c: Context, text: String, weight: Float): Pair<Float, Float> {
        val b = outline(c, text, 60f, weight).second
        return b.width() to b.height()
    }
}
