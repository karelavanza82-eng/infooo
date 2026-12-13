package com.hoisly.launcher.ui.widgets

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hoisly.launcher.panels.control.NowPlaying
import kotlinx.coroutines.delay

/** Play / pause as the user expects it: what they just pressed shows at once, the player's own answer replaces it later. */
@Composable
internal fun rememberEffectivePlaying(playing: NowPlaying?): Boolean {
    val expected by MediaWidgetBridge.expectPlaying.collectAsState()
    val e = expected
    return if (e != null && SystemClock.uptimeMillis() - e.second < 1500L) e.first else playing?.playing == true
}
