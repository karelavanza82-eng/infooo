package com.hoisly.launcher.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Writing speed: a gentle start and a long soft landing, like a pen settling. */
private val WriteEasing = CubicBezierEasing(0.42f, 0f, 0.3f, 1f)
private const val WRITE_MS = 2400
private const val HOLD_WRITTEN_MS = 900L
private const val WRITTEN_FADE_MS = 520
private const val HINT_DELAY_MS = 600L
private const val HINT_FADE_MS = 700
private const val GREETING_HOLD_MS = 950L
private const val GREETING_OUT_MS = 460
private const val EXIT_MS = 650
private const val EXIT_SCALE = 0.08f
private val SwipeUpDistance = 72.dp
private val ExitBlur = 20.dp
private val SideMargin = 40.dp
private val GreetingBlur = 22.dp

/** One greeting of the cycle; Latin ones are set in a script face like the handwritten first word. */
private data class Greeting(val text: String, val script: Boolean = false)

/**
 * The words the setup says "hello" in, one after the other (data, not interface text: every one of them is
 * written in its own language on purpose, like the first screen of an iPhone).
 */
private val Greetings = listOf(
    Greeting("hola", script = true),
    Greeting("bonjour", script = true),
    Greeting("你好"),
    Greeting("halo", script = true),
    Greeting("こんにちは"),
    Greeting("ciao", script = true),
    Greeting("안녕하세요"),
    Greeting("hallo", script = true),
    Greeting("Привет"),
    Greeting("olá", script = true),
    Greeting("नमस्ते"),
    Greeting("merhaba", script = true),
    Greeting("مرحبا"),
    Greeting("hello", script = true),
)

/**
 * The first screen of the setup, like an iPhone's: the handwritten "hello" is written on black with a soft
 * gold light, then dissolves into "hello" in other languages, one after another (blur, scale and a small
 * spring). "Swipe up to begin" waits at the bottom; the word follows the finger and, once pulled far
 * enough, flies off (alpha, scale, blur) before [onFinished]. A tap does the same. Left alone it simply keeps
 * saying hello (no auto-advance). Every duration follows the animator duration scale; with animations off the
 * written word is shown and [onFinished] waits for the swipe. Transparent: the backdrop is the flow's own.
 */
@Composable
internal fun HelloScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val vector = ImageVector.vectorResource(R.drawable.onboarding_hello)
    val stroke = remember(vector) { vector.root.filterIsInstance<VectorPath>().single() }
    val path = remember(stroke) { stroke.pathData.toPath() }
    val measure = remember(path) { PathMeasure().apply { setPath(path, forceClosed = false) } }
    val written = remember { Animatable(0f) }
    val writtenAlpha = remember { Animatable(1f) }
    val hint = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val greetingShow = remember { Animatable(0f) }
    var greeting by remember { mutableStateOf(Greetings.first()) }
    var leaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Writing, then the hint and the cycle of languages; they stop when `leaving` is raised.
    LaunchedEffect(Unit) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) {
            written.snapTo(1f)
            hint.snapTo(1f)
            return@LaunchedEffect
        }
        launch {
            delay((HINT_DELAY_MS * scale).toLong())
            hint.animateTo(1f, tween(HINT_FADE_MS))
        }
        written.animateTo(1f, tween(WRITE_MS, easing = WriteEasing))
        delay((HOLD_WRITTEN_MS * scale).toLong())
        writtenAlpha.animateTo(0f, tween(WRITTEN_FADE_MS))
        var i = 0
        while (true) {
            greeting = Greetings[i % Greetings.size]
            greetingShow.snapTo(0f)
            greetingShow.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 110f))
            delay((GREETING_HOLD_MS * scale).toLong())
            greetingShow.animateTo(0f, tween(GREETING_OUT_MS, easing = LinearEasing))
            i++
        }
    }
    // Leaving: the word flies off, then the next step takes over (once).
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) exit.snapTo(1f) else exit.animateTo(1f, tween(EXIT_MS, easing = FastOutSlowInEasing))
        finish()
    }

    val description = stringResource(R.string.onboarding_hello_description)
    val bob = rememberInfiniteTransition(label = "helloHint")
    val bobY by bob.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "helloHintBob",
    )

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { leaving = true } }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (drag.value < -SwipeUpDistance.toPx()) leaving = true
                        else scope.launch { drag.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) } },
                    onVerticalDrag = { _, dy -> scope.launch { drag.snapTo((drag.value + dy).coerceAtMost(0f)) } },
                )
            }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // The word, handwritten first and spoken in other languages after it. Layer properties only.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = SideMargin)
                .graphicsLayer {
                    val e = exit.value
                    alpha = 1f - e
                    translationY = drag.value * 0.55f - e * 160.dp.toPx()
                    scaleX = 1f + EXIT_SCALE * e
                    scaleY = 1f + EXIT_SCALE * e
                    val blur = ExitBlur.toPx() * e
                    renderEffect = if (blur > 0f) BlurEffect(blur, blur) else null
                },
            contentAlignment = Alignment.Center,
        ) {
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(vector.viewportWidth / vector.viewportHeight)
                    .graphicsLayer { alpha = writtenAlpha.value }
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
                greeting.text,
                color = Color.White,
                fontSize = if (greeting.script) 84.sp else 64.sp,
                fontFamily = if (greeting.script) FontFamily.Cursive else FontFamily.Default,
                fontWeight = if (greeting.script) FontWeight.Normal else FontWeight.Light,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val s = greetingShow.value
                    alpha = s.coerceIn(0f, 1f)
                    val pop = 0.88f + 0.12f * s
                    scaleX = pop
                    scaleY = pop
                    val blur = GreetingBlur.toPx() * (1f - s.coerceIn(0f, 1f))
                    renderEffect = if (blur > 0.5f) BlurEffect(blur, blur) else null
                },
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 44.dp)
                .graphicsLayer {
                    alpha = hint.value * (1f - exit.value)
                    translationY = drag.value * 0.25f
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.graphicsLayer { translationY = -bobY * 8.dp.toPx() },
            )
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(R.string.onboarding_hello_hint),
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
