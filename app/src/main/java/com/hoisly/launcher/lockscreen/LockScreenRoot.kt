package com.hoisly.launcher.lockscreen

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifItem
import com.hoisly.launcher.controlcenter.NotifListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale

/** What the surrounding Activity does for the screen: real device actions, never faked here. */
class LockActions(
    val unlock: () -> Unit,
    val toggleTorch: () -> Unit,
    val openCamera: () -> Unit,
    val pickFont: () -> Unit,
    val pickWallpaper: () -> Unit,
    val pickDepthForeground: () -> Unit = {},
)

private const val UNLOCK_DISTANCE_DP = 110

/**
 * The lock screen. Long-press enters edit mode (Cancel / Done, tap Date, Clock or the bottom row to
 * edit it in the sheet); swipe up or tap the ring to ask Android to unlock.
 */
@Composable
fun HoislyLockScreen(actions: LockActions, torchOn: Boolean, startEditing: Boolean, editSignal: Int) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    val media by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    val (batteryLevel, charging) = rememberBattery(context)
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)

    var editing by remember { mutableStateOf(startEditing) }
    var target by remember { mutableStateOf<LockEditTarget?>(if (startEditing) LockEditTarget.Clock else null) }
    var saved by remember { mutableStateOf<LockScreenPreferences?>(if (startEditing) LockScreenPreferences.state.value else null) }
    var dragUp by remember { mutableFloatStateOf(0f) }

    // A second request to edit (settings button while the screen is already up) enters edit mode too.
    LaunchedEffect(editSignal) {
        if (editSignal > 1 && !editing) {
            saved = LockScreenPreferences.state.value
            editing = true
            target = LockEditTarget.Clock
        }
    }
    val enterEdit = {
        saved = LockScreenPreferences.state.value
        editing = true
        target = LockEditTarget.Clock
    }

    // Minute resolution: the state only changes once a minute, so nothing recomposes in between.
    var minute by remember { mutableStateOf(LocalDateTime.now().withSecond(0).withNano(0)) }
    LaunchedEffect(Unit) {
        while (true) {
            minute = LocalDateTime.now().withSecond(0).withNano(0)
            delay(1_000)
        }
    }
    val parts = remember(minute, prefs.clock24Hour) { clockParts(minute.hour, minute.minute, prefs.clock24Hour) }
    val dateText = remember(minute) { dateLabel(Locale.getDefault()) }
    val families: Map<ClockFont, FontFamily> = ClockFont.entries.associateWith { rememberClockFamily(context, it, prefs.customFontStamp) }
    val clockFamily = families.getValue(prefs.font)
    val dateFamily = families.getValue(if (prefs.font == ClockFont.Custom) ClockFont.SfMedium else prefs.font)
    val sheetFamily: (ClockFont) -> FontFamily = { families.getValue(it) }

    val unlockPx = with(androidx.compose.ui.platform.LocalDensity.current) { UNLOCK_DISTANCE_DP.dp.toPx() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(editing) {
                detectTapGestures(
                    onLongPress = { if (!editing) enterEdit() },
                    onTap = { if (editing) target = null },
                )
            }
            .pointerInput(editing) {
                if (editing) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragUp > unlockPx) actions.unlock()
                        dragUp = 0f
                    },
                    onDragCancel = { dragUp = 0f },
                    onVerticalDrag = { _, amount -> dragUp = (dragUp - amount).coerceAtLeast(0f) },
                )
            },
    ) {
        // Elastic "liquid" unlock peel: as dragUp grows, the whole wallpaper/content stack below
        // is clipped to a shape whose bottom edge bulges upward in a smooth curve (see
        // ElasticUnlockShape), so it looks like the lock screen is stretching/peeling away from
        // the bottom rather than being cut off flat, before the real unlock dismisses it.
        val bulgePeakPx = (dragUp * 0.9f).coerceAtMost(unlockPx * 1.6f)
        val unlockShape = remember(bulgePeakPx) { elasticUnlockShape(bulgePeakPx) }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { clip = bulgePeakPx > 0.5f; shape = unlockShape },
        ) {
            val image = wallpaper
            val blur = prefs.wallpaperBlur
            val imageModifier = Modifier.fillMaxSize().then(if (blur > 0f) Modifier.blur(blur.dp, BlurredEdgeTreatment.Rectangle) else Modifier)
            if (image != null) Image(image, null, imageModifier, contentScale = ContentScale.Crop)
            else Image(painterResource(R.drawable.ios26_lock_wallpaper), null, imageModifier, contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.dim)))

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .graphicsLayer {
                    translationY = -dragUp * 0.45f
                    alpha = (1f - dragUp / (unlockPx * 2.2f)).coerceIn(0.35f, 1f)
                }
                .padding(horizontal = 22.dp),
            horizontalAlignment = prefs.align.horizontal(),
        ) {
            Spacer(Modifier.height(if (editing) 52.dp else 26.dp))
            if (prefs.showBattery && !editing) {
                Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) { BatteryPill(batteryLevel, charging) }
            }
            when {
                prefs.showDate -> LockDate(
                    dateText, prefs, dateFamily,
                    Modifier.editFrame(target == LockEditTarget.Date, editing).editClickable(editing) { target = LockEditTarget.Date }.padding(horizontal = 12.dp, vertical = 4.dp),
                )
                editing -> Box(
                    Modifier.editFrame(target == LockEditTarget.Date, true).editClickable(true) { target = LockEditTarget.Date }.padding(horizontal = 18.dp, vertical = 6.dp),
                ) { Text(LockText.Date, color = Color(0x80FFFFFF), fontSize = 15.sp) }
            }
            Spacer(Modifier.height(6.dp))
            LockClock(
                parts, prefs, clockFamily,
                Modifier
                    .offset(y = prefs.clockOffsetY.dp)
                    .editFrame(target == LockEditTarget.Clock, editing)
                    .editClickable(editing) { target = LockEditTarget.Clock },
            )
            if (prefs.belowClockWidget.isNotBlank() && !editing) {
                Spacer(Modifier.height(10.dp))
                BelowClockWidgetSlot(prefs.belowClockWidget)
            }
            Spacer(Modifier.weight(1f))
            if (!editing) Widgets(prefs, media.firstOrNull { it.playing } ?: media.firstOrNull(), notifications) { n ->
                runCatching { n.contentIntent?.send() }
                actions.unlock()
            }
            Spacer(Modifier.height(14.dp))
            BottomRow(prefs, editing, target == LockEditTarget.Utilities, torchOn, actions) { target = LockEditTarget.Utilities }
            Spacer(Modifier.height(22.dp))
        }
        } // close elastic-unlock clipped Box

        // Depth Effect (iOS 16-style): a transparent-background subject cutout painted above the
        // clock/date/wallpaper stack, so the clock reads as tucked behind the wallpaper's subject.
        if (prefs.depthEffectEnabled && prefs.depthForegroundUri.isNotBlank()) {
            DepthEffectForeground(prefs.depthForegroundUri)
        }

        if (editing) {
            EditTopBar(
                onCancel = {
                    saved?.let { LockScreenPreferences.restore(context, it) }
                    editing = false; target = null
                },
                onDone = { editing = false; target = null },
                modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars).padding(top = 6.dp),
            )
        }
        AnimatedVisibility(
            visible = editing && target != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            val current = target ?: LockEditTarget.Clock
            LockEditorSheet(
                target = current, prefs = prefs, family = sheetFamily,
                onChange = { change -> LockScreenPreferences.update(context, change) },
                onPickFont = actions.pickFont, onPickWallpaper = actions.pickWallpaper,
                onPickDepthForeground = actions.pickDepthForeground,
                // The no-op click keeps taps on the sheet from reaching the "tap outside to close" handler below it.
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            )
        }
    }
}

/** Media card and notification cards, hidden while editing. Swipe-to-unlock is not blocked: nothing here scrolls. */
@Composable
private fun Widgets(
    prefs: LockScreenPreferences, mediaItem: com.hoisly.launcher.controlcenter.MediaItem?,
    notifications: List<NotifItem>, onOpen: (NotifItem) -> Unit,
) {
    val showMedia = prefs.showMedia && mediaItem != null
    if (showMedia && mediaItem != null) {
        LockMediaCard(mediaItem)
        Spacer(Modifier.height(8.dp))
    }
    if (prefs.showNotifications) LockNotifications(notifications, if (showMedia) 2 else 3, onOpen)
}

@Composable
private fun BottomRow(
    prefs: LockScreenPreferences, editing: Boolean, selected: Boolean, torchOn: Boolean,
    actions: LockActions, onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().editFrame(selected, editing).editClickable(editing, onSelect).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShortcutSlot(prefs.showShortcuts, prefs.left, torchOn, editing, actions)
        when {
            editing -> UtilitiesPlus(onSelect)
            prefs.showUnlockRing -> UnlockRing(actions.unlock)
            else -> Spacer(Modifier.size(64.dp))
        }
        ShortcutSlot(prefs.showShortcuts, prefs.right, torchOn, editing, actions)
    }
}

@Composable
private fun ShortcutSlot(show: Boolean, shortcut: LockShortcut, torchOn: Boolean, editing: Boolean, actions: LockActions) {
    if (!show || shortcut == LockShortcut.None) {
        Spacer(Modifier.size(54.dp))
        return
    }
    ShortcutButton(
        shortcut = shortcut,
        lit = shortcut == LockShortcut.Flashlight && torchOn,
        enabled = !editing,
        onClick = { if (shortcut == LockShortcut.Flashlight) actions.toggleTorch() else actions.openCamera() },
    )
}

/** Clickable only while editing, without a ripple: the outline is the feedback. */
@Composable
private fun Modifier.editClickable(enabled: Boolean, onClick: () -> Unit): Modifier =
    if (!enabled) this else this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

/**
 * Depth Effect (simplified "foreground cutout" approach, see the implementation report for why
 * full on-device subject segmentation was not wired in): draws the user-picked transparent-PNG
 * subject cutout above everything else (clock, date, widgets), so that subject visually sits in
 * front of the clock while the clock itself sits in front of the plain background wallpaper.
 * The lock screen keeps receiving touches since this layer never draws anything where the PNG
 * is transparent and never intercepts pointer input.
 */
@Composable
private fun DepthEffectForeground(uri: String) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use {
                    android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val image = bitmap ?: return
    Image(
        image, null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
    )
}

/**
 * The extra widget slot directly below the clock, reusing the home-screen widget system
 * ([WidgetBody]) instead of a bespoke renderer. [kindKey] is a [WidgetKind] name, or blank for none.
 */
@Composable
private fun BelowClockWidgetSlot(kindKey: String) {
    val kind = runCatching { com.hoisly.launcher.data.WidgetKind.valueOf(kindKey) }.getOrNull() ?: return
    val size = kind.sizes.firstOrNull() ?: com.hoisly.launcher.data.WidgetSize.Small
    val entry = com.hoisly.launcher.data.WidgetEntry("lockscreen-below-clock", kind, size, photo = null, visualStyle = com.hoisly.launcher.data.WidgetVisualStyle.LiquidGlass)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        com.hoisly.launcher.ui.widgets.WidgetBody(entry, Modifier.size(80.dp * size.span.columns.toFloat(), 80.dp * size.span.rows.toFloat()))
    }
}

/** "Saturday, November 29" in the phone's language, capitalised. */
private fun dateLabel(locale: Locale): String {
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd")
    return SimpleDateFormat(pattern, locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
}
