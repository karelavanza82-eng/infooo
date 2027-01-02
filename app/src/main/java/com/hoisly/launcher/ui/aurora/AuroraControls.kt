// Switch dan slider model Aurora (Cupertino liquid glass), diport dari modul `hig` proyek Aurora (Apache 2.0).
package com.hoisly.launcher.ui.aurora

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.DampedDragAnimation
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCombinedBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.drawBackdrop
import io.github.neoruaa.glasmio.glass.render.effects.blur
import io.github.neoruaa.glasmio.glass.render.effects.lens
import io.github.neoruaa.glasmio.glass.render.highlight.Highlight
import io.github.neoruaa.glasmio.glass.render.shadow.InnerShadow
import io.github.neoruaa.glasmio.glass.render.shadow.Shadow

private val Capsule = RoundedCornerShape(percent = 50)
val AuroraGreen = Color(0xFF34C759)
val AuroraBlue = Color(0xFF007AFF)
private val SwitchOff = Color(0xFF8E8E93).copy(alpha = 0.33f)
private val SliderRest = Color(0xFF787878).copy(alpha = 0.22f)

@Composable
fun AuroraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val current by rememberUpdatedState(checked)
    val change by rememberUpdatedState(onCheckedChange)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dragWidth = with(LocalDensity.current) { 20.dp.toPx() }
    val scope = rememberCoroutineScope()
    var didDrag by remember { mutableStateOf(false) }
    var fraction by remember { mutableFloatStateOf(if (checked) 1f else 0f) }
    val anim = remember(scope) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = fraction,
            valueRange = 0f..1f,
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.5f,
            onDragStarted = {},
            onDragStopped = {
                fraction = if (didDrag) { if (targetValue >= 0.5f) 1f else 0f } else { if (current) 0f else 1f }
                didDrag = false
                change(fraction == 1f)
            },
            onDrag = { _, amount ->
                if (!didDrag) didDrag = amount.x != 0f
                val delta = amount.x / dragWidth
                fraction = (if (isLtr) fraction + delta else fraction - delta).fastCoerceIn(0f, 1f)
            },
            consumeGestures = true,
            onDragCancelled = { didDrag = false; fraction = if (current) 1f else 0f },
        )
    }
    LaunchedEffect(anim) { snapshotFlow { fraction }.collect { anim.updateValue(it) } }
    LaunchedEffect(anim) {
        snapshotFlow { current }.collect { on ->
            val target = if (on) 1f else 0f
            if (target != fraction) {
                fraction = target
                anim.animateToValue(target)
            }
        }
    }
    val trackBackdrop = rememberLayerBackdrop()
    val backdrop = rememberCanvasBackdrop(Color.White)
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (enabled) onClick { change(!current); true } else disabled()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .layerBackdrop(trackBackdrop)
                .clip(Capsule)
                .drawBehind { drawRect(lerp(SwitchOff, AuroraGreen, anim.value)) }
                .then(if (enabled) Modifier.pointerInput(Unit) { detectTapGestures { change(!current) } } else Modifier)
                .size(64.dp, 28.dp),
        )
        Box(
            Modifier
                .graphicsLayer {
                    val pad = 2.dp.toPx()
                    translationX = if (isLtr) lerp(pad, pad + dragWidth, anim.value) else lerp(-pad, -(pad + dragWidth), anim.value)
                }
                .then(if (enabled) anim.modifier else Modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(
                        backdrop,
                        rememberBackdrop(trackBackdrop) { draw ->
                            val p = anim.pressProgress
                            scale(lerp(2f / 3f, 0.75f, p), lerp(0f, 0.75f, p)) { draw() }
                        },
                    ),
                    shape = { Capsule },
                    effects = {
                        val p = anim.pressProgress
                        if (p != 0f) {
                            blur(8.dp.toPx() * (1f - p))
                            lens(5.dp.toPx() * p, 10.dp.toPx() * p, chromaticAberration = true)
                        }
                    },
                    highlight = {
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = anim.pressProgress,
                        )
                    },
                    shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.05f)) },
                    innerShadow = { InnerShadow(radius = 4.dp * anim.pressProgress, alpha = anim.pressProgress) },
                    layerBlock = {
                        scaleX = anim.scaleX
                        scaleY = anim.scaleY
                        val v = anim.velocity / 50f
                        scaleX /= 1f - (v * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (v * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = { drawRect(Color.White.copy(alpha = 1f - anim.pressProgress)) },
                )
                .size(40.dp, 24.dp),
        )
    }
}

/** [trackBrush] dipakai slider warna: seluruh jalur digambar dengan gradasi itu. */
@Composable
fun AuroraSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: () -> Unit = {},
    activeColor: Color = AuroraBlue,
    trackBrush: Brush? = null,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val isLtr by rememberUpdatedState(LocalLayoutDirection.current == LayoutDirection.Ltr)
    val start = valueRange.start
    val end = valueRange.endInclusive.coerceAtLeast(start + 0.0001f)
    val range = start..end
    fun snap(v: Float): Float {
        if (steps <= 0) return v.coerceIn(range)
        val gap = (end - start) / (steps + 1)
        return (start + Math.round((v - start) / gap) * gap).coerceIn(range)
    }
    val trackBackdrop = rememberLayerBackdrop()
    val backdrop = rememberCanvasBackdrop(Color.White)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .alpha(if (enabled) 1f else 0.5f)
            // Hanya mengamati sentuhan (tidak memakan), supaya panel bisa dibuat tembus.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val peek = com.hoisly.launcher.ui.widgets.PanelPeek.touching
                    peek.intValue++
                    try {
                        while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) Unit
                    } finally {
                        peek.intValue--
                    }
                }
            }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(current.coerceIn(range), range, steps)
                if (enabled) setProgress { change(snap(it)); finished(); true } else disabled()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth by rememberUpdatedState(constraints.maxWidth.toFloat())
        val scope = rememberCoroutineScope()
        var didDrag by remember { mutableStateOf(false) }
        var raw by remember { mutableFloatStateOf(value) }
        val anim = remember(scope, start, end, steps) {
            DampedDragAnimation(
                animationScope = scope,
                initialValue = current.coerceIn(range),
                valueRange = range,
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 1.5f,
                onDragStarted = { raw = targetValue },
                onDragStopped = {
                    if (didDrag) {
                        val v = snap(targetValue)
                        animateToValue(v)
                        change(v)
                        finished()
                    }
                    didDrag = false
                },
                onDrag = { _, amount ->
                    if (!didDrag) didDrag = amount.x != 0f
                    val delta = (end - start) * (amount.x / trackWidth) * if (isLtr) 1f else -1f
                    raw = (raw + delta).coerceIn(range)
                    updateValue(snap(raw))
                    change(snap(raw))
                },
                consumeGestures = true,
                horizontalDragOnly = true,
            )
        }
        LaunchedEffect(anim) {
            snapshotFlow { current }.collect { if (anim.targetValue != it) anim.updateValue(it) }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .pointerInput(anim, enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { pos ->
                        val f = (pos.x / size.width).let { if (isLtr) it else 1f - it }
                        val v = snap(start + (end - start) * f)
                        anim.animateToValue(v)
                        change(v)
                        finished()
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.layerBackdrop(trackBackdrop)) {
                Box(
                    Modifier.fillMaxWidth().height(if (trackBrush != null) 14.dp else 6.dp).clip(Capsule)
                        .then(if (trackBrush != null) Modifier.background(trackBrush) else Modifier.background(SliderRest)),
                )
                if (trackBrush == null) {
                    Box(
                        Modifier.fillMaxWidth().height(6.dp).clip(Capsule).drawBehind {
                            val w = size.width * anim.progress.coerceIn(0f, 1f)
                            drawRect(
                                activeColor,
                                topLeft = androidx.compose.ui.geometry.Offset(if (isLtr) 0f else size.width - w, 0f),
                                size = androidx.compose.ui.geometry.Size(w, size.height),
                            )
                        },
                    )
                }
            }
        }
        Box(
            Modifier
                .graphicsLayer {
                    val x = (-size.width / 2f + trackWidth * anim.progress)
                        .coerceIn(-size.width / 4f, trackWidth - size.width * 3f / 4f)
                    translationX = if (isLtr) x else -x
                }
                .then(if (enabled) anim.modifier else Modifier)
                .drawBackdrop(
                    backdrop = rememberBackdrop(trackBackdrop) { draw -> draw() },
                    shape = { Capsule },
                    effects = {
                        val p = anim.pressProgress
                        lens(6.dp.toPx() + 4.dp.toPx() * p, 8.dp.toPx() + 6.dp.toPx() * p, chromaticAberration = true)
                    },
                    highlight = {
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = 1f,
                        )
                    },
                    shadow = { Shadow(radius = 6.dp, color = Color.Black.copy(alpha = 0.15f)) },
                    innerShadow = { InnerShadow(radius = 4.dp * anim.pressProgress, alpha = anim.pressProgress) },
                    layerBlock = {
                        scaleX = anim.scaleX
                        scaleY = anim.scaleY
                        val v = anim.velocity / 10f
                        scaleX /= 1f - (v * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (v * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = { drawRect(Color.White.copy(alpha = 0.16f * (1f - anim.pressProgress))) },
                )
                .size(38.dp, 24.dp),
        )
    }
}
