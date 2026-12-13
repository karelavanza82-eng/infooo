package com.hoisly.launcher.controlcenter

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay

/**
 * What the tiles need to know to play their entrance: [pulse] changes every time the Control Center starts
 * opening, [page] is the page the person is on (0 = tiles, 1 = shortcuts, 2 = settings).
 */
@Stable
class TileBounceState(val pulse: () -> Int) {
    var page: Int by mutableIntStateOf(0)
}

val LocalTileBounce = staticCompositionLocalOf<TileBounceState?> { null }

/**
 * Entrance of one tile / shortcut: a plain, short fade-in (no scale, no bounce). It replays when the Control Center
 * opens and when its page becomes the current one. Only alpha is animated inside graphicsLayer, so nothing recomposes
 * per frame. With animations switched off in the system the tile is simply there.
 */
@Composable
fun Modifier.tileBounce(order: Int, pageId: Int = 0): Modifier {
    val state = LocalTileBounce.current ?: return this
    val progress = remember { Animatable(1f) }
    val pulse = state.pulse()
    val onThisPage = state.page == pageId
    LaunchedEffect(pulse, onThisPage) {
        if (!onThisPage) return@LaunchedEffect
        if (!ValueAnimator.areAnimatorsEnabled()) { progress.snapTo(1f); return@LaunchedEffect }
        progress.snapTo(0f)
        delay((order * STAGGER_MS).coerceAtMost(MAX_DELAY_MS))
        progress.animateTo(1f, tween(FADE_MS, easing = LinearOutSlowInEasing))
    }
    return this.graphicsLayer { alpha = progress.value }
}

private const val STAGGER_MS = 12L
private const val MAX_DELAY_MS = 120L
private const val FADE_MS = 220
