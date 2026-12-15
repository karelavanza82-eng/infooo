package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.menu.MenuCard
import com.hoisly.launcher.ui.menu.MenuIcon
import com.hoisly.launcher.ui.menu.MenuItem
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure maths of the finger-resizable lock-screen clock, kept free of Compose so it can be unit tested.
 *
 * The clock is the font's own digits. With stretch 1 x 1 they fill the same box as before (the digits' ink, fitted
 * into the default box). The stretch factors scale that ink in width and height independently.
 */
internal object LockClockLayout {
    /** Ink size after fitting the digits (ink width x height) into the base box without distortion. */
    fun fit(baseW: Float, baseH: Float, inkW: Float, inkH: Float): Pair<Float, Float> {
        if (baseW <= 0f || baseH <= 0f || inkW <= 0f || inkH <= 0f) return baseW to baseH
        val scale = min(baseW / inkW, baseH / inkH)
        return inkW * scale to inkH * scale
    }

    /** Size of the clock box for the given stretch, never larger than [maxW] x [maxH]. */
    fun size(
        baseW: Float, baseH: Float, inkW: Float, inkH: Float,
        stretchX: Float, stretchY: Float, maxW: Float, maxH: Float,
    ): Pair<Float, Float> {
        val (fitW, fitH) = fit(baseW, baseH, inkW, inkH)
        return (fitW * stretchX).coerceIn(1f, max(1f, maxW)) to (fitH * stretchY).coerceIn(1f, max(1f, maxH))
    }

    /**
     * Stretch after the corner handle was dragged by ([dx], [dy]) pixels from where the drag began (box [startW] x [startH]).
     * The box is centred, so its right edge follows the finger when the width changes by twice the horizontal move.
     */
    fun stretchAfterDrag(
        fitW: Float, fitH: Float, startW: Float, startH: Float,
        dx: Float, dy: Float, maxW: Float, maxH: Float,
    ): Pair<Float, Float> {
        if (fitW <= 0f || fitH <= 0f) return 1f to 1f
        val loW = fitW * MIN_CLOCK_STRETCH
        val hiW = max(loW, min(fitW * MAX_CLOCK_STRETCH, maxW))
        val loH = fitH * MIN_CLOCK_STRETCH
        val hiH = max(loH, min(fitH * MAX_CLOCK_STRETCH, maxH))
        val w = (startW + 2f * dx).coerceIn(loW, hiW)
        val h = (startH + dy).coerceIn(loH, hiH)
        return w / fitW to h / fitH
    }
}

/**
 * Edit mode of the lock screen, entered by a double tap on the home bar. It lives ON the lock screen (no other page):
 * the date, clock, widget and shortcut get a frame; the clock frame has a thick curved handle in its bottom-right
 * corner that the finger drags to resize the clock (width and height), and tapping the clock opens a tile that looks
 * exactly like the long-press tile of a Home Screen widget. Only the clock can be customised for now.
 */
@Composable
internal fun LockEditOverlay(
    dateBounds: Rect,
    clockBounds: Rect,
    widgetsBounds: Rect,
    shortcutsBounds: Rect,
    topInset: Dp,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    weight: Float,
    onWeightChange: (Float) -> Unit,
    onWeightDone: () -> Unit,
    onResizeStart: () -> Unit,
    onResize: (Float, Float) -> Unit,
    onResizeEnd: () -> Unit,
    onColor: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    val density = LocalDensity.current
    val framePad = with(density) { FRAME_PAD.toPx() }
    val edgeMargin = with(density) { 6.dp.toPx() }
    val hitBefore = with(density) { 58.dp.toPx() }
    val hitAfter = with(density) { 26.dp.toPx() }

    // The gesture loop must never restart while a finger is down (the clock box moves under it), so everything it
    // reads is handed over through updated state instead of being a key of pointerInput.
    val clock by rememberUpdatedState(clockBounds)
    val date by rememberUpdatedState(dateBounds)
    val widgets by rememberUpdatedState(widgetsBounds)
    val shortcuts by rememberUpdatedState(shortcutsBounds)
    val menuIsOpen by rememberUpdatedState(menuOpen)
    val changeMenu by rememberUpdatedState(onMenuOpenChange)
    val resizeStart by rememberUpdatedState(onResizeStart)
    val resize by rememberUpdatedState(onResize)
    val resizeEnd by rememberUpdatedState(onResizeEnd)
    val done by rememberUpdatedState(onDone)

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Only a down nobody else used: the Done pill and the tile take theirs first.
                    val down = awaitFirstDown()
                    down.consume()
                    val c = clock
                    val corner = clockHandleCorner(c, framePad, edgeMargin, size.width.toFloat(), size.height.toFloat())
                    val handle = Rect(corner.x - hitBefore, corner.y - hitBefore, corner.x + hitAfter, corner.y + hitAfter)
                    if (!c.isEmpty && handle.contains(down.position)) {
                        changeMenu(false)
                        resizeStart()
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            resize(change.position.x - down.position.x, change.position.y - down.position.y)
                        }
                        resizeEnd()
                    } else {
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            up.consume()
                            val at = down.position
                            when {
                                !c.isEmpty && c.inflate(framePad).contains(at) -> changeMenu(!menuIsOpen)
                                !date.isEmpty && date.inflate(framePad).contains(at) -> changeMenu(false)
                                !widgets.isEmpty && widgets.inflate(framePad).contains(at) -> changeMenu(false)
                                !shortcuts.isEmpty && shortcuts.inflate(framePad).contains(at) -> changeMenu(false)
                                menuIsOpen -> changeMenu(false)
                                else -> done()
                            }
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color.Black.copy(alpha = 0.16f))
            val pad = FRAME_PAD.toPx()
            val stroke = Stroke(width = 1.5.dp.toPx())
            fun frame(b: Rect, strong: Boolean) {
                if (b.isEmpty) return
                drawRoundRect(
                    color = Color.White.copy(alpha = if (strong) 0.95f else 0.55f),
                    topLeft = Offset(b.left - pad, b.top - pad),
                    size = Size(b.width + 2f * pad, b.height + 2f * pad),
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = stroke,
                )
            }
            frame(dateBounds, false)
            frame(widgetsBounds, false)
            frame(shortcutsBounds, false)
            frame(clockBounds, true)
            if (!clockBounds.isEmpty) {
                // The resize handle: a thick, curved corner hugging the bottom-right of the clock frame.
                val corner = clockHandleCorner(clockBounds, pad, 6.dp.toPx(), size.width, size.height)
                val radius = 22.dp.toPx()
                drawArc(
                    color = Color.White,
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(corner.x - 2f * radius, corner.y - 2f * radius),
                    size = Size(2f * radius, 2f * radius),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = topInset, end = 16.dp)
                .width(92.dp)
                .height(36.dp)
                .glass(CircleShape, profile = GlassProfile.SmallButton)
                .clickable { onDone() },
            contentAlignment = Alignment.Center,
        ) {
            Text("Selesai", color = Tokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }

        if (menuOpen && !clockBounds.isEmpty) {
            Layout(
                content = {
                    // Same card as the long-press tile of a Home Screen widget; taps on it never count as "outside".
                    MenuCard(
                        entries = listOf(
                            MenuItem("Ubah warna jam", MenuIcon.Vector(Icons.Outlined.Edit), onClick = onColor),
                            MenuItem("Atur ulang jam", MenuIcon.Vector(Icons.Outlined.Refresh), onClick = onReset),
                        ),
                        repository = null,
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
                        header = { WeightRow(weight, onWeightChange, onWeightDone) },
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val card = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
                val gap = 14.dp.roundToPx()
                val margin = 16.dp.roundToPx()
                val x = (clockBounds.center.x - card.width / 2f).roundToInt()
                    .coerceIn(margin, max(margin, constraints.maxWidth - card.width - margin))
                val below = clockBounds.bottom + framePad + gap + card.height <= constraints.maxHeight - margin
                val y = (if (below) clockBounds.bottom + framePad + gap else clockBounds.top - framePad - gap - card.height).roundToInt()
                    .coerceIn(margin, max(margin, constraints.maxHeight - card.height - margin))
                layout(constraints.maxWidth, constraints.maxHeight) { card.place(x, y) }
            }
        }
    }
}

/** Padding between a frame and the element it surrounds. */
private val FRAME_PAD = 6.dp

/** Bottom-right corner of the clock frame, where the resize handle sits (kept inside the screen). */
private fun clockHandleCorner(clock: Rect, pad: Float, margin: Float, width: Float, height: Float): Offset =
    Offset((clock.right + pad).coerceAtMost(width - margin), (clock.bottom + pad).coerceAtMost(height - margin))

/** "Ketebalan angka jam": thin .. bold, in steps of 0.1 so the digits are only rebuilt ~20 times over the whole slider. */
@Composable
private fun WeightRow(value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
        Text("Ketebalan angka jam", color = Tokens.TextPrimary, fontSize = 15.sp)
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = MIN_CLOCK_WEIGHT..MAX_CLOCK_WEIGHT,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text("Tipis", color = Tokens.TextSecondary, fontSize = 12.sp)
            Text("Tebal", color = Tokens.TextSecondary, fontSize = 12.sp)
        }
    }
}
