package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.runtime.MutableFloatState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.hoisly.launcher.controlcenter.NotifListener
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import kotlin.math.max
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.layout.ParentDataModifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import kotlinx.coroutines.launch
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
import com.hoisly.launcher.ui.theme.Text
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


/** Scroll position of the spread deck (0 = top of the list). */
class DeckScroll {
    var topY by androidx.compose.runtime.mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var max = 0f
    private val depths = HashMap<Int, MutableFloatState>()
    /** Bottom-stack depth of a card, written during placement and read while drawing. */
    fun depth(rank: Int) = depths.getOrPut(rank) { mutableFloatStateOf(0f) }
    val canScrollForward get() = y < max - 0.5f
}


/**
 * Fraction (1 = full size, 0 = gone) of a card that is being removed. The deck reads it while measuring, so the cards
 * below glide up into the gap (height AND the spacing above it shrink together) instead of jumping when the
 * notification disappears from the list.
 */
private class CollapseData(val fraction: () -> Float)

private class CollapseModifier(val fraction: () -> Float) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = CollapseData(fraction)
    override fun equals(other: Any?) = other is CollapseModifier && other.fraction === fraction
    override fun hashCode() = System.identityHashCode(fraction)
}

private val CollapseEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Music + notifications as ONE deck. Every card exists exactly once and its position is a pure function of the
 * spread value (0 = stacked in one place, 1 = list) and the scroll, so opening and closing travel the same path
 * to and from the same spot. A card is only drawn BELOW the cards in front of it, so the see-through glass of two
 * cards never overlaps (no ghosting).
 */
@Composable
fun LockFeed(
    media: MediaItem?,
    notifications: List<NotifItem>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    deck: DeckScroll = remember { DeckScroll() },
    notificationStyle: String = "glass",
    onMusicExpand: (() -> Unit)? = null,
    musicArtAlpha: Float = 1f,
    musicProgress: () -> Float = { 1f },
    onMusicArtBounds: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
    /** null = no finger-follow (Notification Center): the deck animates [expanded] itself. */
    spreadProvider: (() -> Float)? = null,
    onSpreadDrag: (Float) -> Unit = {},
    onSpreadRelease: (Float) -> Unit = {},
    /** Bigger capsules (Notification Center). */
    large: Boolean = false,
    /** Room (dp) kept free above the first card while spread, for a header drawn by the caller. */
    topReserve: Int = 0,
    /** Notification Center: the stack is invisible and not tappable until the user starts spreading it. Works with one card too. */
    plainUntilSpread: Boolean = false,
    /** Notification Center: text that replaces the small app label of a card (e.g. "Time Sensitive"); null = app label. */
    sectionLabelOf: ((NotifItem) -> String?)? = null,
    /** Notification Center: header (title + clear button) drawn above a card that starts a new group; (previous or null, current) -> header or null. */
    dividerBetween: ((NotifItem?, NotifItem) -> FeedHeader?)? = null,
) {
    val compact = notificationStyle == "compact"
    val scope = rememberCoroutineScope()
    // One collapse value per notification key; entries of notifications that are gone are dropped.
    val collapses = remember { HashMap<String, Animatable<Float, AnimationVector1D>>() }
    collapses.keys.retainAll(notifications.map { it.key }.toSet())
    var fling by remember { mutableStateOf<Job?>(null) }
    val own by animateFloatAsState(if (expanded) 1f else 0f, spring(dampingRatio = 1f, stiffness = 210f), label = "deck")
    val external = spreadProvider != null
    val spreadNow by rememberUpdatedState(spreadProvider ?: { own })
    val dragSpread by rememberUpdatedState(onSpreadDrag)
    val release by rememberUpdatedState(onSpreadRelease)
    val expandedNow by rememberUpdatedState(expanded)
    var spreading by remember { mutableStateOf(false) }
    // Back in the stack: the next opening starts from the top again.
    LaunchedEffect(Unit) { snapshotFlow { spreadNow() < 0.001f }.collect { if (it) deck.y = 0f } }
    val drag = rememberDraggableState { d ->
        val p = spreadNow()
        if (!external) {
            if (d > 0f && deck.y <= 0f) onExpandedChange(false) else deck.y = (deck.y - d).coerceIn(0f, deck.max)
        } else if (spreading || p < 0.999f || !expandedNow || (d > 0f && deck.y <= 0f)) {
            spreading = true
            dragSpread(d)
        } else {
            deck.y = (deck.y - d).coerceIn(0f, deck.max)
        }
    }
    val music = media != null
    // Clears a whole group: its cards slide shut together, then the notifications are dismissed.
    val clearGroup: (FeedHeader) -> Unit = { h ->
        scope.launch {
            val targets = notifications.filter { it.clearable && h.clears(it) }
            targets.map { t ->
                launch { collapses[t.key]?.animateTo(0f, tween(360, easing = CollapseEasing)) }
            }.joinAll()
            targets.forEach { NotifListener.instance?.dismiss(it) }
        }
    }
    Layout(
        modifier = modifier
            .fillMaxWidth()
            // The old hard clipToBounds() cut the music card (cover + top corners) whenever the feed was shorter than its
            // content. Now nothing is clipped while the deck is stacked; only once the list is spread open is the TOP edge
            // clipped (so scrolled-away cards don't draw over the clock). Sides/bottom stay free so glass rim + shadow show.
            .drawWithContent {
                val p = spreadNow().coerceIn(0f, 1f)
                val overflowTop = 160.dp.toPx() * (1f - p)
                clipRect(left = -64.dp.toPx(), top = -overflowTop, right = size.width + 64.dp.toPx(), bottom = size.height + 64.dp.toPx()) {
                    this@drawWithContent.drawContent()
                }
            }
            .draggable(
                drag, Orientation.Vertical,
                enabled = (notifications.size > 1 || (plainUntilSpread && notifications.isNotEmpty())) && (external || expanded),
                onDragStarted = { fling?.cancel() },
                onDragStopped = { velocity ->
                    if (spreading) {
                        spreading = false
                        release(velocity)
                    } else {
                        fling = scope.launch {
                            AnimationState(deck.y, -velocity).animateDecay(exponentialDecay()) {
                                deck.y = value.coerceIn(0f, deck.max)
                                if (value < 0f || value > deck.max) cancelAnimation()
                            }
                        }
                    }
                },
            ),
        content = {
            if (media != null) Box(
                Modifier.graphicsLayer {
                    val t = musicProgress().coerceIn(0f, 1f)
                    alpha = t
                    translationY = (1f - t) * 140.dp.toPx()
                    scaleX = 0.82f + 0.18f * t
                    scaleY = 0.82f + 0.18f * t
                },
            ) {
                LockMusicWidget(media, onArtClick = onMusicExpand, artAlpha = musicArtAlpha, onArtBounds = onMusicArtBounds)
            }
            notifications.forEachIndexed { i, n ->
                key(n.key) {
                    val collapse = collapses.getOrPut(n.key) { Animatable(1f) }
                    val collapseFraction = remember(collapse) { { collapse.value } }
                    Box(Modifier.then(CollapseModifier(collapseFraction))) {
                        val header = dividerBetween?.invoke(if (i > 0) notifications[i - 1] else null, n)
                        Column {
                        if (header != null) Row(
                            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 8.dp)
                                .graphicsLayer {
                                    // Only visible once the list is spread open; hidden while stacked or tucked into the bottom stack.
                                    alpha = ((spreadNow() - 0.35f) / 0.3f).coerceIn(0f, 1f) *
                                        (1f - 2f * deck.depth(i).floatValue).coerceIn(0f, 1f)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(header.title, color = com.hoisly.launcher.ui.icon.LockInk.color, fontSize = 22.sp, maxLines = 1, modifier = Modifier.weight(1f))
                            Box(
                                Modifier.size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.40f))
                                    .clickable { if (spreadNow() > 0.6f) clearGroup(header) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Close, null, tint = com.hoisly.launcher.ui.icon.LockInk.color, modifier = Modifier.size(18.dp)) }
                        }
                        androidx.compose.runtime.CompositionLocalProvider(
                        com.hoisly.launcher.ui.glass.LocalGlassStyle provides com.hoisly.launcher.ui.glass.LocalGlassStyle.current.copy(shadow = false),
                    ) {
                        NotificationCard(
                            n,
                            compact = compact,
                            large = large,
                            sectionLabel = sectionLabelOf?.invoke(n),
                            onClick = if (i < 3) ({
                                if (plainUntilSpread && spreadNow() < 0.05f) Unit
                                else if (spreadNow() < 0.5f && notifications.size > 1) onExpandedChange(true)
                                else openFromLock(n.contentIntent)
                            }) else null,
                            // The card has already slid out to the left: close the gap with a soft ease first, only then remove
                            // the notification, so the cards below never jump.
                            onDismiss = if (n.clearable) ({
                                scope.launch {
                                    collapse.animateTo(0f, tween(360, easing = CollapseEasing))
                                    NotifListener.instance?.dismiss(n)
                                }
                                Unit
                            }) else null,
                            // Text fades in only after the one-line peek label has faded out: never both at once.
                            contentAlpha = {
                                val spread = ((spreadNow() - 0.25f) / 0.35f).coerceIn(0f, 1f)
                                // The card right behind a removed front card grows into the front: its text comes in with it.
                                val promote = if (i == 1) 1f - (collapses[notifications.firstOrNull()?.key]?.value ?: 1f) else 0f
                                val open = if (i == 0) 1f else max(spread, promote)
                                open * (1f - 2f * deck.depth(i).floatValue).coerceIn(0f, 1f)
                            },
                        )
                        }
                        }
                        if (i > 0) PeekLabel(
                            n,
                            Modifier.align(Alignment.BottomStart).graphicsLayer {
                                // Tumpukan tertutup polos; label hanya untuk tumpukan saat daftar digulir.
                                alpha = (2f * deck.depth(i).floatValue - 1f).coerceIn(0f, 1f)
                            },
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val items = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
        // 1 = normal; < 1 = a card that is being removed. Read while measuring, so every frame of the collapse re-lays out.
        val fr = FloatArray(items.size) { ((measurables[it].parentData as? CollapseData)?.fraction?.invoke() ?: 1f).coerceIn(0f, 1f) }
        val gap = 8.dp.roundToPx()
        val peek = STACK_PEEK_DP.dp.roundToPx()
        val padTop = (6 + topReserve).dp.roundToPx()
        val padBottom = 12.dp.roundToPx()
        // Height and the gap above a card shrink together while it is removed, so nothing is left to jump at the end.
        val eff = FloatArray(items.size) { items[it].height * fr[it] }
        val gapBefore = FloatArray(items.size) { if (it == 0) 0f else gap * fr[it] }
        val total = padTop + padBottom + eff.sum() + gapBefore.sum()
        // A scrolling list keeps room for a two-card stack at the bottom: cards collect there instead of leaving.
        val reserve = if (total > height) 2 * peek else 0
        deck.max = (total - height + reserve).coerceAtLeast(0f)
        layout(width, height) {
            // Everything below is read in the placement phase: animating never re-measures or recomposes.
            val p = spreadNow().coerceIn(0f, 1f)
            val scroll = deck.y.coerceIn(0f, deck.max)
            val first = if (music) 1 else 0
            val count = items.size - first
            // The front card of the stack that is being removed (0 = gone). The others blend from "stack with it" to
            // "stack without it", so the next card slides and grows into the front instead of snapping there.
            val f0 = if (count > 0) fr[first] else 1f
            fun stackY(index: Int, skip: Boolean): Float {
                val fIdx = first + if (skip) 1 else 0
                val cnt = count - if (skip) 1 else 0
                val frontH = if (cnt > 0) items[fIdx].height else 0
                val behind = (cnt - 1).coerceIn(0, 1)
                val sTop = height - padBottom - frontH - behind * peek
                val rank = index - fIdx
                val h = items[index].height
                return (if (rank < 0) (if (cnt > 0) sTop - gap - h else height - padBottom - h)
                else sTop + frontH + rank.coerceIn(0, 1) * peek - h).toFloat()
            }
            fun stackR(index: Int, skip: Boolean) = (index - (first + if (skip) 1 else 0)).coerceIn(0, 1).toFloat()
            var natural = (if (total < height) height - total else 0f) + padTop - scroll
            var covered = Float.NEGATIVE_INFINITY
            items.forEachIndexed { index, item ->
                val rank = index - first
                val blend = f0 < 0.999f && index != first && count > 0
                val stacked = if (blend) stackY(index, true) + (stackY(index, false) - stackY(index, true)) * f0 else stackY(index, false)
                val r = if (rank < 0) 0f else if (blend) stackR(index, true) + (stackR(index, false) - stackR(index, true)) * f0 else stackR(index, false)
                // How far this card is past the bottom stack line, in cards: 0 = free, 1 and 2 = tucked in the stack.
                val limit = height - padBottom - reserve
                val over = (natural + item.height - limit).coerceAtLeast(0f)
                val depth = if (rank < 0) 0f else (over / (item.height + gap)).coerceAtMost(2f)
                val target = if (depth > 0f) limit + depth * peek - item.height else natural
                if (rank >= 0) deck.depth(rank).floatValue = depth * p
                val y = stacked + (target - stacked) * p
                if (index == 0) deck.topY = y
                natural += eff[index] + (if (index + 1 < items.size) gapBefore[index + 1] else 0f)
                val cut = (covered - y).coerceIn(0f, item.height.toFloat())
                // A card that is being removed only covers what is left of it, so it never cuts the card below it.
                covered = maxOf(covered, y + eff[index])
                if (y > height || y + item.height < 0f || cut >= item.height) return@forEachIndexed
                item.placeWithLayer(0, y.roundToInt(), zIndex = -index.toFloat()) {
                    val edge = if (y < 0f) (-y / (item.height * 0.8f)).coerceIn(0f, 1f) * p else 0f
                    val narrow = if (rank < 0) 1f else 1f - 0.05f * (r * (1f - p) + depth * p)
                    scaleX = narrow * (1f - 0.10f * edge)
                    scaleY = 1f - 0.10f * edge
                    alpha = 1f - edge * edge
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    if (cut > 0f) {
                        shape = BelowShape(cut)
                        clip = true
                    }
                }
            }
        }
    }
}

private const val STACK_PEEK_DP = 11

/** The part of a card below [top]; what is above it is hidden behind the card in front. */
private data class BelowShape(val top: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, top, size.width, size.height))
}

@Composable
private fun PeekLabel(n: NotifItem, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = n.appIcon
        if (icon != null) Image(icon, null, Modifier.size(13.dp).clip(iosCorner(4.dp)))
        else Box(Modifier.size(13.dp).clip(iosCorner(4.dp)).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.25f)))
        Spacer(Modifier.width(7.dp))
        Text(
            n.title.ifBlank { n.header.ifBlank { "Notification" } }, color = com.hoisly.launcher.ui.icon.LockInk.color, maxLines = 1,
            overflow = TextOverflow.Ellipsis, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            n.text.ifBlank { n.header }, color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.7f), maxLines = 1,
            overflow = TextOverflow.Ellipsis, fontSize = 11.sp, modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun NotificationCard(item: NotifItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, extraCount: Int = 0, compact: Boolean = false, large: Boolean = false, contentAlpha: () -> Float = { 1f }, onDismiss: (() -> Unit)? = null, sectionLabel: String? = null) {
    val shape = if (compact) RoundedCornerShape(14.dp) else if (large) RoundedCornerShape(30.dp) else CardShape
    val k = if (large && !compact) 1.22f else 1f // size factor of the Notification Center capsules
    // Compact changes density only. Every notification still uses the shared Hiosly glass
    // renderer, so switching to Liquid never leaves a plain opaque card behind.
    val cardSurface = Modifier.wallpaperGlass(
        shape,
        tint = Color.Black.copy(alpha = if (compact) 0.055f else 0.075f),
        border = Color.White.copy(alpha = if (compact) 0.16f else 0.20f),
    )
    // Swipe LEFT = delete this notification (lock screen). Only notification cards use it, the music card has no such gesture.
    val swipe = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    var cardWidth by remember { mutableIntStateOf(1) }
    val dismissNow by rememberUpdatedState(onDismiss)
    Row(
        modifier.fillMaxWidth()
            .onSizeChanged { cardWidth = it.width.coerceAtLeast(1) }
            .graphicsLayer {
                translationX = swipe.value
                alpha = (1f + swipe.value / cardWidth * 1.15f).coerceIn(0f, 1f)
            }
            .then(
                if (onDismiss == null) Modifier else Modifier.pointerInput(item.key) {
                    var last = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { last = 0f },
                        onDragEnd = {
                            swipeScope.launch {
                                val gone = swipe.value < -cardWidth * 0.35f || (last < -12f && swipe.value < -cardWidth * 0.12f)
                                if (gone) {
                                    swipe.animateTo(-cardWidth.toFloat(), tween(180))
                                    dismissNow?.invoke()
                                } else swipe.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 420f))
                            }
                        },
                        onDragCancel = { swipeScope.launch { swipe.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 420f)) } },
                        onHorizontalDrag = { change, d ->
                            change.consume()
                            last = d
                            swipeScope.launch { swipe.snapTo((swipe.value + d).coerceAtMost(0f)) }
                        },
                    )
                },
            )
            .then(cardSurface)
            .clickable { if (onClick != null) onClick() else openFromLock(item.contentIntent) }
            .graphicsLayer { alpha = contentAlpha() }
            .padding(horizontal = if (compact) 12.dp else (16 * k).dp, vertical = if (compact) 9.dp else (14 * k).dp),
        verticalAlignment = Alignment.Top,
    ) {
        val icon = item.appIcon
        if (icon != null) Image(icon, null, Modifier.size(if (compact) 38.dp else (44 * k).dp).clip(iosCorner(11.dp)))
        else Box(Modifier.size(if (compact) 38.dp else (44 * k).dp).clip(iosCorner(11.dp)).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.25f)))
        Spacer(Modifier.width((13 * k).dp))
        Column(Modifier.weight(1f)) {
            if (large && !compact) {
                // iOS look: small caps app label + time on top, then title and text.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (sectionLabel ?: item.header).uppercase(), color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.62f), modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(agoLabel(item.time), color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.55f), fontSize = 12.sp, maxLines = 1)
                }
                if (item.title.isNotBlank()) Text(
                    item.title, color = com.hoisly.launcher.ui.icon.LockInk.color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontSize = (17 * k).sp, fontWeight = FontWeight.SemiBold,
                )
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { item.header.ifBlank { "Notification" } }, color = com.hoisly.launcher.ui.icon.LockInk.color, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = if (compact) 15.sp else (17 * k).sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Text(SimpleDateFormat("HH.mm", Locale.getDefault()).format(Date(item.time)), color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.6f), fontSize = if (compact) 12.sp else (13 * k).sp)
            }
            val body = item.text.ifBlank { item.header }
            if (body.isNotBlank()) Text(body, color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.9f), fontSize = if (compact) 13.sp else (15 * k).sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (extraCount > 0) Text("$extraCount more notifications", color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.6f), fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
        }
        val photo = item.largeIcon
        if (large && !compact && photo != null) {
            Spacer(Modifier.width(10.dp))
            Image(photo, null, Modifier.size(44.dp).clip(RoundedCornerShape(50)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        }
    }
}

private fun agoLabel(time: Long): String {
    val m = ((System.currentTimeMillis() - time) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "baru saja"
        m < 60 -> "$m mnt lalu"
        m < 60 * 24 -> "${m / 60} jam lalu"
        else -> "${m / (60 * 24)} hari lalu"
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

/** Saat masih terkunci, simpan dulu; dibuka oleh LockScreenActivity setelah usap / PIN. */
private fun openFromLock(intent: android.app.PendingIntent?) {
    if (intent == null) return
    if (HoislyLockGuard.engaged) HoislyLockGuard.pendingNotification = intent
    else intent.sendOpening()
}

/** A group header in the Notification Center feed: [title] and a round X that clears every clearable notification for which [clears] is true. */
class FeedHeader(val title: String, val clears: (NotifItem) -> Boolean)

/** Sends a notification's intent and lets it bring its app to the front. */
internal fun android.app.PendingIntent.sendOpening() {
    runCatching {
        val options = if (android.os.Build.VERSION.SDK_INT >= 34) {
            android.app.ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else null
        send(null, 0, null, null, null, null, options)
    }
}
