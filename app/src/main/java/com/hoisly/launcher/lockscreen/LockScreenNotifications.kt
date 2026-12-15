package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.NotifItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CardShape = RoundedCornerShape(22.dp)

/**
 * Everything between the battery widget and the bottom controls, in one scrolling list:
 * the music widget (only while music plays, fading in/out like the preset) and the notifications.
 *
 * Notifications are an iOS stack: collapsed, the newest card sits on top with up to two cards
 * peeking out underneath; tap the stack (or "● N Notification") to spread it into a scrolling
 * list. While scrolling, cards that slide under the top edge shrink and fade, like iOS.
 * Every card's background is the wallpaper blurred behind it.
 */
@Composable
fun LockFeed(
    media: MediaItem?,
    notifications: List<NotifItem>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    notificationStyle: String = "glass",
    onMusicExpand: (() -> Unit)? = null,
    onSwipeUp: (() -> Unit)? = null,
    musicArtAlpha: Float = 1f,
    onMusicArtBounds: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    val fadePx = 28.dp
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { clip = false }
            .pointerInput(onSwipeUp, expanded) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragEnd = { if (total < -42.dp.toPx()) onSwipeUp?.invoke(); total = 0f },
                    onDragCancel = { total = 0f },
                    onVerticalDrag = { change, amount -> total += amount },
                )
            },
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        flingBehavior = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (media != null && media.playing) {
            // Like the preset: the music widget exists only while something is playing, and fades.
            item(key = "music", contentType = "music") {
                LockMusicWidget(media, Modifier.animateItem().scrollEdgeEffect(listState, "music"), onArtClick = onMusicExpand, artAlpha = musicArtAlpha, onArtBounds = onMusicArtBounds)
            }
        }
        if (notifications.isEmpty()) return@LazyColumn
        if (!expanded) {
            item(key = "stack") {
                CollapsedStack(notifications, onExpand = { onExpandedChange(true) }, compact = notificationStyle == "compact", modifier = Modifier.animateItem().scrollEdgeEffect(listState, "stack"))
            }
        } else {
            item(key = "header") {
                Row(Modifier.fillMaxWidth().animateItem().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Notification Center", color = Color.White, modifier = Modifier.weight(1f), style = TextStyle(fontFamily = LockRoundedFont, fontSize = 19.sp, fontWeight = FontWeight.SemiBold))
                    Text("Show less", color = Color.White, modifier = Modifier.wallpaperGlass(RoundedCornerShape(50), tint = Color.White.copy(alpha = 0.15f)).clickable { onExpandedChange(false) }.padding(horizontal = 14.dp, vertical = 7.dp), style = TextStyle(fontFamily = LockRoundedFont, fontSize = 14.sp))
                }
            }
            items(notifications, key = { it.key }, contentType = { "notif" }) { n ->
                NotificationCard(n, Modifier.animateItem(fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow)).scrollEdgeEffect(listState, n.key), compact = notificationStyle == "compact")
            }
        }
    }
}

/** iOS: a card shrinks and fades as it scrolls under the top edge of the list. */
private fun Modifier.scrollEdgeEffect(state: LazyListState, key: Any): Modifier = graphicsLayer {
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return@graphicsLayer
    val hidden = (state.layoutInfo.viewportStartOffset - info.offset).toFloat()
    if (hidden > 0f && info.size > 0) {
        val t = (hidden / (info.size * 0.8f)).coerceIn(0f, 1f)
        val s = 1f - 0.10f * t
        scaleX = s; scaleY = s
        alpha = 1f - t * t
        translationY = hidden * 0.18f
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
    }
}

@Composable
private fun CollapsedStack(items: List<NotifItem>, onExpand: () -> Unit, compact: Boolean, modifier: Modifier = Modifier) {
    val behind = (items.size - 1).coerceAtMost(2)
    Box(modifier.fillMaxWidth().padding(bottom = (behind * 9).dp).clickable(onClick = onExpand)) {
        // Ghost cards under the top one, each a bit narrower and lower, like the iOS stack.
        for (i in behind downTo 1) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        translationY = (i * 7).dp.toPx()
                        val s = 1f - 0.055f * i
                        scaleX = s
                        alpha = 0.62f - 0.08f * i
                    }
                    .wallpaperGlass(CardShape, tint = Color.Black.copy(alpha = 0.12f + 0.025f * i), border = Color.White.copy(alpha = 0.14f)),
            )
        }
        NotificationCard(items.first(), onClick = onExpand, extraCount = items.size - 1, compact = compact)
    }
}

@Composable
fun NotificationCard(item: NotifItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, extraCount: Int = 0, compact: Boolean = false) {
    val shape = if (compact) RoundedCornerShape(14.dp) else CardShape
    // Compact changes density only. Every notification still uses the shared Hiosly glass
    // renderer, so switching to Liquid never leaves a plain opaque card behind.
    val cardSurface = Modifier.wallpaperGlass(
        shape,
        tint = Color.Black.copy(alpha = if (compact) 0.055f else 0.075f),
        border = Color.White.copy(alpha = if (compact) 0.16f else 0.20f),
    )
    Row(
        modifier.fillMaxWidth().then(cardSurface)
            .clickable { if (onClick != null) onClick() else runCatching { item.contentIntent?.send() } }
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 9.dp else 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val icon = item.appIcon
        if (icon != null) Image(icon, null, Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)))
        else Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { item.header.ifBlank { "Notification" } }, color = Color.White, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(6.dp))
                Text(relativeTime(item.time), color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            val body = item.text.ifBlank { item.header }
            if (body.isNotBlank()) Text(body, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (extraCount > 0) Text("$extraCount more notifications", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

private fun relativeTime(time: Long): String {
    val diff = System.currentTimeMillis() - time
    val minutes = diff / 60_000L
    return when {
        time <= 0L -> ""
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 6 * 60 -> "${minutes / 60}h ago"
        else -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(time))
    }
}
