package com.hoisly.launcher.ui.home

import com.hoisly.launcher.settings.GridAlignment
import com.hoisly.launcher.ui.shape.shapeBorder
import com.hoisly.launcher.ui.widgets.PageWidgetBody
import com.hoisly.launcher.data.PageWidgetEntry
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import com.hoisly.launcher.data.GridSpec
import androidx.compose.ui.unit.Dp
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.settings.HomeBehavior
import com.hoisly.launcher.settings.HomeAction
import com.hoisly.launcher.settings.HomeBinding
import androidx.compose.ui.platform.LocalWindowInfo
import com.hoisly.launcher.ui.shape.IconShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.ui.widgets.WidgetShape
import com.hoisly.launcher.data.WidgetStackEntry
import com.hoisly.launcher.ui.widgets.WidgetBody
import androidx.compose.ui.unit.DpSize
import com.hoisly.launcher.data.PlaceholderEntry
import com.hoisly.launcher.data.itemAtCell
import com.hoisly.launcher.data.packCells
import com.hoisly.launcher.data.span
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.roundToInt
import com.hoisly.launcher.ui.theme.launcherHaptics
import com.hoisly.launcher.ui.theme.Haptics
import com.hoisly.launcher.ui.theme.Motion

/** One home screen page; long-press on empty space enters edit mode, a tap leaves it. */
@Composable
internal fun PageContent(
    page: Int,
    entries: List<HomeEntry>,
    grid: GridSpec,
    metrics: AreaMetrics,
    cells: Map<String, Int>,
    isCurrent: Boolean,
    editMode: Boolean,
    drag: DragController,
    liftedId: String?,
    callbacks: HomeIconCallbacks,
    widgetCallbacks: WidgetCallbacks,
    showGlassPrompt: Boolean,
    onGlassPrompt: () -> Unit,
    /** Enters edit mode; false when the layout is locked. */
    onEnterEdit: () -> Boolean,
    onExitEdit: () -> Unit,
    behavior: HomeBehavior,
    gesturesEnabled: Boolean,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    unlockActive: Boolean = false,
    unlockProgress: () -> Float = { 1f },
) {
    val density = LocalDensity.current
    val haptic = launcherHaptics()
    var origin by remember { mutableStateOf(Offset.Zero) }
    var geometry by remember { mutableStateOf<GridGeometry?>(null) }
    val settings = LocalSettingsState.current
    val currentEntries by rememberUpdatedState(entries)
    val currentCells by rememberUpdatedState(cells)
    val currentAction by rememberUpdatedState(onAction)
    val currentBehavior by rememberUpdatedState(behavior)
    val window = LocalWindowInfo.current
    val enabled = gesturesEnabled && !editMode && window.isWindowFocused
    val currentEnabled by rememberUpdatedState(enabled)
    // Icons handle their own gestures; the page only reacts to touches on empty space.
    fun isOnIcon(local: Offset): Boolean {
        val grid = geometry ?: return false
        val p = origin + local
        val inside = p.x >= grid.origin.x && p.y >= grid.origin.y &&
            p.x < grid.origin.x + grid.cellWidth * grid.columns && p.y < grid.origin.y + grid.cellHeight * grid.rows + maxOf(grid.rowShift, 0f)
        if (!inside) return false
        val spans = currentEntries.map { it.span }
        return itemAtCell(spans, packCells(spans, grid.grid, currentEntries.map { currentCells[it.id] }), grid.cellAt(p), grid.grid) != null
    }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(editMode, enabled, behavior.emptyDoubleTap) {
                detectTapGestures(
                    onDoubleTap = if (enabled && behavior.emptyDoubleTap != HomeAction.None) ({ p ->
                        if (!isOnIcon(p) && currentEnabled && !drag.isDragging) {
                            currentAction(currentBehavior.emptyDoubleTap)
                        }
                    }) else null,
                    onLongPress = {
                        if (!editMode && !isOnIcon(it) && onEnterEdit()) haptic.performHapticFeedback(Haptics.Lift)
                    },
                    onTap = { if (editMode && !isOnIcon(it)) onExitEdit() },
                )
            }
            .homeSwipe(
                enabled = enabled,
                threshold = with(density) { Tokens.SearchSwipeThreshold.toPx() },
                canHandle = { currentBehavior[it] != HomeAction.None },
                stillEnabled = { currentEnabled && !drag.isDragging },
                onAction = {
                    haptic.performHapticFeedback(Haptics.Threshold)
                    currentAction(currentBehavior[it])
                },
            ),
    ) {
        IconGrid(
            entries = entries,
            grid = grid,
            metrics = metrics,
            margins = settings.gridMargins,
            // The vertical position (top / middle / bottom) is gone from the settings: the grid always starts at its top margin.
            alignment = GridAlignment.Top,
            widgetGrid = settings.widgetGrid,
            cells = cells,
            header = if (showGlassPrompt) ({ GlassPrompt(onGlassPrompt) }) else null,
            onGeometry = {
                geometry = it
                if (isCurrent) drag.updatePageGrid(it)
            },
            dropOrigin = drag::takeDropOrigin,
        ) { entry, slot ->
            if (entry is PageWidgetEntry) {
                HomeWidget(
                    entry = entry,
                    slot = slot,
                    editMode = editMode,
                    jiggleSeed = page * 100 + entries.indexOf(entry),
                    callbacks = widgetCallbacks,
                    // The widget's name under it ("Spotify", "Batteries", "Weather"), like iOS.
                    withLabel = true,
                    draggable = true,
                    hidden = entry.id == liftedId,
                    mergeTarget = drag.mergeArmed && drag.mergeCandidate == entry.id,
                    unlockActive = unlockActive,
                    unlockProgress = unlockProgress,
                )
            } else {
                HomeIcon(
                    entry = entry,
                    slot = slot,
                    editMode = editMode,
                    jiggleSeed = page * 100 + entries.indexOf(entry),
                    callbacks = callbacks,
                    hidden = entry.id == liftedId,
                    mergeTarget = drag.mergeArmed && drag.mergeCandidate == entry.id,
                    unlockActive = unlockActive,
                    unlockProgress = unlockProgress,
                )
            }
        }
    }
}

/** Faint outline of an empty App Library slot an app can be dropped into. */
@Composable
internal fun DropMarker(iconSize: Dp, modifier: Modifier = Modifier) {
    val settings = LocalSettingsState.current
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(Motion.MARKER_FADE_MS)) }
    val shape = IconShape(settings.iconCorner)
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .graphicsLayer { this.alpha = alpha.value }
                .size(iconSize)
                .background(DropMarkerFill, shape)
                .shapeBorder(1.dp, DropMarkerStroke, shape),
        )
    }
}

private val DropMarkerFill = Color.White.copy(alpha = 0.10f)
private val DropMarkerStroke = Color.White.copy(alpha = 0.22f)

/**
 * The item under the finger while dragging, iOS style: it lifts off the grid with a spring,
 * grows a little and casts a soft shadow, without its label. No outline marks the target:
 * the other icons make room for it instead.
 */
@Composable
internal fun DraggedIcon(drag: DragController) {
    val session = drag.session?.takeIf { it.active } ?: return
    val size = with(LocalDensity.current) { DpSize(session.itemSize.width.toDp(), session.itemSize.height.toDp()) }
    val lift = remember(session) { Animatable(1f) }
    LaunchedEffect(lift) { lift.animateTo(Motion.LIFT_SCALE, Motion.pop()) }
    val iconCorner = LocalSettingsState.current.iconCorner
    val shape = if (session.entry is PageWidgetEntry) WidgetShape((session.entry as? WidgetEntry)?.size ?: (session.entry as? WidgetStackEntry)?.size) else IconShape(iconCorner)
    Box(
        Modifier
            .offset {
                val topLeft = session.pointer - session.touchOffset
                IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt())
            }
            .graphicsLayer {
                scaleX = lift.value
                scaleY = lift.value
                // The shadow grows in as the item rises.
                shadowElevation = Tokens.DragShadow.toPx() * ((lift.value - 1f) / (Motion.LIFT_SCALE - 1f)).coerceIn(0f, 1f)
                this.shape = shape
                clip = false
            },
    ) {
        when (val entry = session.entry) {
            is AppEntry -> AppIconImage(entry.app, size = size.width)
            is FolderEntry -> FolderIcon(entry, size = size.width)
            is PageWidgetEntry -> PageWidgetBody(entry, Modifier.size(size), live = false)
            is PlaceholderEntry -> Unit
        }
    }
}

/** Card asking to enable the glass effect. Shown on page 1 until wallpaper access is granted. */
@Composable
internal fun GlassPrompt(onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .glass(ContinuousRoundedShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Column {
            Text(stringResource(R.string.glass_prompt_title), color = Tokens.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.glass_prompt_body),
                color = Tokens.TextSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

/** Pill above the dock: "Search" on the first page, page dots while swiping or on other pages. */
@Composable
internal fun PagePill(
    pager: PagerState,
    firstPage: Int,
    pageCount: Int,
    editMode: Boolean,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = pager.currentPage - firstPage
    // Dots in edit mode, while swiping and away from the first page; "Search" otherwise.
    val showDots = pageCount > 1 && (editMode || pager.isScrollInProgress || current != 0)
    AnimatedContent(
        targetState = showDots,
        transitionSpec = { fadeIn(Motion.fade()) togetherWith fadeOut(Motion.fade()) },
        modifier = modifier
            .height(Tokens.PillHeight)
            .widthIn(min = Tokens.PillWidth)
            .glass(com.hoisly.launcher.ui.shape.IosShape(50), profile = GlassProfile.Button)
            .clickable(interactionSource = null, indication = null, enabled = !showDots, onClick = onSearch),
        label = "pill",
    ) { dots ->
        Row(
            Modifier
                .height(Tokens.PillHeight)
                .widthIn(min = Tokens.PillWidth)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (dots) 8.dp else 4.dp, Alignment.CenterHorizontally),
        ) {
            if (dots) {
                repeat(pageCount) { i ->
                    Box(
                        Modifier
                            .size(7.dp)
                            .background(
                                if (i == current) Color.White else Color.White.copy(alpha = 0.35f),
                                CircleShape,
                            ),
                    )
                }
            } else {
                Icon(Icons.Filled.Search, null, tint = Tokens.TextPrimary, modifier = Modifier.size(Tokens.PillIconSize))
                Text("Search", color = Tokens.TextPrimary, fontSize = Tokens.PillTextSize.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
