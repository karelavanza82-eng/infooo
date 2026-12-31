package com.hoisly.launcher.lockscreen

import org.iosclone.keyboard.theme.ccEdge
import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.MediaRepo
import kotlinx.coroutines.delay
import android.os.SystemClock

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * The video's player: the small cover MORPHS (position, size, corner radius all interpolated by [t], a spring 0..1)
 * into a big cover; the big clock/date fade out and a one-line clock fades in at the top; the wallpaper blur is
 * drawn by the root with the same [t]. Tapping the cover or the empty area shrinks it back.
 */
@Composable
fun LockMusicFull(
    t: Float,
    item: MediaItem?,
    smallArt: Rect,
    clockText: String,
    dateText: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (item == null || t <= 0.001f || smallArt.isEmpty) return
    var now by remember(item.key) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.key, item.playing) {
        while (item.playing) { now = SystemClock.elapsedRealtime(); delay(500L) }
    }
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier.fillMaxSize()
            .pointerInput(Unit) {
                var pull = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { _, amount -> if (amount > 0f) pull += amount },
                    onDragEnd = { if (pull > 72.dp.toPx()) onClose(); pull = 0f },
                    onDragCancel = { pull = 0f },
                )
            }
            .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = t > 0.5f,
            onClick = onClose,
        ),
    ) {
        val screenW = with(density) { maxWidth.toPx() }
        val margin = with(density) { 26.dp.toPx() }
        val topY = with(density) { 104.dp.toPx() }
        val gap = with(density) { 14.dp.toPx() }
        // Expanded artwork is sized from the available screen, not from the old mini-player
        // position. This lets the album cover become the dominant visual in the reference.
        val screenH = with(density) { maxHeight.toPx() }
        val bigSize = minOf(screenW - 2 * margin, screenH * 0.39f).coerceAtLeast(smallArt.width)
        val bigX = (screenW - bigSize) / 2f
        val x = lerpF(smallArt.left, bigX, t)
        val y = lerpF(smallArt.top, topY, t)
        val size = lerpF(smallArt.width, bigSize, t).coerceAtLeast(1f)
        val radius = lerpF(13f, 30f, t.coerceIn(0f, 1f)).dp
        val alpha = ((t - 0.20f) / 0.80f).coerceIn(0f, 1f)

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.systemBars).padding(top = 40.dp)
                .graphicsLayer { this.alpha = alpha },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(clockText, color = Color.White, style = TextStyle(fontFamily = LockSfBold, fontSize = 26.sp))
            Box(Modifier.padding(horizontal = 12.dp).size(width = 1.dp, height = 22.dp).background(Color.White.copy(alpha = 0.5f)))
            Text(dateText, color = Color.White.copy(alpha = 0.85f), style = TextStyle(fontFamily = LockSfBold, fontSize = 17.sp))
        }

        Box(
            Modifier.offset { IntOffset(x.toInt(), y.toInt()) }
                .size(with(density) { size.toDp() })
                .graphicsLayer { shadowElevation = 28f * t; shape = RoundedCornerShape(radius); clip = true }
                .clip(RoundedCornerShape(radius))
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(enabled = t > 0.7f, onClick = onClose),
        ) {
            item.art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }

        // The expanded player content fades/slides in after the cover reaches its large position.
        val top = y + size + with(density) { 18.dp.toPx() }
        Column(
            Modifier.offset { IntOffset(0, top.toInt()) }
                .fillMaxWidth().height(with(density) { (screenH - top).coerceAtLeast(1f).toDp() }).padding(horizontal = 26.dp)
                .graphicsLayer { this.alpha = alpha; translationY = (1f - alpha) * 28.dp.toPx() },
        ) {
            // iOS panel: a light veil over the blurred artwork, so it always takes the album's own colours.
            Column(
                Modifier.fillMaxWidth().clip(iosCorner(28.dp))
                    .background(Color.White.copy(alpha = 0.13f))
                    .ccEdge(iosCorner(28.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
            ) {
                val title = item.title.replace(noise, "").trim().ifBlank { "Now Playing" }
                Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfBold, fontSize = 18.sp, fontWeight = FontWeight.Bold))
                Text(item.artist.ifBlank { item.pkg }, color = Color.White.copy(alpha = 0.6f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = LockSfBold, fontSize = 16.sp))
                Spacer(Modifier.height(14.dp))
                val duration = item.duration.coerceAtLeast(0L)
                val position = item.positionAt(now).coerceIn(0L, if (duration > 0L) duration else Long.MAX_VALUE)
                val fraction = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
                    Box(Modifier.fillMaxWidth(fraction).height(7.dp).background(Color.White.copy(alpha = 0.85f)))
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(playerTime(position), color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                    Text("-${playerTime((duration - position).coerceAtLeast(0L))}", color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    PlayerControl(Icons.Rounded.FastRewind, 38.dp) { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) }
                    PlayerControl(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 48.dp, prominent = true) {
                        MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
                    }
                    PlayerControl(Icons.Rounded.FastForward, 38.dp) { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) }
                }
            }
            if (t > 0.6f) LockLyrics(item, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun PlayerControl(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, prominent: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(if (prominent) 68.dp else 54.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size))
    }
}

private fun playerTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60L, total % 60L)
}
