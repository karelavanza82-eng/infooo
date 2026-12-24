package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.R
import androidx.compose.ui.res.stringResource
import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.LyricLine
import com.akira.island.lyrics.FoundLyrics
import com.akira.island.lyrics.LyricsRepo
import kotlinx.coroutines.delay

private const val CC_LYRIC_LEAD_MS = 250L
private const val CC_LINES_BEFORE = 2
private const val CC_LINES_AFTER = 6

/**
 * Animated lyrics of the playing song for the big music tile, drawn under the artist name: the sung line is sharp and
 * solid at the top, the others are dim and softly blurred, and every line springs to its new place when the line
 * changes (the same look as the lyrics of the home-screen music widget). Fills the space it is given.
 */
@Composable
internal fun CcLyricsPane(item: MediaItem?, modifier: Modifier = Modifier) {
    if (item == null) { Box(modifier); return }
    key(item.title, item.artist) {
        val found by produceState<FoundLyrics?>(null, item.title, item.artist, item.duration) {
            value = LyricsRepo.find(item.title, item.artist, null, item.duration) ?: FoundLyrics(emptyList(), false)
        }
        val lyrics = found
        Box(modifier) {
            when {
                lyrics == null -> CcLyricMessage(stringResource(R.string.cc_lyrics_searching))
                lyrics.lines.isEmpty() -> CcLyricMessage(stringResource(R.string.cc_lyrics_none))
                else -> {
                    val current = rememberCcLineIndex(item, lyrics)
                    CcLyricLines(lyrics.lines, current, lyrics.synced)
                }
            }
        }
    }
}

@Composable
private fun CcLyricMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        Text(text, color = Color.White.copy(alpha = 0.4f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun rememberCcLineIndex(item: MediaItem, lyrics: FoundLyrics): Int {
    val index = remember(lyrics) { mutableIntStateOf(-1) }
    var line by index
    // Always read the newest player state inside the loop (seek, pause, resume), never the one the effect started with.
    val latest by androidx.compose.runtime.rememberUpdatedState(item)
    LaunchedEffect(lyrics, item.key) {
        if (!lyrics.synced) return@LaunchedEffect
        while (true) {
            val now = latest
            val position = now.positionAt(SystemClock.elapsedRealtime()) + CC_LYRIC_LEAD_MS
            val next = lyrics.lines.indexOfLast { it.timeMs <= position }
            if (next != line) line = next
            delay(40)
        }
    }
    return line
}

@Composable
private fun CcLyricLines(lines: List<LyricLine>, current: Int, synced: Boolean) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 25.sp)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.1f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        val width = constraints.maxWidth
        val anchor = constraints.maxHeight * 0.16f
        val gap = with(LocalDensity.current) { 10.dp.toPx() }
        val focus = current.coerceAtLeast(0)
        val first = (focus - CC_LINES_BEFORE).coerceAtLeast(0)
        val last = (focus + CC_LINES_AFTER).coerceAtMost(lines.lastIndex)

        val texts = (first..last).map { lines[it].text.ifBlank { "♪" } }
        val heights = remember(texts, width) {
            texts.map { measurer.measure(it, style, maxLines = 3, constraints = Constraints(maxWidth = width)).size.height.toFloat() }
        }
        val targets = FloatArray(heights.size)
        var y = anchor
        for (i in focus - first until heights.size) { targets[i] = y; y += heights[i] + gap }
        y = anchor
        for (i in focus - first - 1 downTo 0) { y -= heights[i] + gap; targets[i] = y }

        for (i in first..last) {
            key(i) {
                val distance = i - current
                val active = synced && distance == 0
                val stiffness = (170f - 24f * (i - focus).coerceAtLeast(0)).coerceAtLeast(55f)
                val offset by animateFloatAsState(targets[i - first], spring(dampingRatio = 0.86f, stiffness = stiffness, visibilityThreshold = 0.5f), label = "ccLyricY")
                val alpha by animateFloatAsState(
                    when { !synced -> 0.75f; active -> 1f; distance < 0 -> 0.2f; else -> 0.38f },
                    tween(360), label = "ccLyricAlpha",
                )
                val scale by animateFloatAsState(if (active || !synced) 1f else 0.95f, spring(0.8f, Spring.StiffnessLow), label = "ccLyricScale")
                val soft = if (active || !synced) 0.dp else (0.5f + 0.5f * kotlin.math.abs(distance)).coerceAtMost(2.5f).dp
                Text(
                    texts[i - first],
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .graphicsLayer {
                            translationY = offset
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            this.alpha = alpha
                        }
                        .blur(soft, BlurredEdgeTreatment.Unbounded),
                    color = Color.White, style = style, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
