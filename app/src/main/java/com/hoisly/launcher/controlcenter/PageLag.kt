package com.hoisly.launcher.controlcenter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

internal val LocalPageLag = compositionLocalOf<MantulState?> { null }
/** Live pager position (the real, un-lagged one), read in layer blocks. */
internal val LocalPagePos = compositionLocalOf<(() -> Float)?> { null }
/** Index of the page whose content is being composed. */
internal val LocalCcPage = compositionLocalOf { 0 }

/**
 * Gerak mantul untuk SATU tile. [y] dan [h] adalah posisi dan tinggi desainnya, supaya jarak antar tile ikut melar.
 * Tanpa [LocalPageLag] (miniatur pemilih layout) tidak melakukan apa-apa.
 */
@Composable
internal fun Modifier.ccPageLag(y: Float, h: Float): Modifier {
    val state = LocalPageLag.current ?: return this
    val pos = LocalPagePos.current ?: return this
    val page = LocalCcPage.current
    val unit = LocalUnit.current
    val halaman = LocalConfiguration.current.screenHeightDp
    return graphicsLayer {
        val ad = abs(page - pos())
        val dariTengah = ((y + h / 2f) * unit - halaman / 2f).dp.toPx()
        mantul(state, page, dariTengah, 1f - 0.05f * min(1f, ad))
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
