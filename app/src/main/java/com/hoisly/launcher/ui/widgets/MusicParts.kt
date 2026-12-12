package com.hoisly.launcher.ui.widgets

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.LyricLine
import com.akira.island.lyrics.FoundLyrics
import com.akira.island.lyrics.LyricsRepo
import com.hoisly.launcher.panels.control.NowPlaying
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Play / pause as the user expects it: what they just pressed shows at once, the player's own answer replaces it later. */
@Composable
internal fun rememberEffectivePlaying(playing: NowPlaying?): Boolean {
    val expected by MediaWidgetBridge.expectPlaying.collectAsState()
    val e = expected
    return if (e != null && SystemClock.uptimeMillis() - e.second < 1500L) e.first else playing?.playing == true
}

// region Album + vinyl

/**
 * The big cover and, behind it, a vinyl record. Playing: the cover is full size with a soft shadow, the record slides out to
 * the right and spins. Paused: the cover shrinks a little (springy), the record slides back in and stops where it is.
 * A new song cross-fades the cover.
 */
@Composable
internal fun AlbumWithVinyl(art: ImageBitmap?, trackKey: String?, playing: Boolean, coverSize: Dp, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(
        if (playing) 1f else 0.88f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "coverScale",
    )
    val slide by animateFloatAsState(
        if (playing) 1f else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "vinylSlide",
    )
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) {
            val start = angle.value % 360f
            angle.snapTo(start)
            angle.animateTo(start + 360f, tween(6500, easing = LinearEasing))
        }
    }
    val reach = coverSize * 0.46f
    Box(modifier.width(coverSize + reach).height(coverSize)) {
        // Record, behind the cover.
        Box(
            Modifier
                .size(coverSize * 0.94f)
                .align(Alignment.CenterStart)
                .graphicsLayer {
                    translationX = ((coverSize * 0.06f + reach) * slide).toPx()
                    rotationZ = angle.value
                    alpha = 0.35f + 0.65f * slide
                },
        ) { VinylDisc(art, Modifier.fillMaxSize()) }
        // Cover, in front.
        Box(
            Modifier
                .size(coverSize)
                .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0.5f, 0.5f) }
                .shadow(if (playing) 10.dp else 3.dp, RoundedCornerShape(coverSize * 0.14f), clip = false)
                .clip(RoundedCornerShape(coverSize * 0.14f))
                .background(Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = trackKey to art, animationSpec = tween(320), label = "cover") { (_, image) ->
                if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(coverSize * 0.4f))
            }
        }
    }
}

/** A record: black vinyl, fine grooves, a sheen, and the album cover as its centre label. */
@Composable
private fun VinylDisc(art: ImageBitmap?, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val c = center
        drawCircle(Color(0xFF0B0B0D), r, c)
        var g = r * 0.42f
        while (g < r * 0.97f) {
            drawCircle(Color.White.copy(alpha = 0.055f), g, c, style = Stroke(width = 0.8f))
            g += r * 0.045f
        }
        // Light catching the grooves.
        drawCircle(
            Brush.sweepGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent),
                center = c,
            ),
            r * 0.97f, c,
        )
        val label = r * 0.36f
        if (art != null) {
            val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c.x - label, c.y - label, c.x + label, c.y + label)) }
            clipPath(clip) {
                drawImage(art, dstOffset = IntOffset((c.x - label).roundToInt(), (c.y - label).roundToInt()), dstSize = IntSize((label * 2).roundToInt(), (label * 2).roundToInt()))
            }
        } else drawCircle(Color(0xFFB3261E), label, c)
        drawCircle(Color.Black.copy(alpha = 0.55f), r * 0.07f, c)
    }
}

// endregion

// region Buttons:  <   play / pause   >

/** `<`  play/pause  `>`. Each button bounces when pressed (see [MediaWidgetBridge.pulse]). The home screen decides what a tap does. */
@Composable
internal fun TransportRow(playing: Boolean, ink: Color, enabled: Boolean, modifier: Modifier = Modifier) {
    val pulse by MediaWidgetBridge.pulse.collectAsState()
    val alpha = if (enabled) 1f else 0.35f
    Row(modifier.graphicsLayer { this.alpha = alpha }, verticalAlignment = Alignment.CenterVertically) {
        PulseBox(MusicControl.Previous, pulse, Modifier.weight(1f).fillMaxHeight()) { Chevron(ink, left = true) }
        PulseBox(MusicControl.PlayPause, pulse, Modifier.weight(1f).fillMaxHeight()) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(ink.copy(alpha = 0.14f)).border(1.dp, ink.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(targetState = playing, animationSpec = tween(160), label = "playPause") { p ->
                    Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = ink, modifier = Modifier.size(22.dp))
                }
            }
        }
        PulseBox(MusicControl.Next, pulse, Modifier.weight(1f).fillMaxHeight()) { Chevron(ink, left = false) }
    }
}

@Composable
private fun PulseBox(control: MusicControl, pulse: MusicPulse?, modifier: Modifier, content: @Composable () -> Unit) {
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(pulse) {
        if (pulse != null && pulse.control == control && SystemClock.uptimeMillis() - pulse.stamp < 400L) {
            bounce.snapTo(0.72f)
            bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }
    Box(modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }, contentAlignment = Alignment.Center) { content() }
}

/** A thin rounded `<` or `>`. */
@Composable
private fun Chevron(ink: Color, left: Boolean) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (left) { moveTo(w * 0.62f, h * 0.18f); lineTo(w * 0.30f, h * 0.50f); lineTo(w * 0.62f, h * 0.82f) }
            else { moveTo(w * 0.38f, h * 0.18f); lineTo(w * 0.70f, h * 0.50f); lineTo(w * 0.38f, h * 0.82f) }
        }
        drawPath(path, ink, style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// endregion

// region Lyrics

/** Lyrics of the song, found once per song off the main thread (LyricsRepo caches them). Null while loading or when none exist. */
@Composable
internal fun rememberLyrics(playing: NowPlaying?): FoundLyrics? {
    val found by produceState<FoundLyrics?>(null, playing?.title, playing?.artist) {
        value = null
        val now = playing ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { LyricsRepo.find(now.title, now.artist.orEmpty(), null, now.durationMs) }.getOrNull()
        }
    }
    return found
}

/**
 * Index of the line being sung. The real position is read about 8 times a second and only the INDEX is kept, so the widget
 * recomposes once per line, not once per tick. The line changes [LEAD_MS] early so the roll finishes as the words start.
 */
@Composable
internal fun rememberLineIndex(playing: NowPlaying?, lyrics: FoundLyrics?, active: Boolean): Int {
    val synced = lyrics?.synced == true
    val index by produceState(0, playing?.title, lyrics, active) {
        if (!synced || lyrics == null) { value = 0; return@produceState }
        while (true) {
            val position = playing?.positionMs() ?: 0L
            val next = lyrics.lines.indexOfLast { it.timeMs <= position + LEAD_MS }.coerceAtLeast(0)
            if (next != value) value = next
            delay(if (active) 120L else 400L)
        }
    }
    return index
}

private const val LEAD_MS = 280L

/**
 * Lyrics that ROLL: the current line is big, bright and bold, the others are smaller and fainter, and when the song moves
 * on the whole column glides up with a spring while the lines grow / fade into place (no jump, no flat swap).
 * [anchor] is where the current line rests, as a share of the height (0.5 = middle).
 */
@Composable
internal fun RollingLyrics(
    lines: List<LyricLine>,
    index: Int,
    ink: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 17.sp,
    slot: Dp = 38.dp,
    anchor: Float = 0.34f,
) {
    val roll by animateFloatAsState(
        index.toFloat(),
        spring(dampingRatio = 0.82f, stiffness = 160f),
        label = "lyricRoll",
    )
    BoxWithConstraints(modifier.clip(RoundedCornerShape(2.dp))) {
        val heightPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxHeight.toPx() }
        val slotPx = with(androidx.compose.ui.platform.LocalDensity.current) { slot.toPx() }
        val from = (index - 2).coerceAtLeast(0)
        val to = (index + 4).coerceAtMost(lines.lastIndex)
        for (i in from..to) {
            val text = lines[i].text.ifBlank { "♪" }
            Box(
                Modifier
                    .requiredSize(maxWidth, slot)
                    .offset { IntOffset(0, (heightPx * anchor + (i - roll) * slotPx - slotPx / 2f).roundToInt()) }
                    .graphicsLayer {
                        val d = abs(i - roll)
                        val near = 1f - min(d, 1f)                      // 1 on the current line, 0 one line away
                        scaleX = 0.84f + 0.16f * near
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        // Fainter the further away, and fading out at the edges of the window.
                        alpha = (0.34f + 0.66f * near) * (1f - (min(d, 3.2f) - 1f).coerceAtLeast(0f) * 0.32f)
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text, color = ink, fontSize = fontSize, fontWeight = FontWeight.Bold,
                    lineHeight = fontSize * 1.14f, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// endregion
