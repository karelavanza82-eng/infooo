package com.hoisly.launcher.controlcenter

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
 * What the tiles need to know to play their bouncy entrance: [pulse] changes every time the Control Center starts
 * opening, [page] is the page the person is on (0 = tiles, 1 = shortcuts, 2 = settings).
 */
@Stable
class TileBounceState(val pulse: () -> Int) {
    var page: Int by mutableIntStateOf(0)
}

val LocalTileBounce = staticCompositionLocalOf<TileBounceState?> { null }

/**
 * Bouncy entrance of one tile / shortcut. It replays when the Control Center opens and when its page becomes the
 * current one (swiping between pages). Each tile starts a little after the previous one ([order]) and springs past
 * its place a few times before it settles: scale and a small rise, all inside graphicsLayer, so nothing recomposes
 * per frame. With animations switched off in the system the tile is simply at rest.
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
        // Low damping = visible bounce: the value overshoots 1 and swings back several times.
        progress.animateTo(1f, spring(dampingRatio = BOUNCE_DAMPING, stiffness = BOUNCE_STIFFNESS, visibilityThreshold = 0.002f))
    }
    return this.graphicsLayer {
        val p = progress.value
        val rest = p.coerceIn(0f, 1f)
        val s = START_SCALE + (1f - START_SCALE) * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * RISE_DP * density
        alpha = (0.15f + 0.85f * (rest * 2.2f).coerceIn(0f, 1f))
    }
}

private const val STAGGER_MS = 26L
private const val MAX_DELAY_MS = 260L
private const val BOUNCE_DAMPING = 0.34f
private const val BOUNCE_STIFFNESS = 260f
private const val START_SCALE = 0.45f
private const val RISE_DP = 30f
