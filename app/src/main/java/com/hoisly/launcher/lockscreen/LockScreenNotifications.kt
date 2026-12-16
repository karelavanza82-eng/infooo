package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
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

// Video-like motion: items glide with a soft, slightly bouncy spring instead of snapping.
private val FeedMoveSpec = spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.82f, stiffness = 320f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1))
private val FeedFadeSpec = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 260f)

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
    revealNotificationsDuringMusic: Boolean = false,
    onMusicExpand: (() -> Unit)? = null,
    musicArtAlpha: Float = 1f,
    onMusicArtBounds: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    // The LazyColumn fills the whole feed area and swallows vertical drags, so the spread / tuck gestures are
    // detected here from the scroll the list could NOT use:
    //  - collapsed: any upward swipe over the music / stack spreads ALL notifications (no tap needed);
    //  - spread: pulling down while the list is already at its top tucks them away again.
    val spreadGesture = remember(expanded, notifications.size) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var up = 0f
            var down = 0f
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (!expanded && notifications.size > 1 && available.y < 0f) {
                    up += -available.y
                    if (up > 60f) { up = 0f; onExpandedChange(true) }
                } else if (expanded && available.y > 0f) {
                    down += available.y
                    if (down > 90f) { down = 0f; onExpandedChange(false) }
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                up = 0f; down = 0f
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }
    LaunchedEffect(expanded) { if (!expanded) runCatching { listState.scrollToItem(0) } }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(spreadGesture)
            .graphicsLayer { clip = false },
        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
        flingBehavior = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(),
        verticalArrangement = if (expanded) Arrangement.spacedBy(8.dp) else Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        if (media != null && media.playing) {
            // Like the preset: the music widget exists only while something is playing, and fades.
            item(key = "music", contentType = "music") {
                LockMusicWidget(
                    media,
                    Modifier.animateItem(placementSpec = FeedMoveSpec).scrollEdgeEffect(listState, "music").graphicsLayer {
                        alpha = musicArtAlpha.coerceIn(0f, 1f)
                        val t = 1f - alpha
                        scaleX = 1f - 0.025f * t
                        scaleY = 1f - 0.025f * t
                        translationY = -18.dp.toPx() * t
                    },
                    onArtClick = onMusicExpand,
                    artAlpha = musicArtAlpha,
                    onArtBounds = onMusicArtBounds,
                )
            }
        }
        if (notifications.isEmpty()) return@LazyColumn
        // Like the video: the stack is always right under the music. Tap it to spread the list, then just scroll.
        if (!expanded) {
            item(key = "stack", contentType = "notification-stack") {
                CollapsedStack(
                    notifications,
                    onExpand = { onExpandedChange(true) },
                    compact = notificationStyle == "compact",
                    modifier = Modifier.animateItem(fadeInSpec = FeedFadeSpec, placementSpec = FeedMoveSpec).scrollEdgeEffect(listState, "stack"),
                )
            }
        } else {
            item(key = "header", contentType = "notification-header") {
                Row(Modifier.fillMaxWidth().animateItem().padding(horizontal = 4.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Notification Center", color = Color.White, modifier = Modifier.weight(1f), style = TextStyle(fontFamily = LockRoundedFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold))
                    Text(
                        "Show less", color = Color.White,
                        modifier = Modifier.wallpaperGlass(RoundedCornerShape(50), tint = Color.White.copy(alpha = 0.14f))
                            .clickable { onExpandedChange(false) }.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = TextStyle(fontFamily = LockRoundedFont, fontSize = 13.sp),
                    )
                }
            }
            items(notifications, key = { it.key }, contentType = { "notif" }) { n ->
                NotificationCard(n, Modifier.animateItem(fadeInSpec = FeedFadeSpec, placementSpec = FeedMoveSpec).scrollEdgeEffect(listState, n.key), compact = true)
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
    // Video stack: the newest card is complete; the next two sit behind it as narrower glass plates that
    // peek out below and show ONE small line (icon, title, text) of their own notification.
    val behind = (items.size - 1).coerceIn(0, 2)
    val peek = 19
    val plateShape = if (compact) RoundedCornerShape(14.dp) else CardShape
    Box(modifier.fillMaxWidth().padding(bottom = (behind * peek).dp).clickable(onClick = onExpand)) {
        for (i in behind downTo 1) {
            val n = items[i]
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        translationY = (i * peek).dp.toPx()
                        val scale = 1f - 0.05f * i
                        scaleX = scale
                        scaleY = 1f
                        alpha = 1f - 0.12f * i
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    }
                    .wallpaperGlass(
                        plateShape,
                        tint = Color.Black.copy(alpha = 0.10f + 0.06f * i),
                        border = Color.White.copy(alpha = 0.18f - 0.03f * i),
                    ),
                contentAlignment = Alignment.BottomStart,
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icon = n.appIcon
                    if (icon != null) Image(icon, null, Modifier.size(13.dp).clip(RoundedCornerShape(4.dp)))
                    else Box(Modifier.size(13.dp).clip(RoundedCornerShape(4.dp)).background(Color.White.copy(alpha = 0.25f)))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        n.title.ifBlank { n.header.ifBlank { "Notification" } }, color = Color.White, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        n.text.ifBlank { n.header }, color = Color.White.copy(alpha = 0.7f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, fontSize = 11.sp, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        NotificationCard(items.first(), onClick = onExpand, extraCount = 0, compact = compact)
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
        if (icon != null) Image(icon, null, Modifier.size(if (compact) 38.dp else 44.dp).clip(RoundedCornerShape(11.dp)))
        else Box(Modifier.size(if (compact) 38.dp else 44.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { item.header.ifBlank { "Notification" } }, color = Color.White, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(relativeTime(item.time), color = Color.White.copy(alpha = 0.6f), fontSize = if (compact) 12.sp else 13.sp)
            }
            val body = item.text.ifBlank { item.header }
            if (body.isNotBlank()) Text(body, color = Color.White.copy(alpha = 0.9f), fontSize = if (compact) 13.sp else 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (extraCount > 0) Text("$extraCount more notifications", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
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
