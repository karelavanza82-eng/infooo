package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_DATE_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors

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
    prefs: LockScreenPreferences = LockScreenPreferences(),
    subject: ImageBitmap? = null,
) {
    // The settings of THIS preset (each preset keeps its own clock size / thickness / position), live from the editor.
    val p = remember(prefs, preset) { prefs.withPreset(preset.id) }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(26.dp)).background(Color(0xFF1C1C1E))) {
        val w = maxWidth
        val h = maxHeight
        if (wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.16f), 0.3f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f))))
        val k = w / 390f
        val dateY = if (preset == LockPreset.HOISLY_2 && p.clockGapDp >= 0f) k * p.clockGapDp
        else if (preset == LockPreset.HOISLY_2) h * 0.062f + k * p.clockOffsetY else h * 0.062f
        if (p.showDate && preset != LockPreset.HOISLY_3) Text(
            dateText, color = Color.White.copy(alpha = 0.74f), maxLines = 1,
            style = TextStyle(fontSize = with(LocalDensity.current) { (w * 0.05f).toSp() }, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().offset(y = dateY),
        )
        when (preset) {
            LockPreset.HOISLY_2 -> StackedThumb(clock, w, h, p, dateY, subject)
            LockPreset.HOISLY_3 -> Hoisly3Thumb(clock, w, h, p, subject)
            else -> HorizontalThumb(clock, w, h)
        }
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
    HorizontalExtras(w, h)
}

/** Notification, battery widget and the two logos of Hoisly 1 (Hoisly 3 has the same ones). */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HorizontalExtras(w: Dp, h: Dp) {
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

/**
 * Hoisly 2: "02" over "27" on the left. Same geometry as the real lock screen: the clock's size, thickness, look, colour and
 * position come from the user's own settings, and the depth effect puts the subject of the wallpaper in front of the digits.
 * (The side widgets of this preset were removed, so there are no logos and no battery box here.)
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StackedThumb(
    clock: ClockParts, w: Dp, h: Dp, p: LockScreenPreferences, dateY: Dp, subject: ImageBitmap?,
) {
    val font = when (p.clockFont) {
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        "antonio" -> R.font.lock_antonio
        "bebas" -> R.font.lock_bebas
        else -> R.font.hoisly_lock_clock
    }
    val hoursInk = rememberClockInk(clock.hours, font, p.clockWeight)
    val minutesInk = rememberClockInk(clock.minutes, font, p.clockWeight)
    val referenceInk = rememberClockInk("08", font, p.clockWeight)
    val k = w / 390f
    // The slot below the date, down to the bottom controls: the box the stretch is applied to.
    val slotTop = dateY + k * 28f
    val slotHeight = (h * 0.87f - slotTop).coerceAtLeast(h * 0.3f)
    val blockWidth = (w * Hoisly2Layout.CLOCK_WIDTH * p.clockStretchX).coerceIn(1.dp, w)
    val blockHeight = (slotHeight * p.clockStretchY).coerceIn(1.dp, h * 0.92f)
    val tint = WidgetColors.text(LOCK_CLOCK_COLOR_ID) ?: lockClockTint(p.clockTint)
    HoislyVerticalClock(
        clock.hours, clock.minutes, hoursInk, minutesInk, referenceInk,
        blockWidth = blockWidth, blockHeight = blockHeight,
        brightness = p.clockBrightness, fontRes = font, tint = tint, weight = p.clockWeight, silver = p.clockLook == "silver",
        modifier = Modifier.offset(x = w * Hoisly2Layout.CLOCK_CENTER_X - blockWidth / 2f, y = slotTop),
    )
    // Depth effect: the cut-out subject is drawn over the digits, so they pass behind it like on the real screen.
    if (p.clockDepth && subject != null) {
        Image(subject, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Logos(w: Dp, h: Dp, leftX: Float, rightX: Float, centerY: Float) {
    listOf(leftX to R.drawable.lock_ic_spotify, rightX to R.drawable.lock_ic_tiktok).forEach { (x, logo) ->
        Image(painterResource(logo), null, Modifier.offset(x = w * x - w * 0.045f, y = h * centerY - w * 0.045f).size(w * 0.09f), contentScale = ContentScale.Fit)
    }
}

/**
 * Hoisly 3: red date, red SF bold clock and the widget row under it, then the same notification, battery widget and logos as
 * Hoisly 1. The widget row is the real one, scaled down to the card.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Hoisly3Thumb(
    clock: ClockParts, w: Dp, h: Dp, p: LockScreenPreferences, subject: ImageBitmap?,
) {
    val k = w / 390f
    val widget by Hoisly3WidgetPrefs.state.collectAsState()
    val dateText = remember { java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.getDefault()).format(java.util.Date()) }
    val red = WidgetColors.text(LOCK_H3_CLOCK_COLOR_ID) ?: Hoisly3Layout.SILVER
    val dateY = h * 0.062f
    val clockTop = dateY + k * 40f
    val clockW = w * Hoisly3Layout.CLOCK_WIDTH * p.clockStretchX
    val clockH = w * Hoisly3Layout.CLOCK_WIDTH * Hoisly3Layout.CLOCK_ASPECT * p.clockStretchY
    if (p.showDate) Text(
        dateText, color = WidgetColors.text(LOCK_H3_DATE_COLOR_ID) ?: Hoisly3Layout.SILVER, maxLines = 1,
        style = TextStyle(fontFamily = Hoisly3Font, fontWeight = FontWeight.Bold, fontSize = with(LocalDensity.current) { (w * 0.054f).toSp() }, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth().offset(y = dateY),
    )
    GlassClock(
        clock.text, 0.35f,
        Modifier.align(Alignment.TopCenter).offset(y = clockTop).size(clockW, clockH),
        fontRes = R.font.ios_sf_bold, weight = p.clockWeight, stretch = true, klck = true, solid = red,
    )
    // The real widget row, laid out at its true 390 dp width and shrunk onto the card.
    val rowScale = w.value / 390f
    Box(
        Modifier.offset(y = clockTop + clockH + k * Hoisly3Layout.WIDGET_GAP_DP).requiredSize(390.dp, Hoisly3Layout.ROW_HEIGHT)
            .graphicsLayer { scaleX = rowScale; scaleY = rowScale; transformOrigin = TransformOrigin(0f, 0f) },
    ) { Hoisly3WidgetRow(widget) }
    if (p.clockDepth && subject != null) {
        Image(subject, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    HorizontalExtras(w, h)
}
