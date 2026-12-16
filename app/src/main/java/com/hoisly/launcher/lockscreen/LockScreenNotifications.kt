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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.lazy.itemsIndexed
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
    /** 0 = collapsed stack, 1 = fully spread. Animated by the caller so the clock and the list move together. */
    spreadProvider: () -> Float = { if (expanded) 1f else 0f },
    /** Finger-follow: called with the raw vertical drag delta (negative = up) while the spread is being pulled. */
    onSpreadDrag: (Float) -> Unit = {},
    /** Finger lifted: vertical velocity in px/s (negative = up). The caller settles open or closed. */
    onSpreadRelease: (Float) -> Unit = {},
) {
    val density = LocalDensity.current
    val peekPx = with(density) { STACK_PEEK_DP.dp.toPx() }
    val gapPx = with(density) { 8.dp.toPx() }
    var frontH by remember { mutableIntStateOf(0) }
    val expandedNow by rememberUpdatedState(expanded)
    val spreadNow by rememberUpdatedState(spreadProvider)
    // The spread layout stays on screen from the first spread frame until the collapse animation has finished,
    // so the cards can glide back INTO the stack instead of vanishing.
    val showSpread by remember { derivedStateOf { expandedNow || spreadNow() > 0.002f } }
    val behind = (notifications.size - 1).coerceIn(0, 2)

    // The LazyColumn fills the whole feed area and swallows vertical drags, so the spread gesture lives here and
    // FOLLOWS THE FINGER (like iOS): while the spread is between 0 and 1 the drag moves the spread, not the list.
    //  - collapsed: drag up over the music / stack -> cards unfold from the stack under the finger;
    //  - spread and the list is at its top: drag down -> cards glide back into the stack under the finger.
    // On release the caller settles it open or closed from the distance and the fling velocity.
    val spreadGesture = remember(notifications.size) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            var dragging = false
            private fun atTop() = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                val y = available.y
                if (y == 0f || notifications.size <= 1 || source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) {
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                val p = spreadNow()
                val canUp = y < 0f && p < 0.999f && (dragging || !expandedNow)
                val canDown = y > 0f && p > 0.001f && (dragging || (expandedNow && atTop()))
                if (canUp || canDown) {
                    dragging = true
                    onSpreadDrag(y)
                    return androidx.compose.ui.geometry.Offset(0f, y)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (!dragging) return androidx.compose.ui.unit.Velocity.Zero
                dragging = false
                val fullyOpen = spreadNow() >= 0.999f
                onSpreadRelease(available.y)
                // Fully open: let the list fling normally. Otherwise the settle animation replaces the fling.
                return if (fullyOpen) androidx.compose.ui.unit.Velocity.Zero else available
            }
        }
    }
    // Closing while the list is scrolled far down: bring it back to the top so the first cards are on screen and
    // every visible card can glide into the stack.
    LaunchedEffect(expandedNow) { if (!expandedNow) runCatching { listState.animateScrollToItem(0) } }
    LaunchedEffect(showSpread) { if (!showSpread) runCatching { listState.scrollToItem(0) } }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(spreadGesture)
            .graphicsLayer { clip = false },
        contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp),
        flingBehavior = androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        if (media != null && media.playing) {
            // Like the preset: the music widget exists only while something is playing, and fades.
            item(key = "music", contentType = "music") {
                val morph = if (showSpread && notifications.isNotEmpty())
                    Modifier.stackMorph(listState, "music", 0, { spreadNow() }, { frontH }, behind, peekPx, gapPx, isMusic = true)
                else Modifier
                LockMusicWidget(
                    media,
                    Modifier.animateItem(placementSpec = null).then(morph).scrollEdgeEffect(listState, "music").graphicsLayer {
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
        // Like the video: the stack is always right under the music. Swipe up (or tap) and ALL cards spread at the
        // same size; swipe down and they glide back into the stack.
        if (!showSpread) {
            item(key = "stack", contentType = "notification-stack") {
                CollapsedStack(
                    notifications,
                    onExpand = { onExpandedChange(true) },
                    compact = notificationStyle == "compact",
                    onFrontSize = { frontH = it },
                    modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null).scrollEdgeEffect(listState, "stack"),
                )
            }
        } else {
            itemsIndexed(notifications, key = { _, n -> n.key }, contentType = { _, _ -> "notif" }) { index, n ->
                val sizeProbe = if (index == 0) Modifier.onSizeChanged { frontH = it.height } else Modifier
                NotificationCard(
                    n,
                    Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null)
                        .then(sizeProbe)
                        .stackMorph(listState, n.key, index, { spreadNow() }, { frontH }, behind, peekPx, gapPx)
                        .scrollEdgeEffect(listState, n.key),
                    compact = notificationStyle == "compact",
                )
            }
        }
    }
}

private const val STACK_PEEK_DP = 19

/**
 * Spread <-> stack morph. [spread] 1 = the card sits at its normal list position, 0 = it sits exactly where it
 * will be in the collapsed stack (front card on top, the next two as plates peeking out below, music right above).
 */
private fun Modifier.stackMorph(
    state: LazyListState, key: Any, rank: Int, spread: () -> Float, frontH: () -> Int,
    behind: Int, peekPx: Float, gapPx: Float, isMusic: Boolean = false,
): Modifier = graphicsLayer {
    val t = spread().coerceIn(0f, 1f)
    if (t >= 0.999f) return@graphicsLayer
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return@graphicsLayer
    val end = (state.layoutInfo.viewportEndOffset - state.layoutInfo.afterContentPadding).toFloat()
    val fh = frontH().takeIf { it > 0 }?.toFloat() ?: info.size.toFloat()
    val stackTop = end - (fh + behind * peekPx)
    val k = 1f - t
    if (isMusic) {
        translationY = (stackTop - gapPx - info.size - info.offset) * k
    } else {
        val r = minOf(rank, 2)
        translationY = (stackTop + r * peekPx - info.offset) * k
        scaleX = 1f - 0.05f * r * k
        if (rank > 0) alpha = (t / 0.6f).coerceIn(0f, 1f)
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
private fun CollapsedStack(items: List<NotifItem>, onExpand: () -> Unit, compact: Boolean, onFrontSize: (Int) -> Unit = {}, modifier: Modifier = Modifier) {
    // Video stack: the newest card is complete; the next two sit behind it as narrower glass plates that
    // peek out below and show ONE small line (icon, title, text) of their own notification.
    val behind = (items.size - 1).coerceIn(0, 2)
    val peek = STACK_PEEK_DP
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
        NotificationCard(items.first(), Modifier.onSizeChanged { onFrontSize(it.height) }, onClick = onExpand, extraCount = 0, compact = compact)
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
