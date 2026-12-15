package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem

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
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = t > 0.5f, onClick = onClose),
    ) {
        val screenW = with(density) { maxWidth.toPx() }
        val margin = with(density) { 22.dp.toPx() }
        val topY = with(density) { 104.dp.toPx() }
        val gap = with(density) { 16.dp.toPx() }
        val bigSize = minOf(screenW - 2 * margin, smallArt.top - topY - gap).coerceAtLeast(smallArt.width)
        val bigX = (screenW - bigSize) / 2f
        val x = lerpF(smallArt.left, bigX, t)
        val y = lerpF(smallArt.top, topY, t)
        val size = lerpF(smallArt.width, bigSize, t).coerceAtLeast(1f)
        val radius = lerpF(13f, 28f, t.coerceIn(0f, 1f)).dp
        // One-line clock (video: "23:45 | Th 7 21 thg 11").
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.systemBars).padding(top = 18.dp)
                .graphicsLayer { alpha = ((t - 0.25f) / 0.75f).coerceIn(0f, 1f) },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(clockText, color = Color.White, style = TextStyle(fontFamily = LockSfBold, fontSize = 26.sp))
            Box(Modifier.padding(horizontal = 12.dp).size(width = 1.dp, height = 22.dp).background(Color.White.copy(alpha = 0.5f)))
            Text(dateText, color = Color.White.copy(alpha = 0.8f), style = TextStyle(fontFamily = LockSfBold, fontSize = 18.sp))
        }
        Box(
            Modifier.offset { IntOffset(x.toInt(), y.toInt()) }
                .size(with(density) { size.toDp() })
                .graphicsLayer { shadowElevation = 24f * t; shape = RoundedCornerShape(radius); clip = true }
                .clip(RoundedCornerShape(radius))
                .background(Color.White.copy(alpha = 0.16f))
                .clickable(onClick = onClose),
        ) {
            item.art?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}
