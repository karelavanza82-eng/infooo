package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.layout.size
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
    /** Tanggal + jam dalam satu baris (mode "jam kecil"), atau null kalau jam besar. */
    compactText: String? = null,
    compactTop: Dp = 0.dp,
) {
    if (compactText != null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(compactTop))
                LockDate(compactText)
            }
        }
        return
    }
    val clockFont = when (prefs.clockFont) {
        "custom" -> CustomClockFont.res
        "tall" -> R.font.hoisly_lock_tall
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        "antonio" -> R.font.lock_antonio
        "bebas" -> R.font.lock_bebas
        else -> R.font.hoisly_lock_clock
    }
    // v139: the date is plain text, so it always uses the Hoisly TANN font (only the clock digits follow the chosen clock face).
    val dateFont = R.font.ios_bold_tann
    val clockHeight = if (prefs.clockStyle == "minimal") 124.dp
        else screenHeight * DEFAULT_CLOCK_HEIGHT_FRACTION

    val context = androidx.compose.ui.platform.LocalContext.current
    val real = LockClockGeometry.load(context)
    if (real != null) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        with(d) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
                if (prefs.showDate) Box(Modifier.height((real.top.toDp() - 4.dp).coerceAtLeast(0.dp)), contentAlignment = Alignment.BottomCenter) {
                    LockDate(dateText, fontRes = dateFont)
                }
                GlassClock(
                    text = clockText, brightness = 1f,
                    modifier = Modifier.padding(top = real.top.toDp()).size(real.width.toDp(), real.height.toDp()),
                    fontRes = clockFont, tint = Color.White, aod = true, weight = prefs.clockWeight, stretch = true, klck = true,
                )
            }
        }
        return
    }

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
