package com.hoisly.launcher.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import kotlinx.coroutines.delay

/** Writing speed: a gentle start and a long soft landing, like a pen settling. */
private val WriteEasing = CubicBezierEasing(0.42f, 0f, 0.3f, 1f)
private const val WRITE_MS = 2600
/** Nobody swiped: the word is left on screen this long (after it is written), then the flow moves on by itself. */
private const val IDLE_MS = 6000L
private const val HINT_DELAY_MS = 500L
private const val HINT_FADE_MS = 700
private const val EXIT_MS = 650
private val SwipeUpDistance = 64.dp
private const val EXIT_SCALE = 0.06f
private val ExitBlur = 18.dp
private val SideMargin = 40.dp

/**
 * The handwritten "hello" of the first launch, over the wallpaper: the white stroke of `onboarding_hello` is
 * written along its length, "swipe up to begin" appears under it, and a swipe up (or a tap) makes the word fade
 * out (alpha, scale, blur) before [onFinished]. Left alone it moves on after a few seconds. Every duration
 * follows the animator duration scale; with animations off the finished word is shown and [onFinished] is
 * called at once. Transparent: the wallpaper is the flow's own backdrop.
 */
@Composable
internal fun HelloScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val vector = ImageVector.vectorResource(R.drawable.onboarding_hello)
    val stroke = remember(vector) { vector.root.filterIsInstance<VectorPath>().single() }
    val path = remember(stroke) { stroke.pathData.toPath() }
    val measure = remember(path) { PathMeasure().apply { setPath(path, forceClosed = false) } }
    val written = remember { Animatable(0f) }
    val hint = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var leaving by remember { mutableStateOf(false) }

    // Writing, then the hint, then waiting for the swipe; `leaving` is raised by the gestures or by the idle timeout.
    LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) {
            written.snapTo(1f)
            leaving = true
        } else {
            written.animateTo(1f, tween(WRITE_MS, easing = WriteEasing))
            delay((HINT_DELAY_MS * scale).toLong())
            hint.animateTo(1f, tween(HINT_FADE_MS))
            delay((IDLE_MS * scale).toLong())
            leaving = true
        }
    }
    // Leaving: the word dissolves, then the next step takes over (once).
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) exit.snapTo(1f) else exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        finish()
    }

    val description = stringResource(R.string.onboarding_hello_description)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { leaving = true } }
            .pointerInput(Unit) {
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { travelled = 0f },
                    onVerticalDrag = { _, dy ->
                        travelled += dy
                        if (travelled < -SwipeUpDistance.toPx()) leaving = true
                    },
                )
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .padding(horizontal = SideMargin)
                .fillMaxWidth()
                .aspectRatio(vector.viewportWidth / vector.viewportHeight)
                .graphicsLayer {
                    // Layer properties only: the exit never recomposes.
                    val e = exit.value
                    alpha = 1f - e
                    scaleX = 1f + EXIT_SCALE * e
                    scaleY = 1f + EXIT_SCALE * e
                    val blur = ExitBlur.toPx() * e
                    renderEffect = if (blur > 0f) BlurEffect(blur, blur) else null
                }
                .drawWithCache {
                    val viewportScale = size.width / vector.viewportWidth
                    val segment = Path()
                    val style = Stroke(width = stroke.strokeLineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        val drawn = written.value
                        if (drawn <= 0f) return@onDrawBehind
                        segment.reset()
                        measure.getSegment(0f, measure.length * drawn, segment, startWithMoveTo = true)
                        scale(viewportScale, viewportScale, pivot = Offset.Zero) {
                            drawPath(segment, Color.White, style = style)
                        }
                    }
                },
        )
        Text(
            stringResource(R.string.onboarding_hello_hint),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 48.dp)
                .graphicsLayer { alpha = hint.value * (1f - exit.value) },
        )
    }
}
