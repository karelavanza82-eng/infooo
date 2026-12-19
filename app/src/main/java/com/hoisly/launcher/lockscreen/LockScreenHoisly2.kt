package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hoisly 2: the clock is stacked (hours above minutes, "02" over "27") in the left half of the screen, there are no
 * notifications, and the Spotify / TikTok logos and the device battery widget sit on the right.
 *
 * Every position is a fraction of the screen, measured from the reference sketch. The clock can still be resized,
 * thickened and moved in the lock-screen editor like the horizontal one.
 */
internal object Hoisly2Layout {
    /** Left and right edge of the clock block, as a fraction of the screen width. */
    const val CLOCK_LEFT = 0.20f
    const val CLOCK_RIGHT = 0.50f
    const val CLOCK_WIDTH = CLOCK_RIGHT - CLOCK_LEFT
    const val CLOCK_CENTER_X = (CLOCK_LEFT + CLOCK_RIGHT) / 2f

    /** Space between the hour line and the minute line, as a fraction of the clock block's height. */
    const val LINE_GAP = 0.04f

    /** Height of the clock slot (fraction of the screen) used until the real slot has been measured. */
    const val SLOT_FALLBACK = 0.74f

    /** Centres of the two logo circles (Spotify left, TikTok right). */
    const val LOGO_CENTER_Y = 0.285f
    const val LOGO_LEFT_X = 0.72f
    const val LOGO_RIGHT_X = 0.89f

    /** The box for the device battery widget. */
    const val WIDGET_LEFT = 0.615f
    const val WIDGET_TOP = 0.35f
    const val WIDGET_WIDTH = 0.305f
    const val WIDGET_HEIGHT = 0.105f

    /** The slot widgets (a text widget on top, two round ones below): left edge, top (fraction of the screen height, from the clock slot) and width. */
    const val SLOTS_LEFT = 0.60f
    const val SLOTS_TOP_OFFSET = 0.10f
    const val SLOTS_WIDTH = 0.37f

    /** Touch size of one logo (see [LockAppLogo]). */
    val LOGO_SLOT = 52.dp
}

/**
 * The stacked clock: [hours] over [minutes], both in the same glass renderer as the horizontal clock. A line is as wide as
 * its digits are compared with the reference ("08"), so a "11" does not get fat when the block is stretched.
 */
@Composable
internal fun HoislyVerticalClock(
    hours: String,
    minutes: String,
    hoursInk: Pair<Float, Float>,
    minutesInk: Pair<Float, Float>,
    referenceInk: Pair<Float, Float>,
    blockWidth: Dp,
    blockHeight: Dp,
    brightness: Float,
    fontRes: Int,
    tint: Color,
    weight: Float,
    silver: Boolean,
    modifier: Modifier = Modifier,
    aod: Boolean = false,
) {
    val gap = blockHeight * Hoisly2Layout.LINE_GAP
    val lineHeight = (blockHeight - gap) / 2f
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        listOf(hours to hoursInk, minutes to minutesInk).forEachIndexed { index, (text, ink) ->
            if (index == 1) Spacer(Modifier.height(gap))
            val ratio = if (referenceInk.first > 0f) (ink.first / referenceInk.first).coerceIn(0.3f, 1.12f) else 1f
            GlassClock(
                text, brightness,
                Modifier.size(blockWidth * ratio, lineHeight),
                fontRes = fontRes, tint = tint, weight = weight, stretch = true, silver = silver, klck = true, aod = aod,
            )
        }
    }
}
