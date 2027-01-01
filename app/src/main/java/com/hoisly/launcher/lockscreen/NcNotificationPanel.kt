package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.NotifItem
import com.hoisly.launcher.controlcenter.NotifListener
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass

/*
 * Notification Center feed (iOS-style): hidden (plain Notification Center) until the user swipes UP in the reveal zone.
 * - Notifications are split into sections like iOS (Time Sensitive, Messages, Mail, Social, Promotions, Updates, Other).
 * - "Clear All" in the header + "Clear" per section.
 * - Cards slide in SIDEWAYS (from the right), one after another (staggered). Clear All slides them out to the left, staggered.
 * - Swiping DOWN while the list is at the top hides the feed again (back to the plain Notification Center).
 * The closing of the whole Notification Center is NOT done here: it lives in the capsule / bottom zone (see NotificationCenter.kt).
 */

internal enum class NcSection(val title: String) {
    TIME("Penting"),
    MESSAGES("Pesan"),
    MAIL("Email"),
    SOCIAL("Sosial"),
    PROMO("Promo"),
    UPDATES("Pembaruan"),
    OTHER("Lainnya"),
}

/** Section of a notification: the Android category first, package name hints second. */
internal fun ncSectionOf(n: NotifItem): NcSection {
    when (n.category) {
        "call", "alarm", "reminder", "event", "err" -> return NcSection.TIME
        "msg" -> return NcSection.MESSAGES
        "email" -> return NcSection.MAIL
        "social" -> return NcSection.SOCIAL
        "promo" -> return NcSection.PROMO
        "progress", "status", "sys", "service", "transport", "recommendation" -> return NcSection.UPDATES
    }
    val p = n.pkg.lowercase()
    val c = (n.channelId ?: "").lowercase()
    return when {
        "alarm" in c || "timer" in c || "reminder" in c || "dialer" in p || "deskclock" in p || "calendar" in p -> NcSection.TIME
        listOf("whatsapp", "telegram", "messaging", "mms", "sms", "messenger", "signal", "line.android", "discord").any { it in p } -> NcSection.MESSAGES
        listOf("gm", "mail", "outlook").any { p.endsWith(it) || "mail" in p } -> NcSection.MAIL
        listOf("instagram", "tiktok", "facebook", "twitter", "snapchat", "threads", "reddit").any { it in p } -> NcSection.SOCIAL
        "promo" in c || "marketing" in c || "offer" in c -> NcSection.PROMO
        "download" in c || "update" in c || "sync" in c -> NcSection.UPDATES
        else -> NcSection.OTHER
    }
}

private sealed interface NcRow {
    data class Header(val section: NcSection, val count: Int) : NcRow
    data class Card(val item: NotifItem, val section: NcSection) : NcRow
}

private fun ncAgo(time: Long): String {
    val m = ((System.currentTimeMillis() - time) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "baru saja"
        m < 60 -> "${m} mnt lalu"
        m < 60 * 24 -> "${m / 60} jam lalu"
        else -> "${m / (60 * 24)} hari lalu"
    }
}

private const val ROW_STAGGER = 0.06f   // start delay between two rows (share of the whole progress)
private const val ROW_SPAN = 0.46f      // share of the progress one row needs to arrive
private const val MAX_STAGGERED = 9     // rows further down arrive together with the 9th

private fun rowLocal(progress: Float, index: Int, span: Float = ROW_SPAN, stagger: Float = ROW_STAGGER): Float =
    FastOutSlowInEasing.transform(((progress - minOf(index, MAX_STAGGERED) * stagger) / span).coerceIn(0f, 1f))

/**
 * [progress]: 0 = hidden, 1 = fully shown. Read only inside graphics layers (no recomposition per frame).
 * [shown]: the feed is settled open (touch is accepted); [onHide]: user pulled down at the top of the list.
 */
@Composable
internal fun NcNotificationPanel(
    progress: () -> Float,
    shown: Boolean,
    onHide: () -> Unit,
    onOpen: (NotifItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val all by NotifListener.items.collectAsState()
    val expandedKeys = remember { mutableStateListOf<String>() }
    val rows = remember(all) {
        val out = ArrayList<NcRow>()
        all.groupBy { ncSectionOf(it) }.toSortedMap().forEach { (sec, list) ->
            out += NcRow.Header(sec, list.size)
            list.forEach { out += NcRow.Card(it, sec) }
        }
        out
    }
    // Clear animation: cards leave sideways (to the left), staggered; the notifications are dismissed when it ends.
    val clearT = remember { Animatable(0f) }
    var clearTarget by remember { mutableStateOf<NcSection?>(null) } // null + clearing=false: nothing
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(all.size) { if (!clearing) clearT.snapTo(0f) }
    LaunchedEffect(clearing) {
        if (!clearing) return@LaunchedEffect
        clearT.animateTo(1f, tween(durationMillis = 650, easing = LinearEasing))
        val listener = NotifListener.instance
        val target = clearTarget
        if (listener != null) {
            if (target == null) listener.dismissAll()
            else all.filter { ncSectionOf(it) == target && it.clearable }.forEach { listener.dismiss(it) }
        }
        clearing = false
        clearTarget = null
        clearT.snapTo(0f)
    }
    fun startClear(section: NcSection?) {
        if (clearing) return
        clearTarget = section
        clearing = true
    }

    val listState = rememberLazyListState()
    val hidePx = with(LocalDensity.current) { 90.dp.toPx() }
    val hideConnection = remember(hidePx) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > hidePx) { pulled = 0f; onHide() }
                } else if (available.y <= 0f) pulled = 0f
                return Offset.Zero
            }
        }
    }

    Column(
        modifier.graphicsLayer { alpha = (progress() * 3f).coerceIn(0f, 1f) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ---- header: "Notification Center" + Clear All (also slides in from the side)
        val hasClearable = rows.any { it is NcRow.Card && it.item.clearable }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                .graphicsLayer {
                    val e = rowLocal(progress(), 0)
                    translationX = (1f - e) * size.width * 0.5f
                    alpha = e
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Pusat Notifikasi", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (hasClearable) {
                Box(
                    Modifier.glass(RoundedCornerShape(50), profile = GlassProfile.Button)
                        .clickable(enabled = shown && !clearing) { startClear(null) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) { Text("Hapus Semua", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (rows.isEmpty()) {
            Spacer(Modifier.height(36.dp))
            Text(
                "Tidak ada notifikasi",
                color = Color.White.copy(alpha = .7f), fontSize = 17.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.graphicsLayer {
                    val e = rowLocal(progress(), 1)
                    translationX = (1f - e) * size.width * 0.8f
                    alpha = e
                },
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nestedScroll(hideConnection),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), flingBehavior = rememberIosFling()
            ) {
                itemsIndexed(rows, key = { _, r -> when (r) { is NcRow.Header -> "h_${r.section.name}"; is NcRow.Card -> "n_${r.item.key}" } }) { index, row ->
                    val rowIndex = index + 1 // the header above is row 0
                    val leaving = clearing && (clearTarget == null || (row is NcRow.Card && row.section == clearTarget) || (row is NcRow.Header && row.section == clearTarget))
                    Box(
                        Modifier.graphicsLayer {
                            val p = progress()
                            val e = rowLocal(p, rowIndex)
                            var x = (1f - e) * size.width * 0.6f
                            var a = e
                            if (leaving) {
                                val c = rowLocal(clearT.value, index, span = 0.5f, stagger = 0.05f)
                                x -= c * size.width * 1.15f
                                a *= (1f - c)
                            }
                            translationX = x
                            alpha = a.coerceIn(0f, 1f)
                        },
                    ) {
                        when (row) {
                            is NcRow.Header -> NcSectionHeader(row, enabled = shown && !clearing) { startClear(row.section) }
                            is NcRow.Card -> NcCard(
                                row.item,
                                expanded = row.item.key in expandedKeys,
                                onClick = {
                                    if (row.item.children.isNotEmpty()) {
                                        if (row.item.key in expandedKeys) expandedKeys.remove(row.item.key) else expandedKeys.add(row.item.key)
                                    } else onOpen(row.item)
                                },
                                onChild = onOpen,
                                enabled = shown,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun NcSectionHeader(row: NcRow.Header, enabled: Boolean, onClear: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            row.section.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
        )
        Box(
            Modifier.size(28.dp).glass(RoundedCornerShape(50), profile = GlassProfile.SmallButton)
                .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null) { onClear() },
            contentAlignment = Alignment.Center,
        ) { Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun NcCard(item: NotifItem, expanded: Boolean, onClick: () -> Unit, onChild: (NotifItem) -> Unit, enabled: Boolean) {
    // Capsule card: the shared Hoisly glass (follows Frosted / Liquid, blur, tint and edge settings), like the lock screen cards.
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier.fillMaxWidth()
            .wallpaperGlass(shape, tint = Color.Black.copy(alpha = 0.075f), border = Color.White.copy(alpha = 0.20f))
            .clip(shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NcCardBody(item, groupCount = item.children.size)
        if (expanded) item.children.forEach { child ->
            Box(Modifier.fillMaxWidth().clip(iosCorner(22.dp)).background(Color.Black.copy(alpha = .14f))
                .clickable(enabled = enabled) { onChild(child) }.padding(8.dp)) { NcCardBody(child, groupCount = 0) }
        }
    }
}

@Composable
private fun NcCardBody(item: NotifItem, groupCount: Int) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val icon = item.appIcon
        if (icon != null) {
            Image(icon, null, Modifier.size(34.dp).clip(iosCorner(8.dp)), contentScale = ContentScale.Crop)
        } else Box(Modifier.size(34.dp).clip(iosCorner(8.dp)).background(Color.White.copy(alpha = .25f)))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.header.uppercase(), color = Color.White.copy(alpha = .62f), fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Text(ncAgo(item.time), color = Color.White.copy(alpha = .5f), fontSize = 11.sp, maxLines = 1)
            }
            if (item.title.isNotBlank()) Text(item.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.text.isNotBlank()) Text(item.text, color = Color.White.copy(alpha = .86f), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (groupCount > 1) Text("$groupCount notifikasi · ketuk untuk buka", color = Color.White.copy(alpha = .55f), fontSize = 11.sp)
        }
        val large = item.largeIcon
        if (large != null) Image(large, null, Modifier.size(38.dp).clip(RoundedCornerShape(50)), contentScale = ContentScale.Crop)
    }
}
