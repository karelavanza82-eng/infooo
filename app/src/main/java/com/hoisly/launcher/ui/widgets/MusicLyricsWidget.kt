package com.hoisly.launcher.ui.widgets

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.akira.island.core.LyricLine
import com.akira.island.lyrics.FoundLyrics
import com.akira.island.lyrics.LyricsRepo
import com.hoisly.launcher.R
import com.hoisly.launcher.panels.control.NowPlaying
import kotlinx.coroutines.delay

private val LyricFont = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))
private val CoverSize = 102.dp

/** Lyrics reach the screen slightly early, so a line has settled by the time it is sung. */
private const val LYRIC_LEAD_MS = 250L
private const val LINES_BEFORE = 2
private const val LINES_AFTER = 6

/** Wide Now Playing widget: album cover with song and artist under it on the left, live lyrics on the right. */
@Composable
internal fun MusicLyricsWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val ink = LocalWidgetForeground.current
    val isPlaying = rememberEffectivePlaying(playing)
    val density = LocalDensity.current

    // The card is a fixed design size: the system font size must not push text out of it.
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
        Row(Modifier.fillMaxSize().padding(14.dp)) {
            Column(Modifier.width(CoverSize).fillMaxHeight()) {
                Box(Modifier.size(CoverSize)) {
                    Cover(playing?.artwork, CoverSize, 10.dp)
                    if (playing != null) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).padding(5.dp).size(24.dp)
                                .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    playing?.title ?: stringResource(if (music.access) R.string.widget_music_idle else R.string.widget_music_allow),
                    color = ink, fontSize = 13.sp, lineHeight = 17.sp, fontFamily = LyricFont, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    playing?.artist.orEmpty(), color = ink.copy(alpha = 0.6f), fontSize = 12.sp, lineHeight = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f).fillMaxHeight()) {
                if (playing != null) key(playing.title, playing.artist) { LyricsPane(playing, isPlaying) }
                else PlayerMark(null, ink, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

/** null = still searching; an empty list = nothing found. */
@Composable
private fun LyricsPane(playing: NowPlaying, isPlaying: Boolean) {
    val found by produceState<FoundLyrics?>(null, playing.durationMs) {
        value = LyricsRepo.find(playing.title, playing.artist.orEmpty(), null, playing.durationMs)
            ?: FoundLyrics(emptyList(), false)
    }
    val indonesian = currentLocale().language.let { it == "in" || it == "id" }
    val lyrics = found
    when {
        lyrics == null -> Message(if (indonesian) "Mencari lirik…" else "Finding lyrics…")
        lyrics.lines.isEmpty() -> Message(if (indonesian) "Lirik tidak tersedia" else "No lyrics")
        else -> {
            val current = rememberLineIndex(playing, lyrics, isPlaying)
            LyricLines(lyrics.lines, current, lyrics.synced)
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        Text(text, color = LocalWidgetForeground.current.copy(alpha = 0.45f), fontSize = 17.sp, fontFamily = LyricFont)
    }
}

/** Index of the line being sung (-1 during the intro). Recomposes only when the line changes. */
@Composable
private fun rememberLineIndex(playing: NowPlaying, lyrics: FoundLyrics, isPlaying: Boolean): Int {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val index = remember(lyrics) { mutableIntStateOf(-1) }
    var line by index
    // Unsynced text has no clock, so it stays still.
    LaunchedEffect(playing, lyrics, isPlaying, lifecycle) {
        if (!lyrics.synced) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val position = playing.positionMs() + LYRIC_LEAD_MS
                line = lyrics.lines.indexOfLast { it.timeMs <= position }
                delay(80)
            }
        }
    }
    return line
}

/**
 * Apple Music style lines: the sung one is sharp and solid at the top, the others are dim and softly blurred. On a
 * line change every line springs to its new place, the lower ones a little slower, which gives the iOS ripple.
 */
@Composable
private fun LyricLines(lines: List<LyricLine>, current: Int, synced: Boolean) {
    val ink = LocalWidgetForeground.current
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = LyricFont, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            // Lines dissolve at the top and bottom edges instead of being cut.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.12f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        val width = constraints.maxWidth
        val anchor = constraints.maxHeight * 0.2f
        val gap = with(LocalDensity.current) { 9.dp.toPx() }
        val focus = current.coerceAtLeast(0)
        val first = (focus - LINES_BEFORE).coerceAtLeast(0)
        val last = (focus + LINES_AFTER).coerceAtMost(lines.lastIndex)

        // Heights are measured up front, so every line knows its target before it is first drawn.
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
                val offset by animateFloatAsState(targets[i - first], spring(dampingRatio = 0.86f, stiffness = stiffness, visibilityThreshold = 0.5f), label = "lyricY")
                val alpha by animateFloatAsState(
                    when { !synced -> 0.75f; active -> 1f; distance < 0 -> 0.2f; else -> 0.38f },
                    tween(360), label = "lyricAlpha",
                )
                val scale by animateFloatAsState(if (active || !synced) 1f else 0.95f, spring(0.8f, Spring.StiffnessLow), label = "lyricScale")
                val softness by animateDpAsState(
                    if (active || !synced) 0.dp else (0.5f + 0.5f * kotlin.math.abs(distance)).coerceAtMost(2.5f).dp,
                    tween(360), label = "lyricBlur",
                )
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
                        .blur(softness, BlurredEdgeTreatment.Unbounded),
                    color = ink, style = style, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
