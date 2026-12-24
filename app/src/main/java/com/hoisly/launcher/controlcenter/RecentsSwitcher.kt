package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What the switcher window shows. [token] changes on every open so the composable starts from scratch. */
class SwitcherState {
    var shown by mutableStateOf(false)
    var tasks by mutableStateOf<List<RecentTask>>(emptyList())
    var token by mutableIntStateOf(0)
    /** Blurred system wallpaper drawn behind the cards; null when Android does not let us read it. */
    var wallpaper by mutableStateOf<ImageBitmap?>(null)
    /** True when an app was picked: the window then just fades out instead of shrinking the cards back. */
    var fadeOnly by mutableStateOf(false)
    /** True when [wallpaper] is really a sharp screenshot (no wallpaper access) and still has to be blurred. */
    var blurBackdrop by mutableStateOf(false)
    /**
     * True only when card 0 is a live screenshot of the app that was really on screen. Only then may it grow out of
     * (and back into) the full screen. When the user came from Home, card 0 is some other app: growing it to full
     * screen on close showed that app's page for a moment, so every card just fades in and out instead.
     */
    var growFront by mutableStateOf(false)
    /** Which card has focus (kept here so closing can slide back to card 0 before the cards shrink away). */
    var scrollPos by mutableFloatStateOf(0f)
}

// Carousel geometry, in units of one card width, like the HyperOS / iOS switcher: cards stay fully opaque and
// the same size. The card to the right slides over the focused one; cards that were passed pile up, tightly,
// behind it on the left. A higher index is always on top.
private const val RIGHT_STEP = 0.76f
private const val LEFT_STEP = 0.14f
private const val DRAG_STEP = RIGHT_STEP
private const val MAX_AHEAD = 2.3f
private const val MAX_PILE = -4f
private const val FOCUS_X = 0.55f

private fun offsetFor(d: Float, refW: Float): Float = (if (d < 0f) d * LEFT_STEP else d * RIGHT_STEP) * refW
private fun scaleFor(d: Float): Float = if (d < 0f) (1f - 0.03f * abs(d)).coerceAtLeast(0.9f) else 1f
private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private val CardShape = RoundedCornerShape(30.dp)

/**
 * iOS-style app switcher: the front card is full size, older apps are stacked behind it and peek out
 * to the right, smaller and darker. Drag sideways to move through the stack, flick a card up to close
 * it, tap a card to open it, tap the empty space to leave.
 */
@Composable
fun RecentsSwitcher(
    state: SwitcherState,
    onOpen: (RecentTask) -> Unit,
    onRemove: (RecentTask) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit,
    onHidden: () -> Unit,
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(state.shown) {
        if (state.shown) {
            appear.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
        } else {
            coroutineScope {
                if (state.growFront && !state.fadeOnly && state.scrollPos != 0f) {
                    launch { animate(state.scrollPos, 0f, 0f, tween(260, easing = FastOutSlowInEasing)) { v, _ -> state.scrollPos = v } }
                }
                appear.animateTo(0f, tween(if (state.fadeOnly) 220 else 280, easing = FastOutSlowInEasing))
            }
            onHidden()
        }
    }
    key(state.token) {
        SwitcherContent(state, appear, onOpen, onRemove, onClearAll, onClose)
    }
}

@Composable
private fun SwitcherContent(
    state: SwitcherState,
    appear: Animatable<Float, *>,
    onOpen: (RecentTask) -> Unit,
    onRemove: (RecentTask) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tasks = state.tasks

    var scrollPos by state::scrollPos
    var gapAt by remember { mutableIntStateOf(-1) }
    var gap by remember { mutableFloatStateOf(0f) }
    var opening by remember { mutableIntStateOf(-1) }
    val openProgress = remember { Animatable(0f) }
    val dismissY = remember { mutableStateMapOf<Int, Float>() }
    val closing = remember { mutableStateListOf<Int>() }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Blurred wallpaper (like HyperOS / iOS) fades in behind the cards; without wallpaper access the
        // window's own blur of the app underneath plus a darker scrim is used instead.
        val wallpaper = state.wallpaper
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(if (state.blurBackdrop) Modifier.blur(48.dp) else Modifier).graphicsLayer { alpha = appear.value },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = (if (wallpaper != null) 0.30f else 0.45f) * appear.value)) },
        )
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val landscape = w > h
        val f = if (landscape) 0.56f else 0.62f
        val refW = w * f
        val refH = h * f
        val centerY = h * 0.47f
        val headerPx = with(density) { 40.dp.toPx() }

        // Every card has exactly the same size, whatever the app was doing (a game or video in landscape included).
        // A snapshot taken in the other orientation is turned a quarter turn to fill the card (see below).
        fun sizeOf(@Suppress("UNUSED_PARAMETER") task: RecentTask): Pair<Float, Float> = refW to refH

        // Progress of each card's entrance (staggered), and the whole-window alpha when only fading out.
        fun entry(i: Int): Float {
            if (state.fadeOnly) return 1f
            val t = ((appear.value - 0.05f * min(i, 6)) / 0.7f).coerceIn(0f, 1f)
            return FastOutSlowInEasing.transform(t)
        }

        fun dFor(i: Int): Float = i - scrollPos + (if (gapAt in 0..i) gap else 0f)

        fun hit(x: Float, y: Float): Int {
            var best = -1
            for (i in tasks.indices) {
                val d = dFor(i)
                if (d > MAX_AHEAD || d < MAX_PILE) continue
                val (cw, ch) = sizeOf(tasks[i])
                val s = scaleFor(d)
                val cx = w * FOCUS_X + offsetFor(d, refW)
                val ty = dismissY[tasks[i].taskId] ?: 0f
                val inside = abs(x - cx) <= cw * s / 2f && abs(y - (centerY + ty)) <= ch * s / 2f
                if (inside && i > best) best = i
            }
            return best
        }

        fun settle(velocityIdxPerSec: Float) {
            val maxIdx = max(0, tasks.size - 1).toFloat()
            val target = (scrollPos + velocityIdxPerSec * 0.16f).roundToInt().toFloat().coerceIn(0f, maxIdx)
            scrollJob?.cancel()
            scrollJob = scope.launch {
                animate(scrollPos, target, velocityIdxPerSec, spring(dampingRatio = 0.85f, stiffness = 320f)) { v, _ -> scrollPos = v }
            }
        }

        fun dismiss(task: RecentTask, from: Float) {
            scope.launch {
                closing += task.taskId
                animate(from, -h * 1.1f, 0f, tween(200)) { v, _ -> dismissY[task.taskId] = v }
                val idx = tasks.indexOfFirst { it.taskId == task.taskId }
                if (idx >= 0) {
                    gapAt = idx
                    gap = 1f
                    state.tasks = state.tasks.filter { it.taskId != task.taskId }
                    onRemove(task)
                    dismissY.remove(task.taskId)
                    closing -= task.taskId
                    val maxIdx = max(0, state.tasks.size - 1).toFloat()
                    if (scrollPos > maxIdx) {
                        scrollJob?.cancel()
                        scrollJob = scope.launch {
                            animate(scrollPos, maxIdx, 0f, spring(dampingRatio = 0.85f, stiffness = 320f)) { v, _ -> scrollPos = v }
                        }
                    }
                    animate(1f, 0f, 0f, spring(dampingRatio = 0.9f, stiffness = 380f)) { v, _ -> gap = v }
                    gapAt = -1
                    if (state.tasks.isEmpty()) { delay(350); onClose() }
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(tasks.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        scrollJob?.cancel()
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        val target = hit(down.position.x, down.position.y)
                        val targetTask = tasks.getOrNull(target)
                        var axis = 0 // 0 undecided, 1 sideways, 2 card going up
                        var total = Offset.Zero
                        var lastY = 0f
                        val stepPx = refW * DRAG_STEP
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUp()) {
                                if (change.isConsumed && axis == 0) return@awaitEachGesture
                                val v = tracker.calculateVelocity()
                                when (axis) {
                                    0 -> {
                                        if (targetTask != null && targetTask.taskId !in closing) {
                                            scope.launch {
                                                opening = targetTask.taskId
                                                openProgress.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                                                onOpen(targetTask)
                                            }
                                        } else if (targetTask == null) onClose()
                                    }
                                    1 -> settle(-v.x / stepPx)
                                    2 -> {
                                        val ty = dismissY[targetTask!!.taskId] ?: 0f
                                        if (ty < -h * 0.12f || v.y < -1100f) dismiss(targetTask, ty)
                                        else scope.launch {
                                            animate(ty, 0f, 0f, spring(dampingRatio = 0.8f, stiffness = 420f)) { value, _ -> dismissY[targetTask.taskId] = value }
                                        }
                                    }
                                }
                                return@awaitEachGesture
                            }
                            val delta = change.positionChange()
                            total += delta
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (axis == 0 && total.getDistance() > viewConfiguration.touchSlop) {
                                axis = if (abs(total.x) > abs(total.y) || targetTask == null || targetTask.taskId in closing) 1 else 2
                                lastY = dismissY[targetTask?.taskId ?: -1] ?: 0f
                            }
                            when (axis) {
                                1 -> {
                                    val maxIdx = max(0, tasks.size - 1).toFloat()
                                    var next = scrollPos - delta.x / stepPx
                                    // rubber band past the ends
                                    if (next < 0f || next > maxIdx) next = scrollPos - delta.x / stepPx * 0.35f
                                    scrollPos = next.coerceIn(-0.4f, maxIdx + 0.4f)
                                    change.consume()
                                }
                                2 -> {
                                    lastY = min(lastY + delta.y, 0f + h * 0.04f)
                                    dismissY[targetTask!!.taskId] = lastY
                                    change.consume()
                                }
                            }
                        }
                    }
                },
        ) {
            val focus by remember { derivedStateOf { scrollPos.roundToInt() } }
            tasks.forEachIndexed { index, task ->
                key(task.taskId) {
                    val (cw, ch) = sizeOf(task)
                    val cwDp = with(density) { cw.toDp() }
                    val chDp = with(density) { ch.toDp() }
                    Column(
                        Modifier
                            .align(Alignment.Center)
                            .width(cwDp)
                            .zIndex(index.toFloat())
                            .graphicsLayer {
                                val d = dFor(index)
                                val s0 = scaleFor(d)
                                val up = dismissY[task.taskId] ?: 0f
                                val p = openProgress.value
                                val mine = opening == task.taskId
                                val e = entry(index)
                                val fill = max(w / cw, h / ch)
                                // The front card grows out of the app on screen (it IS a screenshot of it);
                                // the picked card grows back to full screen.
                                var boost = 1f
                                if (index == 0 && state.growFront && !state.fadeOnly) boost = lerp(fill, 1f, e)
                                if (mine) boost = lerp(boost, fill / s0, p)
                                val front = index == 0 && state.growFront
                                val sc = s0 * boost * (if (front) 1f else 0.92f + 0.08f * e)
                                scaleX = sc
                                scaleY = sc
                                var cx = (w * FOCUS_X - w / 2f) + offsetFor(d, refW) * (if (front) 1f else e) + (if (front) 0f else (1f - e) * w * 0.10f)
                                var cy = centerY
                                if (front && !state.fadeOnly) cy = lerp(h / 2f, centerY, e)
                                if (mine) { cx = lerp(cx, 0f, p); cy = lerp(cy, h / 2f, p) }
                                translationX = cx
                                // The Column's centre is the screen centre; the card sits headerPx/2 below it, scaled with it.
                                translationY = (cy - h / 2f) - headerPx / 2f * sc + up
                                transformOrigin = TransformOrigin.Center
                                val offscreen = d > MAX_AHEAD || d < MAX_PILE
                                alpha = if (offscreen) 0f else {
                                    val fade = (1f + up / (h * 0.55f)).coerceIn(0f, 1f)
                                    val others = if (opening >= 0 && !mine) 1f - p else 1f
                                    val enter = if (front) 1f else e
                                    val whole = if (state.fadeOnly) appear.value else 1f
                                    fade * others * enter * whole
                                }
                            },
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .graphicsLayer { alpha = (entry(index) * (1f - (if (opening == task.taskId) openProgress.value else 0f))).coerceIn(0f, 1f) }
                                .padding(start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            task.icon?.let {
                                Image(
                                    bitmap = it,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp).clip(iosCorner(7.dp)),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                task.label,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                // Only the card in front shows its name; the others keep just their icon, so the
                                // names never pile up while swiping. The name fades in as a card reaches the front.
                                modifier = Modifier.graphicsLayer { alpha = (1f - abs(dFor(index)) * 1.8f).coerceIn(0f, 1f) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .width(cwDp)
                                .height(chDp)
                                .clip(CardShape)
                                .background(Color(0xFF1C1C1E))
                                .border(0.5.dp, Color.White.copy(alpha = 0.16f), CardShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            val shot = task.snapshot
                            if (shot != null) {
                                // Landscape snapshot in a portrait card (or the reverse): turn it, don't squash or resize the card.
                                val sideways = (shot.width > shot.height) != (cw > ch)
                                if (sideways) {
                                    Image(
                                        bitmap = shot,
                                        contentDescription = task.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .requiredSize(chDp, cwDp)
                                            .graphicsLayer { rotationZ = 90f },
                                    )
                                } else {
                                    Image(
                                        bitmap = shot,
                                        contentDescription = task.label,
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.TopCenter,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            } else {
                                task.icon?.let {
                                    Image(
                                        bitmap = it,
                                        contentDescription = task.label,
                                        modifier = Modifier.size(72.dp).clip(iosCorner(18.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (tasks.isEmpty()) {
                Text(
                    "Tidak ada aplikasi terbaru",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 72.dp)
                        .graphicsLayer { alpha = appear.value * (1f - openProgress.value) }
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            scope.launch {
                                coroutineScope {
                                    tasks.forEach { t ->
                                        launch {
                                            animate(dismissY[t.taskId] ?: 0f, -h * 1.1f, 0f, tween(240, easing = FastOutSlowInEasing)) { v, _ -> dismissY[t.taskId] = v }
                                        }
                                    }
                                }
                                onClearAll()
                                state.tasks = emptyList()
                                onClose()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup semua", tint = Color(0xFF202020), modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}
