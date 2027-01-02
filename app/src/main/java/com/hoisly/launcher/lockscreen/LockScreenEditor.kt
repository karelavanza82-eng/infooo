package com.hoisly.launcher.lockscreen

import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import com.hoisly.launcher.ui.settings.IosSlider
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.glass.LocalGlassStyle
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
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
/** The physical screen in pixels, so Lock Screen and Notification Center size the clock identically. */
@androidx.compose.runtime.Composable
internal fun rememberRealScreenPx(): Pair<Float, Float> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    return androidx.compose.runtime.remember(config) {
        val m = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        context.getSystemService(android.hardware.display.DisplayManager::class.java)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY).getRealMetrics(m)
        m.widthPixels.toFloat() to m.heightPixels.toFloat()
    }
}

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
        return fitW.coerceIn(1f, max(1f, maxW)) to (fitH * stretchY).coerceIn(1f, max(1f, maxH))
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
        val loH = fitH * MIN_CLOCK_STRETCH
        val hiH = max(loH, min(fitH * MAX_CLOCK_STRETCH, maxH))
        val h = (startH + dy).coerceIn(loH, hiH)
        return 1f to h / fitH // width is locked: only up / down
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
    /** Clock sits in the date line: no resize handle, so the whole small box opens the clock tile. */
    compactClock: Boolean = false,
    /** False = font tidak bisa ditarik: tanpa pegangan tebal, bingkai jam biasa. */
    resizable: Boolean = true,
    widgetsBounds: Rect,
    shortcutsBounds: Rect,
    /** Hoisly 3: the widget row under the clock (Rect.Zero = none). */
    extraBounds: Rect = Rect.Zero,
    topInset: Dp,
    onClockTap: () -> Unit,
    /** Holding the clock (the Notification Center opens its Depth Effect tile from here). Default: nothing. */
    onClockHold: () -> Unit = {},
    onDateTap: () -> Unit,
    onWidgetsTap: () -> Unit,
    onShortcutsTap: () -> Unit,
    onExtraTap: () -> Unit = {},
    /** Hoisly 1: on-screen rectangles of the widget slots (edit mode) and the tap on one of them. */
    slotRects: List<Rect> = emptyList(),
    onSlotTap: (Int) -> Unit = {},
    /** Hoisly 1: the layers button and its menus (Depth Effect, Slot Widget). */
    layers: (@Composable () -> Unit)? = null,
    /** Optional tile drawn over the editor (the Notification Center's Depth Effect tile). */
    depthTile: (@Composable () -> Unit)? = null,
    onResizeStart: () -> Unit,
    onResize: (Float, Float) -> Unit,
    onResizeEnd: () -> Unit,
    onDone: () -> Unit,
    /** Wallpaper button of the editor: true = pick a photo, false = back to the default picture. */
    onWallpaper: ((Boolean) -> Unit)? = null,
    /** Lock screen editor: Cancel / Done, minus badges, widget area frame. */
    cancellable: Boolean = false,
    /** Geser area kosong untuk ganti warna wallpaper; false saat panel/slider terbuka. */
    swipeWallpaper: Boolean = false,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val savedPrefs = remember { LockScreenPreferences.state.value }
    val savedSlots = remember { LockWidgetSlotsPrefs.state.value }
    val savedShortcuts = remember { LockShortcutEdit.torchHidden to LockShortcutEdit.cameraHidden }
    val savedIcons = remember { LockShortcutEdit.torchIcon to LockShortcutEdit.cameraIcon }
    val density = LocalDensity.current
    val framePad = with(density) { FRAME_PAD.toPx() }
    val edgeMargin = with(density) { 6.dp.toPx() }
    val hitBefore = with(density) { 58.dp.toPx() }
    val hitAfter = with(density) { 26.dp.toPx() }

    // The gesture loop must never restart while a finger is down (the clock box moves under it), so everything it
    // reads is handed over through updated state instead of being a key of pointerInput.
    val clock by rememberUpdatedState(clockBounds)
    val inline by rememberUpdatedState(compactClock)
    val canResize by rememberUpdatedState(resizable)
    val date by rememberUpdatedState(dateBounds)
    val widgets by rememberUpdatedState(widgetsBounds)
    val shortcuts by rememberUpdatedState(shortcutsBounds)
    val extra by rememberUpdatedState(extraBounds)
    val extraTap by rememberUpdatedState(onExtraTap)
    val slotsNow by rememberUpdatedState(slotRects)
    val slotTap by rememberUpdatedState(onSlotTap)
    val clockTap by rememberUpdatedState(onClockTap)
    val clockHold by rememberUpdatedState(onClockHold)
    val dateTap by rememberUpdatedState(onDateTap)
    val widgetsTap by rememberUpdatedState(onWidgetsTap)
    val shortcutsTap by rememberUpdatedState(onShortcutsTap)
    val holdMs = LocalViewConfiguration.current.longPressTimeoutMillis
    val resizeStart by rememberUpdatedState(onResizeStart)
    val resize by rememberUpdatedState(onResize)
    val resizeEnd by rememberUpdatedState(onResizeEnd)
    val done by rememberUpdatedState(onDone)
    val canSwipe by rememberUpdatedState(swipeWallpaper)
    val swipeScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) { HoislyWaves.keep() }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Only a down nobody else used: the Done pill and the tile take theirs first.
                    val down = awaitFirstDown()
                    down.consume()
                    if (cancellable) {
                        val p = down.position
                        val reach = 20.dp.toPx()
                        fun near(o: Offset) = (p - o).getDistance() <= reach
                        val filled = LockWidgetSlotsPrefs.state.value.size
                        val gone = slotsNow.take(filled).indexOfFirst { near(it.topLeft) }
                        if (gone >= 0) {
                            if (waitForUpOrCancellation() != null) LockWidgetSlotsPrefs.update(context) { removeSlot(it, gone) }
                            return@awaitEachGesture
                        }
                        val t = LockShortcutEdit.torchRect
                        val cam = LockShortcutEdit.cameraRect
                        val onTorch = if (LockShortcutEdit.torchHidden) t.contains(p) else near(t.topLeft)
                        val onCam = if (LockShortcutEdit.cameraHidden) cam.contains(p) else near(cam.topLeft)
                        val change = when {
                            !LockShortcutEdit.torchHidden && t.contains(p) && !onTorch -> 0
                            !LockShortcutEdit.cameraHidden && cam.contains(p) && !onCam -> 1
                            else -> -1
                        }
                        if (change >= 0) {
                            if (waitForUpOrCancellation() != null) LockShortcutEdit.picking = change
                            return@awaitEachGesture
                        }
                        if (onTorch || onCam) {
                            if (waitForUpOrCancellation() != null) LockShortcutEdit.set(
                                context,
                                LockShortcutEdit.torchHidden != onTorch,
                                LockShortcutEdit.cameraHidden != onCam,
                            )
                            return@awaitEachGesture
                        }
                    }
                    val c = clock
                    val corner = clockHandleCorner(c, framePad, edgeMargin, size.width.toFloat(), size.height.toFloat())
                    val handle = Rect(corner.x - hitBefore, corner.y - hitBefore, corner.x + hitAfter, corner.y + hitAfter)
                    val filledNow = if (cancellable) LockWidgetSlotsPrefs.state.value.size else 0
                    // "+ Add Widgets" wins over the clock and its resize handle, which can overlap it.
                    val addBox = if (!cancellable) null else LockAddBox.rect.takeUnless { it.isEmpty } ?: slotsNow.getOrNull(filledNow)
                    if (addBox != null && addBox.contains(down.position)) {
                        if (waitForUpOrCancellation() != null) slotTap(filledNow)
                        return@awaitEachGesture
                    }
                    var held = slotsNow.take(filledNow).indexOfFirst { it.contains(down.position) }
                    if (held >= 0) {
                        var dragged = false
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) {
                                if (!dragged) slotTap(held)
                                break
                            }
                            val x = change.position.x
                            if (!dragged && kotlin.math.abs(x - down.position.x) > viewConfiguration.touchSlop) dragged = true
                            if (!dragged) continue
                            val to = slotsNow.take(filledNow).indexOfFirst { x >= it.left && x <= it.right }
                            if (to >= 0 && to != held && (if (to > held) x > slotsNow[to].center.x else x < slotsNow[to].center.x)) {
                                val from = held
                                LockWidgetSlotsPrefs.update(context) { list -> list.toMutableList().apply { add(to, removeAt(from)) } }
                                held = to
                            }
                        }
                    } else if (!inline && canResize && !c.isEmpty && handle.contains(down.position)) {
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
                        val at = down.position
                        val onClock = !c.isEmpty && c.inflate(framePad).contains(at)
                        val empty = !onClock && (listOf(date, widgets, shortcuts, extra) + slotsNow).none { !it.isEmpty && it.inflate(framePad).contains(at) }
                        if (canSwipe && empty) {
                            var swiping = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!swiping && change.isConsumed) break
                                val d = change.position - at
                                if (!swiping && kotlin.math.abs(d.x) > viewConfiguration.touchSlop && kotlin.math.abs(d.x) > kotlin.math.abs(d.y)) swiping = true
                                if (!change.pressed) break
                                if (swiping) { change.consume(); HoislyWaves.drag(context, d.x, size.width.toFloat()) }
                            }
                            if (swiping) swipeScope.launch { HoislyWaves.release(context) }
                            return@awaitEachGesture
                        }
                        // A quick tap on the clock opens the colour tile (holding it does nothing: Depth Effect lives in the layers menu).
                        var held = false
                        val up = if (onClock) {
                            var finished = false
                            val r = withTimeoutOrNull(holdMs) { waitForUpOrCancellation().also { finished = true } }
                            if (!finished) { held = true; clockHold(); waitForUpOrCancellation() } else r
                        } else waitForUpOrCancellation()
                        if (up != null && !held) {
                            up.consume()
                            when {
                                onClock -> clockTap()
                                slotsNow.indexOfFirst { it.inflate(framePad).contains(at) } >= 0 ->
                                    slotTap(slotsNow.indexOfFirst { it.inflate(framePad).contains(at) })
                                !date.isEmpty && date.inflate(framePad).contains(at) -> dateTap()
                                !extra.isEmpty && extra.inflate(framePad).contains(at) -> extraTap()
                                !widgets.isEmpty && widgets.inflate(framePad).contains(at) -> widgetsTap()
                                !shortcuts.isEmpty && shortcuts.inflate(framePad).contains(at) -> shortcutsTap()
                                else -> if (!cancellable) done()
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
            frame(extraBounds, false)
            if (!clockBounds.isEmpty) frame(clockBounds, resizable)
            if (cancellable) {
                fun badge(at: Offset, plus: Boolean) {
                    val r = 10.dp.toPx()
                    val a = r * 0.5f
                    drawCircle(Color(0xFF77777D), r, at)
                    drawLine(Color.White, Offset(at.x - a, at.y), Offset(at.x + a, at.y), 2.dp.toPx())
                    if (plus) drawLine(Color.White, Offset(at.x, at.y - a), Offset(at.x, at.y + a), 2.dp.toPx())
                }
                if (slotRects.isNotEmpty() && LockWidgetSlotsPrefs.state.value.isNotEmpty()) {
                    frame(Rect(slotRects.minOf { it.left }, slotRects.minOf { it.top }, slotRects.maxOf { it.right }, slotRects.maxOf { it.bottom }), false)
                    slotRects.take(LockWidgetSlotsPrefs.state.value.size).forEach { badge(it.topLeft, false) }
                }
                listOf(
                    LockShortcutEdit.torchRect to LockShortcutEdit.torchHidden,
                    LockShortcutEdit.cameraRect to LockShortcutEdit.cameraHidden,
                ).forEach { (b, hidden) ->
                    if (!b.isEmpty) {
                        drawCircle(Color.White.copy(alpha = 0.55f), b.width / 2f + pad, b.center, style = stroke)
                        badge(if (hidden) b.center else b.topLeft, hidden)
                    }
                }
            }
            if (!compactClock && resizable && !clockBounds.isEmpty) {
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
                .width(84.dp)
                .height(34.dp)
                .glass(CircleShape, profile = GlassProfile.SmallButton)
                .clickable { onDone() },
            contentAlignment = Alignment.Center,
        ) {
            Text(if (cancellable) "Done" else "Selesai", color = Tokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        if (cancellable) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(top = topInset, start = 16.dp)
                    .width(84.dp)
                    .height(34.dp)
                    .glass(CircleShape, profile = GlassProfile.SmallButton)
                    .clickable {
                        HoislyWaves.cancel(context)
                        LockScreenPreferences.update(context) { savedPrefs }
                        LockWidgetSlotsPrefs.update(context) { savedSlots }
                        LockShortcutEdit.set(context, savedShortcuts.first, savedShortcuts.second)
                        LockShortcutEdit.setIcon(context, 0, savedIcons.first)
                        LockShortcutEdit.setIcon(context, 1, savedIcons.second)
                        onDone()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Cancel", color = Tokens.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (onWallpaper != null) {
            var menu by remember { mutableStateOf(false) }
            Column(
                Modifier.align(Alignment.TopStart).padding(top = topInset, start = 16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                @Composable
                fun pill(label: String, onClick: () -> Unit) {
                    Box(
                        Modifier.width(112.dp).height(36.dp).glass(CircleShape, profile = GlassProfile.SmallButton).clickable { onClick() },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = Tokens.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
                pill("Wallpaper") { menu = !menu }
                if (menu) {
                    pill("Pilih foto") { menu = false; onWallpaper(true) }
                    pill("Bawaan") { menu = false; onWallpaper(false) }
                }
            }
        }
        LockGlassStyle {
            layers?.invoke()
            depthTile?.invoke()
            if (cancellable) ShortcutChooser()
        }
    }
}

/** Padding between a frame and the element it surrounds. */
private val FRAME_PAD = 6.dp

/** Bottom-right corner of the clock frame, where the resize handle sits (kept inside the screen). */
private fun clockHandleCorner(clock: Rect, pad: Float, margin: Float, width: Float, height: Float): Offset =
    Offset((clock.right + pad).coerceAtMost(width - margin), (clock.bottom + pad).coerceAtMost(height - margin))

/**
 * Extra rows of the shared colour panel for the lock-screen clock: "Ketebalan angka jam" (thin .. bold, in steps of 0.1
 * so the digits are only rebuilt ~20 times over the whole slider) and "Atur ulang jam".
 */
@Composable
internal fun LockClockPanelExtras(
    ink: Color,
    weight: Float,
    onWeightChange: (Float) -> Unit,
    onWeightDone: () -> Unit,
    onReset: () -> Unit,
    look: String = "glass",
    onLook: (String) -> Unit = {},
    gap: Float = 0f,
    /** Null = no position slider (the Notification Center follows the lock screen's clock). */
    onGapChange: ((Float) -> Unit)? = null,
    onGapDone: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        if (onGapChange != null) {
            // Distance of the date + clock block from the top of the screen, free of the status bar (the Hoisly slider, like in Settings).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Jarak jam dari status bar", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("${gap.roundToInt()} dp", color = ink.copy(alpha = 0.7f), fontSize = 13.sp)
            }
            IosSlider(
                value = gap.coerceIn(0f, MAX_CLOCK_GAP_DP),
                onValueChange = { onGapChange(it.roundToInt().toFloat()) },
                onValueChangeFinished = onGapDone,
                onValueChangeCancelled = onGapDone,
                valueRange = 0f..MAX_CLOCK_GAP_DP,
                color = ink,
                trackColor = ink.copy(alpha = 0.25f),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                Text("Atas", color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
                Text("Bawah", color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Ketebalan angka jam", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Atur ulang", color = ink, fontSize = 14.sp, modifier = Modifier.clickable { onReset() }.padding(8.dp))
        }
        // The digits are only rebuilt ~20 times over the whole slider: the knob moves smoothly, the value is snapped.
        val step = (MAX_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT) / 20f
        var local by remember { mutableStateOf(weight) }
        var held by remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(weight) { if (!held) local = weight }
        IosSlider(
            value = local,
            onValueChange = { v ->
                held = true
                local = v
                val snapped = (MIN_CLOCK_WEIGHT + Math.round((v - MIN_CLOCK_WEIGHT) / step) * step).coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT)
                if (snapped != weight) onWeightChange(snapped)
            },
            onValueChangeFinished = { held = false; onWeightDone() },
            onValueChangeCancelled = { held = false; onWeightDone() },
            valueRange = MIN_CLOCK_WEIGHT..MAX_CLOCK_WEIGHT,
            color = ink,
            trackColor = ink.copy(alpha = 0.25f),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text("Tipis", color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
            Text("Tebal", color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
        }
    }
}


/**
 * The small "Depth Effect" tile that appears when the clock is HELD in edit mode: a long, rounded, blurred bar with no
 * base colour (just the global glass). Switching it on puts the clock BEHIND the wallpaper's subject; the subject is
 * cut out automatically, nothing to pick or prepare by hand.
 */
@Composable
internal fun LockDepthTile(enabled: Boolean, busy: Boolean, failed: Boolean, error: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val progress by LockSubjectCutout.status.collectAsState()
    // Efek gelembung cair yang sama dengan Add Shortcut di Control Center.
    val clock = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        clock.animateTo(
            com.hoisly.launcher.ui.glass.MORPH_OPEN_MS.toFloat(),
            androidx.compose.animation.core.tween(com.hoisly.launcher.ui.glass.MORPH_OPEN_MS, easing = androidx.compose.animation.core.LinearEasing),
        )
    }
    com.hoisly.launcher.ui.glass.LiquidMorphPanel(
        ms = { clock.value }, closing = false, originX = 0.5f, originY = 0.5f,
        surface = { androidx.compose.foundation.layout.Box(Modifier.lockTile(RoundedCornerShape(24.dp))) },
        modifier = modifier,
    ) {
            Row(
                Modifier
                    .heightIn(min = 54.dp)
                    .clickable { onToggle() }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp),
            ) {
                Text("Depth Effect", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        busy -> progress.ifBlank { "Memproses…" }
                        failed -> if (error.isBlank()) "Gagal, ketuk lagi" else "Gagal: $error"
                        enabled -> "Aktif"
                        else -> "Mati"
                    },
                    color = Color.White.copy(alpha = if (enabled && !busy) 1f else 0.65f),
                    fontSize = 12.sp,
                    maxLines = 4,
                    modifier = Modifier.width(210.dp).padding(vertical = 8.dp),
                )
            }
    }
}


// ------------------------------------------------------------------ one tile style for the whole lock-screen editor

/**
 * Every tile of the lock-screen editor (layers menu, slot sizes, widget gallery, clock and colour tiles) is the same
 * blurred Hoisly glass: a rounded, frosted pane over the blurred wallpaper with white text. This provider forces the
 * Liquid glass with a fully blurred body and the edge highlight (rim) for everything inside, whatever the global glass mode
 * is. Android 12 or a failed shader falls back to the plain frosted blur automatically.
 */
@Composable
internal fun LockGlassStyle(content: @Composable () -> Unit) {
    val style = LocalGlassStyle.current
    CompositionLocalProvider(LocalGlassStyle provides style, content = content)
}

/** The frosted Hoisly glass pane of an editor tile. Use inside [LockGlassStyle]. */
internal fun Modifier.lockTile(shape: Shape = RoundedCornerShape(30.dp)): Modifier =
    this.glass(shape, tint = Color.White.copy(alpha = 0.14f), profile = GlassProfile.Panel)

/**
 * Press effect of every editor tile (like the Control Center in the reference video): while the finger is down the tile swells
 * and the glass turns into a brighter, touch-reactive lens (the highlight follows the finger); on release it springs back
 * with a small bounce. Use inside [LockGlassStyle].
 */
internal fun Modifier.liquidPress(shape: Shape, enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 1.08f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tilePress",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .then(if (pressed) Modifier.glass(shape, tint = Color.White.copy(alpha = 0.22f), profile = GlassProfile.Button) else Modifier)
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}
