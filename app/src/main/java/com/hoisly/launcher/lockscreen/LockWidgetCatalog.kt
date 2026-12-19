package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.background
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.Block
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.widgets.LOCK_H3_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.lockInk

/** One lock-screen widget the user can put into any widget slot, whatever the lock-screen preset is. */
internal data class LockWidgetOption(val id: String, val label: String)

/** "No widget": the slot stays empty (in edit mode it shows a + so a widget can be put back). */
internal const val LOCK_WIDGET_NONE = "none"

/** Default of the slot under the clock: Hoisly 3 shows its widget row there, the other presets show nothing. */
internal const val LOCK_CLOCK_WIDGET_AUTO = "auto"

/** Every widget there is (the Hoisly 1 ones and the Hoisly 3 ones). Both slots (above the flashlight and under the clock) accept all of them. */
internal val LockWidgetOptions: List<LockWidgetOption> = listOf(
    LockWidgetOption(LOCK_WIDGET_NONE, "Tanpa widget"),
    LockWidgetOption("info", "Info device"),
    LockWidgetOption("ring_battery", "Ring baterai"),
    LockWidgetOption("ring_storage", "Ring disk"),
    LockWidgetOption("ring_day", "Ring hari"),
    LockWidgetOption("h3_row", "Hoisly 3 (3 widget)"),
    LockWidgetOption("h3_countdown", "Hitung mundur"),
    LockWidgetOption("h3_ring", "Ring poin"),
    LockWidgetOption("h3_prayer", "Waktu sholat"),
)

internal val LockWidgetIds: Set<String> = LockWidgetOptions.map { it.id }.toSet()

/** The widget the slot under the clock really shows: "auto" = Hoisly 3's row on Hoisly 3, nothing elsewhere. */
internal fun resolveClockWidget(pref: String, h3: Boolean): String =
    if (pref == LOCK_CLOCK_WIDGET_AUTO) (if (h3) "h3_row" else LOCK_WIDGET_NONE) else pref

/** Draws one widget by its id. [colorId] is the colour entry of the SLOT (a picked colour belongs to the slot, not to the widget). */
@Composable
internal fun LockWidgetByKind(
    kind: String,
    level: Int,
    charging: Boolean,
    colorId: String,
    defaultInk: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    remember(context) { Hoisly3WidgetPrefs.init(context) }
    val texts by Hoisly3WidgetPrefs.state.collectAsState()
    val ink = lockInk(colorId) ?: defaultInk
    when (kind) {
        "info" -> LockBatteryStrip(level, charging, modifier, colorId, defaultInk)
        "ring_battery", "ring_storage", "ring_day" -> LockRingWidget(kind, level, charging, modifier, colorId, defaultInk)
        "h3_countdown" -> Hoisly3Countdown(texts, ink, modifier)
        "h3_ring" -> Hoisly3Ring(texts, ink, modifier)
        "h3_prayer" -> Hoisly3Prayer(texts, ink, modifier)
        else -> Unit
    }
}

@Composable
private fun AddMark() {
    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
}

/** The widget slot above the flashlight (all presets). Empty slot = invisible, and a + while the lock screen is being edited. */
@Composable
internal fun LockSideWidget(
    kind: String,
    level: Int,
    charging: Boolean,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    if (kind == LOCK_WIDGET_NONE) {
        Box(
            modifier.size(if (editing) 112.dp else 0.dp, if (editing) 56.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) { if (editing) AddMark() }
    } else {
        LockWidgetByKind(kind, level, charging, LOCK_WIDGET_COLOR_ID, Color.White, modifier)
    }
}

/**
 * The widget slot under the clock. Hoisly 3's own row keeps its exact layout; any other widget is centred under the clock.
 * Reports its on-screen box to the editor and clears it again when it leaves the screen.
 */
@Composable
internal fun LockClockWidgetSlot(
    kind: String,
    h3: Boolean,
    level: Int,
    charging: Boolean,
    editing: Boolean,
    modifier: Modifier = Modifier,
    onBounds: (Rect) -> Unit = {},
) {
    DisposableEffect(Unit) { onDispose { onBounds(Rect.Zero) } }
    val defaultInk = if (h3) Hoisly3Layout.SILVER else Color.White
    val context = LocalContext.current
    remember(context) { Hoisly3WidgetPrefs.init(context) }
    val texts by Hoisly3WidgetPrefs.state.collectAsState()
    if (kind == "h3_row") {
        Hoisly3WidgetRow(texts, modifier, onBounds, defaultInk = defaultInk)
        return
    }
    Box(modifier.fillMaxWidth().heightIn(min = Hoisly3Layout.ROW_HEIGHT), contentAlignment = Alignment.Center) {
        val tracker = Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) }
        if (kind == LOCK_WIDGET_NONE) {
            Box(tracker.size(if (editing) 160.dp else 0.dp, if (editing) 56.dp else 0.dp), contentAlignment = Alignment.Center) {
                if (editing) AddMark()
            }
        } else {
            LockWidgetByKind(kind, level, charging, LOCK_H3_WIDGET_COLOR_ID, defaultInk, tracker)
        }
    }
}

/**
 * The widget gallery of a widget slot (opened by tapping the slot in the lock-screen edit mode): its own sheet, NOT the colour
 * panel. Every widget is shown as a real picture of itself, "Tanpa widget" removes the widget, and for the Hoisly 3 widgets the
 * fields to edit their texts appear under the pictures. "Warna" switches to the colour panel of the slot.
 */
@Composable
internal fun LockWidgetGallery(
    kind: String,
    level: Int,
    charging: Boolean,
    onKind: (String) -> Unit,
    onColors: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    remember(context) { Hoisly3WidgetPrefs.init(context) }
    val texts by Hoisly3WidgetPrefs.state.collectAsState()
    val white = Color.White
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .pointerInput(Unit) { detectTapGestures { } }
                .fillMaxWidth()
                .padding(6.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(Color(0xF01C1C1E))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Widget", color = white, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    "Warna", color = white, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(white.copy(alpha = 0.14f)).clickable { onColors() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Selesai", color = Color(0xFF1C1C1E), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(white).clickable { onClose() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().heightIn(max = 470.dp).verticalScroll(rememberScrollState())) {
                WidgetCard(LOCK_WIDGET_NONE, kind, Modifier.fillMaxWidth(), 56.dp, onKind) { WidgetPreview(LOCK_WIDGET_NONE, level, charging, texts) }
                GalleryHeader("Hoisly 1")
                listOf("info", "ring_battery", "ring_storage", "ring_day").chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { id -> WidgetCard(id, kind, Modifier.weight(1f), 96.dp, onKind) { WidgetPreview(id, level, charging, texts) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                GalleryHeader("Hoisly 3")
                WidgetCard("h3_row", kind, Modifier.fillMaxWidth(), 84.dp, onKind) { WidgetPreview("h3_row", level, charging, texts) }
                Spacer(Modifier.height(10.dp))
                listOf("h3_countdown", "h3_ring", "h3_prayer").chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { id -> WidgetCard(id, kind, Modifier.weight(1f), 96.dp, onKind) { WidgetPreview(id, level, charging, texts) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (kind.startsWith("h3_")) {
                    Spacer(Modifier.height(4.dp))
                    Hoisly3WidgetEditor(white, texts) { change -> Hoisly3WidgetPrefs.update(context, change) }
                }
            }
        }
    }
}

@Composable
private fun GalleryHeader(text: String) {
    Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
}

/** One picture card: the widget on a small wallpaper-like backdrop, its name under it, a white outline when it is the chosen one. */
@Composable
private fun WidgetCard(
    id: String,
    chosen: String,
    modifier: Modifier,
    height: Dp,
    onKind: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val selected = id == chosen
    val label = LockWidgetOptions.first { it.id == id }.label
    Column(modifier.clickable { onKind(id) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().height(height)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2B3C9E), Color(0xFF111A4C))))
                .border(if (selected) 2.5.dp else 1.dp, Color.White.copy(alpha = if (selected) 1f else 0.14f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center,
        ) { content() }
        Spacer(Modifier.height(5.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
    }
}

/** The real widget (same composables as on the lock screen, with the user's texts), in its default colours. */
@Composable
private fun WidgetPreview(id: String, level: Int, charging: Boolean, texts: Hoisly3Widget) {
    val silver = Hoisly3Layout.SILVER
    when (id) {
        LOCK_WIDGET_NONE -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Block, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Kosongkan slot ini", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        }
        "info" -> LockBatteryStrip(level, charging, Modifier, PREVIEW_COLOR_ID, Color.White)
        "ring_battery", "ring_storage", "ring_day" -> LockRingWidget(id, level, charging, Modifier, PREVIEW_COLOR_ID, Color.White, glass = false)
        "h3_countdown" -> Hoisly3Countdown(texts, silver)
        "h3_ring" -> Hoisly3Ring(texts, silver)
        "h3_prayer" -> Hoisly3Prayer(texts, silver)
        "h3_row" -> BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val scale = maxWidth.value / 390f
            Box(Modifier.requiredSize(390.dp, Hoisly3Layout.ROW_HEIGHT).graphicsLayer { scaleX = scale; scaleY = scale }) {
                Hoisly3WidgetRow(texts, defaultInk = silver, ink = silver)
            }
        }
    }
}

/** A colour entry nobody ever sets, so the pictures always show the widgets in their default colours. */
private const val PREVIEW_COLOR_ID = "lock_preview_none"
