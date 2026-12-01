package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.NotifItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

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
    onDismiss: (NotifItem) -> Unit = {},
) {
    val fadePx = 28.dp
    val swipeToOpenPx = with(LocalDensity.current) { 64.dp.toPx() }
    var downwardDrag by remember(expanded, notifications.size) { mutableFloatStateOf(0f) }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            // On the collapsed lockscreen stack, a deliberate downward swipe opens the
            // notification shade. Once open, LazyColumn owns vertical scrolling as usual.
            .pointerInput(expanded, notifications.size, media?.playing) {
                detectVerticalDragGestures(
                    onDragEnd = { downwardDrag = 0f },
                    onDragCancel = { downwardDrag = 0f },
                    onVerticalDrag = { _, delta ->
                        if (!expanded && notifications.size > 1 &&
                            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                        ) {
                            downwardDrag += delta
                            if (downwardDrag >= swipeToOpenPx) {
                                onExpandedChange(true)
                                downwardDrag = 0f
                            }
                        }
                    },
                )
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge = fadePx.toPx()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, (edge / size.height).coerceIn(0f, 1f) to Color.Black, startY = 0f, endY = size.height),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (media != null && media.playing) {
            // Like the preset: the music widget exists only while something is playing, and fades.
            item(key = "music") {
                LockMusicWidget(media, Modifier.animateItem().scrollEdgeEffect(listState, "music"))
            }
        }
        if (notifications.isEmpty()) return@LazyColumn
        if (!expanded && notifications.size > 1) {
            item(key = "stack") {
                CollapsedStack(notifications, onExpand = { onExpandedChange(true) }, onDismiss = onDismiss, modifier = Modifier.animateItem().scrollEdgeEffect(listState, "stack"))
            }
        } else {
            if (notifications.size > 1) {
                item(key = "header") {
                    Row(Modifier.fillMaxWidth().animateItem().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Notification Center", color = Color.White, modifier = Modifier.weight(1f), style = TextStyle(fontFamily = LockRoundedFont, fontSize = 17.sp))
                        Text(
                            "Show less", color = Color.White,
                            modifier = Modifier.wallpaperGlass(RoundedCornerShape(50), tint = Color.White.copy(alpha = 0.12f))
                                .clickable { onExpandedChange(false) }.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = TextStyle(fontFamily = LockRoundedFont, fontSize = 12.sp),
                        )
                    }
                }
            }
            itemsIndexed(notifications, key = { _, n -> n.key }) { index, n ->
                // Each card travels from the collapsed pile into its final list position.
                val enter = remember(n.key, expanded) { Animatable(if (expanded) 0f else 1f) }
                LaunchedEffect(n.key, expanded) {
                    if (expanded) {
                        delay(index * 28L)
                        enter.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 420f))
                    } else {
                        enter.snapTo(1f)
                    }
                }
                val density = LocalDensity.current
                NotificationCard(
                    n,
                    Modifier.animateItem(fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow))
                        .graphicsLayer {
                            translationY = with(density) { (1f - enter.value) * -76.dp.toPx() }
                            val scale = 0.94f + 0.06f * enter.value
                            scaleX = scale
                            scaleY = scale
                            alpha = enter.value
                        }
                        .scrollEdgeEffect(listState, n.key)
                        .dismissOnSwipe(n, onDismiss),
                )
            }
        }
    }
}

/** iOS: swipe a notification card sideways to dismiss it; it springs back if the swipe is short. */
private fun Modifier.dismissOnSwipe(item: NotifItem, onDismiss: (NotifItem) -> Unit): Modifier = composed {
    val offsetX = remember(item.key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    this
        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
        .graphicsLayer { alpha = (1f - abs(offsetX.value) / (threshold * 3f)).coerceIn(0f, 1f) }
        .pointerInput(item.key, item.clearable) {
            if (!item.clearable) return@pointerInput
            detectHorizontalDragGestures(
                onDragEnd = {
                    scope.launch {
                        if (abs(offsetX.value) > threshold) {
                            val dir = if (offsetX.value > 0f) 1f else -1f
                            offsetX.animateTo(dir * threshold * 4f, spring(stiffness = Spring.StiffnessMedium))
                            onDismiss(item)
                        } else {
                            offsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                        }
                    }
                },
                onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                onHorizontalDrag = { _, delta -> scope.launch { offsetX.snapTo(offsetX.value + delta) } },
            )
        }
}

/** iOS: a card shrinks and fades as it scrolls under the top edge of the list. */
private fun Modifier.scrollEdgeEffect(state: LazyListState, key: Any): Modifier = graphicsLayer {
    val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return@graphicsLayer
    val start = state.layoutInfo.viewportStartOffset
    val hidden = (start - info.offset).toFloat()
    if (hidden > 0f && info.size > 0) {
        val t = (hidden / info.size).coerceIn(0f, 1f)
        val s = 1f - 0.12f * t
        scaleX = s; scaleY = s
        alpha = 1f - t
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
    }
}

@Composable
private fun CollapsedStack(items: List<NotifItem>, onExpand: () -> Unit, onDismiss: (NotifItem) -> Unit, modifier: Modifier = Modifier) {
    val behind = (items.size - 1).coerceAtMost(2)
    Box(modifier.fillMaxWidth().padding(bottom = (behind * 9).dp).clickable(onClick = onExpand)) {
        // Ghost cards under the top one, each a bit narrower and lower, like the iOS stack.
        for (i in behind downTo 1) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        translationY = (i * 9).dp.toPx()
                        val s = 1f - 0.055f * i
                        scaleX = s
                        alpha = 1f - 0.25f * i
                    }
                    .wallpaperGlass(CardShape, tint = Color.Black.copy(alpha = 0.10f + 0.05f * i)),
            )
        }
        NotificationCard(items.first(), onClick = onExpand, extraCount = items.size - 1, modifier = Modifier.dismissOnSwipe(items.first(), onDismiss))
    }
}

@Composable
fun NotificationCard(item: NotifItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, extraCount: Int = 0) {
    Row(
        modifier.fillMaxWidth().wallpaperGlass(CardShape)
            .clickable { if (onClick != null) onClick() else runCatching { item.contentIntent?.send() } }
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        val icon = item.appIcon
        if (icon != null) Image(icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)))
        else Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.25f)))
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { item.header.ifBlank { "Notification" } }, color = Color.White, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(relativeTime(item.time), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
            val body = item.text.ifBlank { item.header }
            if (body.isNotBlank()) Text(body, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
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
