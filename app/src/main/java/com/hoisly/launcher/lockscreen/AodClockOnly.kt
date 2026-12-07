package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R

/**
 * Minimal AOD surface. It deliberately does not compose wallpaper, date, lock glyph,
 * widgets, notifications, music, shortcuts, or bottom controls.
 */
@Composable
internal fun AodClockOnly(
    clockText: String,
    prefs: LockScreenPreferences,
    screenHeight: Dp,
    topClearance: Dp,
) {
    val font = when (prefs.clockFont) {
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        else -> R.font.hoisly_lock_clock
    }
    val clockHeight = if (prefs.clockStyle == "minimal") 124.dp
        else screenHeight * prefs.clockHeightFraction
    Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp + topClearance + prefs.clockOffsetY.dp))
            GlassClock(
                text = clockText,
                brightness = 1f,
                modifier = Modifier.fillMaxWidth(
                    if (prefs.clockStyle == "minimal") 1f else prefs.clockWidthFraction,
                ).height(clockHeight),
                fontRes = font,
                tint = Color.White,
                aod = true,
            )
        }
    }
}
