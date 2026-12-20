package com.hoisly.launcher.controlcenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Per-row lag of the vertical pager (VerticalControlPager.ticker): every tile follows the page position with its own
 * time constant tau = 0.010 + rank * rowLag, so the rows of a page do not move as one block but one after the other
 * (the rows in the direction of travel lead, the others trail). One filter per row bucket is shared by all tiles at that
 * height, so the cost is 2 x [BUCKETS] floats per frame, not one animation per tile.
 */
internal class PageLagState {
    companion object { const val BUCKETS = 8 }

    /** Bumped every step; tiles read it inside graphicsLayer so only their layer redraws. */
    val tick = mutableLongStateOf(0L)
    /** Distance of one page in px (0.9 x panel height). Set by the panel. */
    @Volatile var travelPx = 1f
    /** Max extra delay between the first and the last row, seconds (user's `rowLag`). */
    var rowLag = 0f

    private val fa = FloatArray(BUCKETS)   // filter of a tile whose page is AHEAD of the position (arriving)
    private val fb = FloatArray(BUCKETS)   // filter of a tile whose page is BEHIND (leaving)
    private var dir = 1
    private var lastPos = 0f
    private var lastNanos = 0L

    fun snap(pos: Float) {
        fa.fill(pos); fb.fill(pos); lastPos = pos; lastNanos = 0L
        tick.longValue++
    }

    /** One frame. Returns true while any row is still catching up with [pos]. [scale] is the animation scale (80 % = 1x). */
    fun step(pos: Float, nowNanos: Long, scale: Float): Boolean {
        // HOISLY-CC-BETA5-BLOCK-PAGER: iOS 26 beta 5 moves a page as ONE block (no row-by-row stagger, which is what
        // made rows overlap / tear in the video). With rowLag = 0 every row follows the real position exactly.
        if (rowLag <= 0f) {
            fa.fill(pos); fb.fill(pos); lastPos = pos; lastNanos = 0L
            tick.longValue++
            return false
        }
        val dt = if (lastNanos == 0L) 1f / 60f else min(0.05f, (nowNanos - lastNanos) / 1e9f)
        lastNanos = nowNanos
        val s = dt * scale
        if (pos != lastPos) { dir = if (pos > lastPos) 1 else -1; lastPos = pos }
        var diff = 0f
        for (i in 0 until BUCKETS) {
            val rowN = i / (BUCKETS - 1f)
            val rankA = if (dir > 0) rowN else 1f - rowN
            val rankB = 1f - rankA
            fa[i] += (pos - fa[i]) * (1f - exp(-s / (0.010f + rankA * rowLag)))
            fb[i] += (pos - fb[i]) * (1f - exp(-s / (0.010f + rankB * rowLag)))
            diff = max(diff, max(abs(pos - fa[i]), abs(pos - fb[i])))
        }
        tick.longValue++
        if (diff <= 0.0005f) { fa.fill(pos); fb.fill(pos); lastNanos = 0L; return false }
        return true
    }

    /** The lagged position a tile of [page] at design height [y] follows. */
    fun valueFor(page: Int, pos: Float, y: Float): Float {
        val rowN = (y / CcPresets.DESIGN_HEIGHT).coerceIn(0f, 1f)
        val i = (rowN * (BUCKETS - 1)).toInt().coerceIn(0, BUCKETS - 1)
        val ahead = (page - pos) * dir > 0f
        return if (ahead) fa[i] else fb[i]
    }

    /** Smallest / largest lagged position of any row: pages inside this span must stay composed while rows catch up. */
    fun minPos(pos: Float): Float { var m = pos; for (i in 0 until BUCKETS) m = min(m, min(fa[i], fb[i])); return m }
    fun maxPos(pos: Float): Float { var m = pos; for (i in 0 until BUCKETS) m = max(m, max(fa[i], fb[i])); return m }
}

internal val LocalPageLag = compositionLocalOf<PageLagState?> { null }
/** Live pager position (the real, un-lagged one), read in layer blocks. */
internal val LocalPagePos = compositionLocalOf<(() -> Float)?> { null }
/** Index of the page whose content is being composed. */
internal val LocalCcPage = compositionLocalOf { 0 }

/**
 * Applies the vertical-pager motion to ONE tile with the lag of its row: slide (0.9 x height per page), 5 % shrink and a
 * fade that is gone one page away. Without a [LocalPageLag] (layout picker miniatures) it does nothing.
 */
@Composable
internal fun Modifier.ccPageLag(y: Float): Modifier {
    val lag = LocalPageLag.current ?: return this
    val pos = LocalPagePos.current ?: return this
    val page = LocalCcPage.current
    return graphicsLayer {
        lag.tick.longValue
        // Block motion: the un-lagged position, identical for every tile of the page.
        val d = page - pos()
        val ad = abs(d)
        translationY = d * lag.travelPx
        val sc = 1f - 0.05f * min(1f, ad)
        scaleX = sc
        scaleY = sc
        alpha = ccPageAlpha(ad)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/**
 * Opacity of a page [ad] pages away from the pager position. Old curve (1.15 - 1.15 x ad) left BOTH neighbours at ~57 % halfway, so the
 * two pages were drawn on top of each other (ghost, text colliding with the status row). Now the page that leaves is nearly gone before
 * the next one is clearly there (smoothstep over 0.7 of a page), so only a faint, short overlap remains.
 */
internal fun ccPageAlpha(ad: Float): Float {
    val t = (ad / 0.70f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}

private val entranceBlurCache = arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(33)

/** Single blur of the whole main page while the Control Center opens (radius in 0.5 dp steps, effects cached: no allocation per frame). */
internal fun androidx.compose.ui.graphics.GraphicsLayerScope.ccEntranceBlur(entrance: Float, density: Float) {
    if (android.os.Build.VERSION.SDK_INT < 31 || entrance >= 0.55f) return
    val local = (entrance / 0.55f).coerceIn(0f, 1f)
    val step = ((1f - local) * (1f - local) * 16f).toInt().coerceIn(0, 32)   // 0..16 dp in 0.5 dp steps
    if (step <= 0) return
    val cached = entranceBlurCache[step] ?: androidx.compose.ui.graphics.BlurEffect(
        step * 0.5f * density, step * 0.5f * density, androidx.compose.ui.graphics.TileMode.Decal,
    ).also { entranceBlurCache[step] = it }
    renderEffect = cached
}
