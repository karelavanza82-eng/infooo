package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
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
import com.hoisly.launcher.ui.theme.Text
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import androidx.compose.ui.platform.LocalContext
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
    BoxWithConstraints(modifier.clip(iosCorner(26.dp)).background(Color(0xFF1C1C1E))) {
        val w = maxWidth
        val h = maxHeight
        if (wallpaper != null) Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.16f), 0.3f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f))))
        val k = w / 390f
        val dateY = if (preset == LockPreset.HOISLY_2 && p.clockGapDp >= 0f) k * p.clockGapDp
        else if (preset == LockPreset.HOISLY_2) h * 0.062f + k * p.clockOffsetY else if (preset == LockPreset.IOS_GLASS && p.clockGapDp >= 0f) k * p.clockGapDp else h * 0.062f
        if (p.showDate && preset != LockPreset.HOISLY_3) Text(
            dateText, color = Color.White.copy(alpha = 0.74f), maxLines = 1,
            style = TextStyle(fontFamily = remember { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.sfui_text_bold)) }, fontSize = with(LocalDensity.current) { (w * 0.05f).toSp() }, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().offset(y = dateY),
        )
        // The widgets of THIS preset, with live data: the same slots and the same drawing the real lock screen uses.
        val context = LocalContext.current
        val slots = remember(preset) { LockWidgetSlotsPrefs.read(context, preset.id) }
        remember(context) { SmithStore.init(context) }
        val smithDesigns by SmithStore.designs.collectAsState()
        val live = rememberLockLive(remember(slots, smithDesigns) { lockLiveKinds(context, slots) })
        when (preset) {
            LockPreset.HOISLY_2 -> StackedThumb(clock, w, h, p, dateY, subject, slots, live)
            LockPreset.HOISLY_3 -> Hoisly3Thumb(clock, w, h, p, subject, slots, live)
            else -> HorizontalThumb(clock, w, h, p, subject, slots, live)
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

/** Hoisly 1: "02:27" across the screen and the real widget slots above the flashlight / camera row. No notification. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HorizontalThumb(
    clock: ClockParts, w: Dp, h: Dp, p: LockScreenPreferences, subject: ImageBitmap?, slots: List<LockSlot>, live: LockLive,
) {
    // The SAME clock as the real lock screen: real time, the user's font / thickness / stretch / colour, the silver look,
    // sized and placed with the same rules (ink fitted into the base box, hanging under the date).
    val font = when (p.clockFont) {
        "tall" -> R.font.hoisly_lock_tall
        "sf" -> R.font.lock_sf_ui
        "rothe" -> R.font.lock_rothefight
        "disclaimer" -> R.font.lock_disclaimer
        "hy" -> R.font.lock_hywenhei
        "antonio" -> R.font.lock_antonio
        "bebas" -> R.font.lock_bebas
        else -> R.font.hoisly_lock_clock
    }
    val ink = rememberClockInk(clock.text, font, p.clockWeight)
    val wPx = w.value
    val hPx = h.value
    val size = LockClockLayout.size(
        wPx * 0.96f, hPx * DEFAULT_CLOCK_HEIGHT_FRACTION * 1.12f, ink.first, ink.second,
        p.clockStretchX, p.clockStretchY, wPx, hPx * 0.62f,
    )
    val kk = w / 390f
    val dateTop = if (p.clockGapDp >= 0f) kk * p.clockGapDp else h * 0.062f
    GlassClock(
        clock.text, p.clockBrightness,
        Modifier.align(Alignment.TopCenter).offset(y = dateTop + kk * 32f).size(size.first.dp, size.second.dp),
        fontRes = font,
        tint = WidgetColors.text(LOCK_CLOCK_COLOR_ID) ?: lockClockTint(p.clockTint),
        weight = p.clockWeight, stretch = true, klck = true,
    )
    if (p.clockDepth && subject != null) Image(subject, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    val k = w / 390f
    ThumbSlots(slots, live, SlotLayout.ROW, w, x = w * 0.056f, y = h - k * 152f, widthDp = 390f - 44f)
}

/** The real [LockSlotsBlock], laid out on the 390 dp lock screen and scaled down to the card. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.ThumbSlots(
    slots: List<LockSlot>, live: LockLive, layout: SlotLayout, w: Dp, x: Dp, y: Dp, widthDp: Float,
) {
    if (slots.isEmpty()) return
    val k = w.value / 390f
    val rows = slotRows(slots, layout).size
    val heightDp = rows * 72f + (rows - 1) * 8f
    Box(
        // HOISLY-THUMB-SLOTS-ANCHOR: requiredSize(346 dp) inside a ~180 dp card was CENTRED on the card (the block shifted left,
        // the battery widget was cut off). This measures the block at its real 390-dp size and pins its top-left corner at (x, y).
        Modifier.offset(x = x, y = y)
            .layout { measurable, _ ->
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(widthDp.dp.roundToPx(), heightDp.dp.roundToPx()))
                layout(0, 0) { placeable.place(0, 0) }
            }
            .graphicsLayer { scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 0f) },
    ) { LockSlotsBlock(slots, live, layout, false, {}) }
}

/**
 * Hoisly 2: "02" over "27" on the left. Same geometry as the real lock screen: the clock's size, thickness, look, colour and
 * position come from the user's own settings, and the depth effect puts the subject of the wallpaper in front of the digits.
 * (The side widgets of this preset were removed, so there are no logos and no battery box here.)
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StackedThumb(
    clock: ClockParts, w: Dp, h: Dp, p: LockScreenPreferences, dateY: Dp, subject: ImageBitmap?, slots: List<LockSlot>, live: LockLive,
) {
    val font = when (p.clockFont) {
        "tall" -> R.font.hoisly_lock_tall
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
    // The real widget slots: a text widget on top, two round ones below (drawn over the depth cut-out, like the lock screen).
    ThumbSlots(slots, live, SlotLayout.GRID2, w, x = w * Hoisly2Layout.SLOTS_LEFT, y = slotTop + h * Hoisly2Layout.SLOTS_TOP_OFFSET, widthDp = 390f * Hoisly2Layout.SLOTS_WIDTH)
}

/**
 * Hoisly 3: red date, red SF bold clock and the widget row under it, then the same notification, battery widget and logos as
 * Hoisly 1. The widget row is the real one, scaled down to the card.
 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Hoisly3Thumb(
    clock: ClockParts, w: Dp, h: Dp, p: LockScreenPreferences, subject: ImageBitmap?, slots: List<LockSlot>, live: LockLive,
) {
    val k = w / 390f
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
    if (p.clockDepth && subject != null) {
        Image(subject, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    // The real widget slots in a row right under the clock.
    ThumbSlots(slots, live, SlotLayout.ROW, w, x = k * 18f, y = clockTop + clockH + k * Hoisly3Layout.WIDGET_GAP_DP, widthDp = 390f - 36f)
}
