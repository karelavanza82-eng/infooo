package com.hoisly.launcher.controlcenter

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
}

// Stack geometry, in units of one card width. Older apps sit behind the front card and peek out to the right.
private const val STACK_STEP = 0.56f
private const val PEEL_STEP = 0.95f
private const val DEPTH_SCALE = 0.065f
private const val MIN_SCALE = 0.72f
private const val MAX_BEHIND = 5f

private fun offsetFor(d: Float, refW: Float): Float = if (d < 0f) d * refW * PEEL_STEP else d * refW * STACK_STEP
private fun scaleFor(d: Float): Float = (1f - DEPTH_SCALE * abs(d)).coerceAtLeast(MIN_SCALE)
private fun dimFor(d: Float): Float = (abs(d) * 0.2f).coerceIn(0f, 0.55f)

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
            appear.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 380f))
        } else {
            appear.animateTo(0f, tween(180))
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

    var scrollPos by remember { mutableFloatStateOf(0f) }
    var gapAt by remember { mutableIntStateOf(-1) }
    var gap by remember { mutableFloatStateOf(0f) }
    var opening by remember { mutableIntStateOf(-1) }
    val openProgress = remember { Animatable(0f) }
    val dismissY = remember { mutableStateMapOf<Int, Float>() }
    val closing = remember { mutableStateListOf<Int>() }
    var scrollJob by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.38f * appear.value)) },
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val landscape = w > h
        val f = if (landscape) 0.56f else 0.62f
        val refW = w * f
        val refH = h * f
        val centerY = h * 0.47f
        val headerPx = with(density) { 40.dp.toPx() }

        fun sizeOf(task: RecentTask): Pair<Float, Float> {
            val bmp = task.snapshot ?: return refW to refH
            val aspect = bmp.width.toFloat() / bmp.height.toFloat()
            val cw = min(refW, refH * aspect)
            return cw to cw / aspect
        }

        fun dFor(i: Int): Float = i - scrollPos + (if (gapAt in 0..i) gap else 0f)

        fun hit(x: Float, y: Float): Int {
            var best = -1
            var bestD = Float.MAX_VALUE
            for (i in tasks.indices) {
                val d = dFor(i)
                if (d > MAX_BEHIND || d < -2f) continue
                val (cw, ch) = sizeOf(tasks[i])
                val s = scaleFor(d)
                val cx = w / 2f + offsetFor(d, refW)
                val ty = dismissY[tasks[i].taskId] ?: 0f
                val inside = abs(x - cx) <= cw * s / 2f && abs(y - (centerY + ty)) <= ch * s / 2f
                if (inside && abs(d) < bestD) { best = i; bestD = abs(d) }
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
                        val stepPx = refW * STACK_STEP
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
                                                openProgress.animateTo(1f, tween(190))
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
                            .zIndex(-abs(index - focus).toFloat())
                            .graphicsLayer {
                                val d = dFor(index)
                                val s = scaleFor(d)
                                val up = dismissY[task.taskId] ?: 0f
                                val p = openProgress.value
                                val mine = opening == task.taskId
                                val boost = if (mine) 1f + p * 0.6f else 1f
                                scaleX = s * boost * (1.1f - 0.1f * appear.value)
                                scaleY = scaleX
                                translationX = offsetFor(d, refW) * appear.value
                                translationY = (centerY - h / 2f) - headerPx / 2f + up
                                transformOrigin = TransformOrigin.Center
                                val offscreen = d > MAX_BEHIND || d < -2.2f
                                alpha = if (offscreen) 0f else {
                                    val fade = (1f + up / (h * 0.55f)).coerceIn(0f, 1f)
                                    val others = if (opening >= 0 && !mine) 1f - p else 1f
                                    appear.value * fade * others * (1f - ((abs(d) - 3.5f) / 1.5f).coerceIn(0f, 1f))
                                }
                            },
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .padding(start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            task.icon?.let {
                                Image(
                                    bitmap = it,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)),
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
                                Image(
                                    bitmap = shot,
                                    contentDescription = task.label,
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                task.icon?.let {
                                    Image(
                                        bitmap = it,
                                        contentDescription = task.label,
                                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)),
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .drawBehind { drawRect(Color.Black.copy(alpha = dimFor(dFor(index)))) },
                            )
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
                        .padding(bottom = 64.dp)
                        .graphicsLayer { alpha = appear.value }
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            scope.launch {
                                coroutineScope {
                                    tasks.forEach { t ->
                                        launch {
                                            animate(dismissY[t.taskId] ?: 0f, -h * 1.1f, 0f, tween(220)) { v, _ -> dismissY[t.taskId] = v }
                                        }
                                    }
                                }
                                onClearAll()
                                state.tasks = emptyList()
                                onClose()
                            }
                        }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                ) {
                    Text("Tutup semua", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
