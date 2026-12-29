package com.hoisly.launcher.ui.home

import com.hoisly.launcher.data.PageWidgetEntry
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import com.hoisly.launcher.ui.theme.launcherHaptics
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.PlaceholderEntry
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.icon.IconBadge
import com.hoisly.launcher.ui.icon.IconLabel
import com.hoisly.launcher.ui.theme.Haptics

/** What a [HomeIcon] reports back. Bounds and pointers are in window coordinates. */
interface HomeIconCallbacks {
    fun onTap(entry: HomeEntry, iconBounds: Rect)
    /** Normal mode long-press: show the menu (a drag may follow if the finger moves). */
    fun onLongPress(entry: HomeEntry, iconBounds: Rect, pointer: Offset)
    /** Edit mode: the finger moved past the touch slop on this icon. */
    fun onDragStart(entry: HomeEntry, iconBounds: Rect, pointer: Offset)
    fun onRemove(entry: AppEntry)
}

/**
 * One app or folder on the home screen, in the dock or in an open folder, drawn with the
 * [slot] of its area (icon size, touch width and name).
 *
 * Normal mode: tap opens, long-press shows the menu. Edit mode: icons jiggle, apps get a
 * "−" badge instead of their notification badge, dragging starts as soon as the finger moves, taps open folders.
 *
 * @param jiggleSeed varies the jiggle phase per icon (its position works well).
 * @param hidden keeps the slot but draws nothing (the icon is lifted by the menu).
 * @param mergeTarget an app is hovering over this one and will make a folder.
 * @param labelModifier lets an expanding folder reveal names independently of the icons.
 */
@Composable
fun HomeIcon(
    entry: HomeEntry,
    slot: IconSlot,
    editMode: Boolean,
    jiggleSeed: Int,
    callbacks: HomeIconCallbacks,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    mergeTarget: Boolean = false,
    labelModifier: Modifier = Modifier,
    /**
     * Unlock motion: while true this icon plays [UnlockMotion.elementFx] (zoom about the screen centre, lower
     * icons land first). The dock does not use this; the whole DockBar slides instead. [unlockRow] and
     * [unlockDelay] are no longer used and only kept so existing call sites compile.
     */
    unlockActive: Boolean = false,
    unlockRow: Int = 0,
    unlockDelay: Float? = null,
    unlockProgress: () -> Float = { 1f },
) {
    if (entry is PlaceholderEntry || entry is PageWidgetEntry) return
    val haptic = launcherHaptics()
    val density = LocalDensity.current.density
    val rootView = LocalView.current.rootView
    val boundsHolder = remember { WindowBounds() }
    val originHolder = remember { WindowBounds() }
    var pressed by remember { mutableStateOf(false) }
    val currentEntry by rememberUpdatedState(entry)
    val currentCallbacks by rememberUpdatedState(callbacks)
    // Bounds this icon was tapped with. While the launch surface runs from exactly these bounds, the surface
    // paints the icon, so this copy is hidden: never two icons, and no gap if another icon is tapped meanwhile.
    var tappedBounds by remember { mutableStateOf<Rect?>(null) }
    // True begitu tahan-lama terpicu: angkat jari setelahnya tidak boleh membuka aplikasi.
    val held = remember { booleanArrayOf(false) }
    val launchSource = LocalLaunchSourceBounds.current
    val tapAndLaunch = tap@{ e: HomeEntry, b: Rect ->
        if (IconResize.key != null) { IconResize.key = null; return@tap }
        if (e is AppEntry) tappedBounds = b
        currentCallbacks.onTap(e, b)
    }

    // Keyed on the mode so the gesture handler restarts when edit mode toggles.
    val gestures = if (editMode) {
        Modifier.pointerInput(true) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val start = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        tapAndLaunch(currentEntry, boundsHolder.rect)
                        break
                    }
                    if ((change.position - start).getDistance() > viewConfiguration.touchSlop) {
                        change.consume()
                        haptic.performHapticFeedback(Haptics.Lift)
                        currentCallbacks.onDragStart(currentEntry, boundsHolder.rect, originHolder.origin + change.position)
                        break
                    }
                }
            }
        }
    } else {
        // Ketukan saat halaman masih bergeser: pager memakan sentuhan pertama, jadi ditangani di sini.
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!down.isConsumed) return@awaitEachGesture
                held[0] = false
                val downAt = android.os.SystemClock.uptimeMillis()
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    if (!change.pressed) {
                        // Waktu nyata, bukan waktu event: event batal membawa waktu lama (durasinya terbaca 0).
                        if (!held[0] && android.os.SystemClock.uptimeMillis() - downAt < viewConfiguration.longPressTimeoutMillis) {
                            // Pakai posisi ikon saat halaman sudah diam, supaya animasi tutup kembali ke tempatnya.
                            val now = boundsHolder.rect
                            val page = rootView.width.toFloat()
                            val rest = if (page > 0f) now.translate(now.center.x.mod(page) - now.center.x, 0f) else now
                            tapAndLaunch(currentEntry, rest)
                        }
                        break
                    }
                }
            }
        }.pointerInput(false) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { tapAndLaunch(currentEntry, boundsHolder.rect) },
                onLongPress = { position ->
                    held[0] = true
                    haptic.performHapticFeedback(Haptics.Lift)
                    currentCallbacks.onLongPress(currentEntry, boundsHolder.rect, originHolder.origin + position)
                },
            )
        }
    }

    Column(
        modifier
            .width(slot.width * ((entry as? AppEntry)?.iconSpan?.columns ?: 1))
            .trackWindowBounds(originHolder)
            .graphicsLayer {
                val source = launchSource.value
                if (unlockActive) {
                    // the origin is measured before this layer, so it is the resting position.
                    val cx = originHolder.origin.x + size.width / 2f
                    val cy = originHolder.origin.y + size.height / 2f
                    val rw = rootView.width.toFloat()
                    val rh = rootView.height.toFloat()
                    val fx = UnlockMotion.elementFx(unlockProgress(), cx, cy, rw, rh)
                    alpha = if (hidden || (source != null && source == tappedBounds)) 0f else fx.alpha
                    scaleX = fx.scale
                    scaleY = fx.scale
                    translationX = fx.translationX
                    translationY = fx.translationY
                    // Tanpa blur per elemen saat unlock: bagian paling berat di GPU.
                    renderEffect = null
                } else {
                    alpha = if (hidden || (source != null && source == tappedBounds)) 0f else 1f
                    translationX = 0f
                    translationY = 0f
                    renderEffect = null
                }
            }
            .jiggle(editMode, jiggleSeed)
            .then(gestures),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Press: the icon sinks under the finger and springs back.
        val pressScale = androidx.compose.animation.core.animateFloatAsState(
            if (pressed) 0.88f else 1f,
            androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 700f),
            label = "ikon-tekan",
        )
        var preview by remember { mutableStateOf<com.hoisly.launcher.data.Span?>(null) }
        androidx.compose.foundation.layout.BoxWithConstraints(contentAlignment = Alignment.TopCenter) {
        val own = (entry as? AppEntry)?.iconSpan ?: com.hoisly.launcher.data.Span.One
        val shown = preview ?: own
        val body = if (shown == com.hoisly.launcher.data.Span.One) null else widgetBodySize(
            androidx.compose.ui.unit.DpSize(maxWidth / own.columns * shown.columns, maxHeight / own.rows * shown.rows),
            shown, false, slot.iconSize, slot.showLabel,
        )
        // Ukuran ikon berubah dengan animasi pegas, bukan loncat.
        val bounce = androidx.compose.animation.core.spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.7f, stiffness = 380f)
        val width by androidx.compose.animation.core.animateDpAsState(body?.width ?: slot.iconSize, bounce, label = "lebar-ikon")
        val height by androidx.compose.animation.core.animateDpAsState(body?.height ?: slot.iconSize, bounce, label = "tinggi-ikon")
        val large = body != null || kotlin.math.abs((width - slot.iconSize).value) > 0.5f || kotlin.math.abs((height - slot.iconSize).value) > 0.5f
        Box(
            Modifier.graphicsLayer { scaleX = pressScale.value; scaleY = pressScale.value },
            contentAlignment = Alignment.Center,
        ) {
            MergeHalo(visible = mergeTarget && entry is AppEntry, size = slot.iconSize)
            val iconModifier = Modifier.trackWindowBounds(boundsHolder)
            // Edit mode hides badges, as on iOS: nothing sits next to the "−" button.
            val badge = if (editMode) IconBadge.Hidden else IconBadge.Shown
            when (entry) {
                is AppEntry -> if (!large) AppIconImage(entry.app, iconModifier, size = slot.iconSize, dimmed = pressed, badge = badge)
                    else LargeAppTile(entry, androidx.compose.ui.unit.DpSize(width, height), slot, iconModifier, pressed, badge)
                is FolderEntry -> FolderIcon(entry, iconModifier, size = slot.iconSize, highlighted = mergeTarget, badge = badge)
                is PlaceholderEntry, is PageWidgetEntry -> Unit
            }
            if (editMode && entry is AppEntry) {
                RemoveBadge(
                    onClick = { callbacks.onRemove(entry) },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-8).dp, y = (-8).dp),
                )
            }
            if (entry is AppEntry && IconResize.key == entry.id && !editMode) {
                androidx.activity.compose.BackHandler { IconResize.key = null }
                CornerHandles(entry.iconSpan, { boundsHolder.rect.size }, { preview = it }) { IconResize.apply(entry.id, it) }
            }
        }
        }
        if (slot.showLabel) {
            LabelSpacer(slot.labelGap)
            Box(labelModifier) {
                IconLabel(
                    when (entry) {
                        is AppEntry -> entry.app.label
                        is FolderEntry -> entry.name
                        is PlaceholderEntry, is PageWidgetEntry -> ""
                    },
                    scale = slot.labelScale,
                    onWallpaper = true,
                )
            }
        }
    }
}
