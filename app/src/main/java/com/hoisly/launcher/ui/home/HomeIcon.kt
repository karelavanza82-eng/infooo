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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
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
    unlockProgress: Float = 1f,
) {
    if (entry is PlaceholderEntry || entry is PageWidgetEntry) return
    val haptic = launcherHaptics()
    val density = LocalDensity.current.density
    val rootView = LocalView.current.rootView
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var columnOrigin by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    val currentEntry by rememberUpdatedState(entry)
    val currentCallbacks by rememberUpdatedState(callbacks)
    // Bounds this icon was tapped with. While the launch surface runs from exactly these bounds, the surface
    // paints the icon, so this copy is hidden: never two icons, and no gap if another icon is tapped meanwhile.
    var tappedBounds by remember { mutableStateOf<Rect?>(null) }
    val launchSource = LocalLaunchSourceBounds.current
    val tapAndLaunch = { e: HomeEntry, b: Rect ->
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
                        tapAndLaunch(currentEntry, bounds)
                        break
                    }
                    if ((change.position - start).getDistance() > viewConfiguration.touchSlop) {
                        change.consume()
                        haptic.performHapticFeedback(Haptics.Lift)
                        currentCallbacks.onDragStart(currentEntry, bounds, columnOrigin + change.position)
                        break
                    }
                }
            }
        }
    } else {
        Modifier.pointerInput(false) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { tapAndLaunch(currentEntry, bounds) },
                onLongPress = { position ->
                    haptic.performHapticFeedback(Haptics.Lift)
                    currentCallbacks.onLongPress(currentEntry, bounds, columnOrigin + position)
                },
            )
        }
    }

    Column(
        modifier
            .width(slot.width)
            .onGloballyPositioned { columnOrigin = it.boundsInWindow().topLeft }
            .graphicsLayer {
                val source = launchSource.value
                if (unlockActive) {
                    // columnOrigin is measured before this layer, so it is the resting position.
                    val fx = UnlockMotion.elementFx(
                        unlockProgress,
                        columnOrigin.x + size.width / 2f,
                        columnOrigin.y + size.height / 2f,
                        rootView.width.toFloat(),
                        rootView.height.toFloat(),
                    )
                    alpha = if (hidden || (source != null && source == tappedBounds)) 0f else fx.alpha
                    scaleX = fx.scale
                    scaleY = fx.scale
                    translationX = fx.translationX
                    translationY = fx.translationY
                    val blurPx = fx.blurDp * density
                    renderEffect = if (blurPx > 0.5f) BlurEffect(blurPx, blurPx, TileMode.Decal) else null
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
        Box(contentAlignment = Alignment.Center) {
            MergeHalo(visible = mergeTarget && entry is AppEntry, size = slot.iconSize)
            val iconModifier = Modifier.onGloballyPositioned { bounds = it.boundsInWindow() }
            // Edit mode hides badges, as on iOS: nothing sits next to the "−" button.
            val badge = if (editMode) IconBadge.Hidden else IconBadge.Shown
            when (entry) {
                is AppEntry -> AppIconImage(entry.app, iconModifier, size = slot.iconSize, dimmed = pressed, badge = badge)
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
                )
            }
        }
    }
}
