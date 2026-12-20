package com.hoisly.launcher.ui.home

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/*
 * Layers of the unlock animation that live on Home (see UnlockMotion). There is no wallpaper blur / zoom copy any more:
 * it was rebuilt on a worker right when the animation started and popped in over the sharp lock picture (a visible hitch
 * after the PIN). The wallpaper now simply stays as it is while the icons spring in.
 */

/**
 * While the unlock animation plays, every pager page that is NOT the visible one is fully transparent, so
 * a neighbouring page can never show up on the main screen during the zoom (it is only kept composed for
 * swiping). Read in the layer block, so it costs no recomposition.
 */
internal fun Modifier.hideSidePageWhileUnlocking(active: State<Boolean>, isCurrent: Boolean): Modifier =
    graphicsLayer { if (active.value && !isCurrent) alpha = 0f }
