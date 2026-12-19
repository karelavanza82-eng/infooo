package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R

/**
 * Minimal always-on surface. It reuses the exact top/date/clock spacing and clock sizing
 * from the normal iOS-glass lock screen, while omitting the lock glyph and all other UI.
 */
@Composable
internal fun AodClockOnly(
    clockText: String,
    dateText: String,
    prefs: LockScreenPreferences,
    screenHeight: Dp,
    topClearance: Dp,
) {
    val clockFont = when (prefs.clockFont) {
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        "antonio" -> R.font.lock_antonio
        "bebas" -> R.font.lock_bebas
        else -> R.font.lock_sf_ui // same iOS clock font as the lock screen
    }
    val dateFont = when (prefs.clockFont) {
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        "antonio", "bebas" -> R.font.lock_sf_ui
        else -> R.font.hoisly_lock_date
    }
    val clockHeight = if (prefs.clockStyle == "minimal") 124.dp
        else screenHeight * DEFAULT_CLOCK_HEIGHT_FRACTION

    Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Same start position as LockScreenRoot. Keep the lock-glyph's 22dp + 6dp
            // slot empty so removing the glyph never pulls the date/clock upward.
            Spacer(Modifier.height(8.dp + topClearance + prefs.clockOffsetY.dp))
            Spacer(Modifier.height(28.dp))
            LockDate(dateText, fontRes = dateFont)
            Spacer(Modifier.height(4.dp))
            if (prefs.clockStyle == "minimal") {
                GlassClock(
                    text = clockText,
                    brightness = 1f,
                    modifier = Modifier.fillMaxWidth().height(124.dp).padding(vertical = 8.dp),
                    fontRes = clockFont,
                    tint = Color.White,
                    aod = true,
                    weight = prefs.clockWeight,
                )
            } else {
                GlassClock(
                    text = clockText,
                    brightness = 1f,
                    modifier = Modifier.fillMaxWidth(DEFAULT_CLOCK_WIDTH_FRACTION).height(clockHeight),
                    fontRes = clockFont,
                    tint = Color.White,
                    aod = true,
                    weight = prefs.clockWeight,
                )
            }
        }
    }
}
