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

/**
 * Right side of Hoisly 2: the two app logos in their circles and the device battery widget in its box. Reports where
 * they are so the lock-screen editor can frame them.
 */
@Composable
internal fun Hoisly2SideWidgets(
    screenWidth: Dp,
    screenHeight: Dp,
    batteryLevel: Int,
    charging: Boolean,
    showBattery: Boolean,
    widgetKind: String,
    shortcutApp1: String,
    shortcutApp2: String,
    onOpenApp: (List<String>) -> Unit,
    onWidgetsBounds: (Rect) -> Unit,
    onShortcutsBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(showBattery) { if (!showBattery) onWidgetsBounds(Rect.Zero) }
    Box(modifier.fillMaxSize()) {
        val slot = Hoisly2Layout.LOGO_SLOT
        val spacing = (screenWidth * (Hoisly2Layout.LOGO_RIGHT_X - Hoisly2Layout.LOGO_LEFT_X) - slot).coerceAtLeast(4.dp)
        val rowWidth = slot * 2f + spacing
        val centerX = screenWidth * ((Hoisly2Layout.LOGO_LEFT_X + Hoisly2Layout.LOGO_RIGHT_X) / 2f)
        LockAppShortcuts(
            onOpenApp,
            modifier = Modifier
                .offset(x = centerX - rowWidth / 2f, y = screenHeight * Hoisly2Layout.LOGO_CENTER_Y - slot / 2f)
                .onGloballyPositioned { onShortcutsBounds(it.boundsInRoot()) },
            app1 = shortcutApp1, app2 = shortcutApp2, gap = spacing,
        )
        if (showBattery) {
            Box(
                Modifier
                    .offset(x = screenWidth * Hoisly2Layout.WIDGET_LEFT, y = screenHeight * Hoisly2Layout.WIDGET_TOP)
                    .size(screenWidth * Hoisly2Layout.WIDGET_WIDTH, screenHeight * Hoisly2Layout.WIDGET_HEIGHT),
                contentAlignment = Alignment.CenterStart,
            ) {
                val tracker = Modifier.onGloballyPositioned { onWidgetsBounds(it.boundsInRoot()) }
                if (widgetKind == "info") LockBatteryStrip(batteryLevel, charging, tracker)
                else LockRingWidget(widgetKind, batteryLevel, charging, tracker)
            }
        }
    }
}
