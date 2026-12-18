package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R

/** Width / height of the phone-shaped card the presets are previewed on (the lock screen was tuned on 390 x 844). */
internal const val PRESET_THUMB_ASPECT = 390f / 844f

/**
 * A miniature of a whole lock-screen preset on the user's wallpaper: date, clock, widgets, logos, the two round buttons and
 * the home bar, laid out with the same fractions the real lock screen uses. The clock shows the real time.
 */
@Composable
internal fun LockPresetThumb(
    preset: LockPreset,
    wallpaper: ImageBitmap?,
    clock: ClockParts,
    dateText: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(26.dp)).background(Color(0xFF1C1C1E))) {
        val w = maxWidth
        val h = maxHeight
        if (wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.16f), 0.3f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f))))
        Text(
            dateText, color = Color.White.copy(alpha = 0.74f), maxLines = 1,
            style = TextStyle(fontSize = with(LocalDensity.current) { (w * 0.05f).toSp() }, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.062f),
        )
        if (preset == LockPreset.HOISLY_2) StackedThumb(clock, w, h) else HorizontalThumb(clock, w, h)
        // Flashlight and camera, then the home bar: the same in both presets.
        listOf(0.095f to R.drawable.lock_ic_flashlight, 0.905f to R.drawable.lock_ic_camera).forEach { (x, icon) ->
            Box(
                Modifier.offset(x = w * x - w * 0.065f, y = h * 0.943f - w * 0.065f).size(w * 0.13f)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) { Image(painterResource(icon), null, Modifier.size(w * 0.18f)) }
        }
        Box(
            Modifier.align(Alignment.BottomCenter).offset(y = -(h * 0.012f)).size(w * 0.3f, h * 0.006f)
                .clip(CircleShape).background(Color.White),
        )
    }
}

/** Hoisly 1: "02:27" across the screen, a notification, the battery widget and the two logos at the bottom. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HorizontalThumb(clock: ClockParts, w: Dp, h: Dp) {
    GlassClock(
        clock.text, 0.35f,
        Modifier.align(Alignment.TopCenter).offset(y = h * 0.105f).size(w * 0.94f, h * 0.37f).alpha(0.85f),
        stretch = true, aod = true,
    )
    Box(
        Modifier.offset(x = w * 0.04f, y = h * 0.727f).size(w * 0.92f, h * 0.082f)
            .clip(RoundedCornerShape(w * 0.07f)).background(Color.White.copy(alpha = 0.3f)),
    ) {
        Box(Modifier.align(Alignment.CenterStart).offset(x = w * 0.045f).size(w * 0.1f).clip(RoundedCornerShape(w * 0.025f)).background(Color(0xFFE1306C)))
        Box(Modifier.align(Alignment.CenterStart).offset(x = w * 0.19f, y = -(h * 0.013f)).size(w * 0.3f, h * 0.007f).clip(CircleShape).background(Color.White))
        Box(Modifier.align(Alignment.CenterStart).offset(x = w * 0.19f, y = h * 0.009f).size(w * 0.5f, h * 0.006f).clip(CircleShape).background(Color.White.copy(alpha = 0.8f)))
    }
    Box(Modifier.offset(x = w * 0.06f, y = h * 0.862f).size(w * 0.28f, h * 0.007f).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
    Box(Modifier.offset(x = w * 0.06f, y = h * 0.862f).size(w * 0.18f, h * 0.007f).clip(CircleShape).background(Color(0xFF4CD964)))
    Logos(w, h, 0.72f, 0.89f, 0.872f)
}

/** Hoisly 2: "02" over "27" on the left, logos in their circles, the battery box, no notification. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StackedThumb(clock: ClockParts, w: Dp, h: Dp) {
    val font = R.font.hoisly_lock_clock
    val hoursInk = rememberClockInk(clock.hours, font, 0f)
    val minutesInk = rememberClockInk(clock.minutes, font, 0f)
    val referenceInk = rememberClockInk("08", font, 0f)
    val blockWidth = w * Hoisly2Layout.CLOCK_WIDTH
    HoislyVerticalClock(
        clock.hours, clock.minutes, hoursInk, minutesInk, referenceInk,
        blockWidth = blockWidth, blockHeight = h * (0.87f - 0.105f),
        brightness = 0.35f, fontRes = font, tint = Color.White, weight = 0f, silver = false, aod = true,
        modifier = Modifier.offset(x = w * Hoisly2Layout.CLOCK_CENTER_X - blockWidth / 2f, y = h * 0.105f).alpha(0.85f),
    )
    Logos(w, h, Hoisly2Layout.LOGO_LEFT_X, Hoisly2Layout.LOGO_RIGHT_X, Hoisly2Layout.LOGO_CENTER_Y)
    val barTop = h * (Hoisly2Layout.WIDGET_TOP + Hoisly2Layout.WIDGET_HEIGHT / 2f)
    Box(Modifier.offset(x = w * Hoisly2Layout.WIDGET_LEFT, y = barTop).size(w * 0.28f, h * 0.007f).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
    Box(Modifier.offset(x = w * Hoisly2Layout.WIDGET_LEFT, y = barTop).size(w * 0.18f, h * 0.007f).clip(CircleShape).background(Color(0xFF4CD964)))
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Logos(w: Dp, h: Dp, leftX: Float, rightX: Float, centerY: Float) {
    listOf(leftX to R.drawable.lock_ic_spotify, rightX to R.drawable.lock_ic_tiktok).forEach { (x, logo) ->
        Image(painterResource(logo), null, Modifier.offset(x = w * x - w * 0.045f, y = h * centerY - w * 0.045f).size(w * 0.09f), contentScale = ContentScale.Fit)
    }
}
