package com.hoisly.launcher.ui.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import com.hoisly.launcher.ui.glass.LiquidMorphPanel
import com.hoisly.launcher.ui.glass.MORPH_OPEN_MS
import com.hoisly.launcher.ui.glass.MORPH_CLOSE_MS
import com.hoisly.launcher.ui.shape.iosCorner
import android.content.pm.ShortcutInfo
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.MenuTarget
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.ui.shape.shapeBorder
import com.hoisly.launcher.ui.widgets.PageWidgetBody
import com.hoisly.launcher.data.Span
import com.hoisly.launcher.data.PageWidgetEntry
import com.hoisly.launcher.data.WidgetStackEntry
import androidx.compose.material.icons.outlined.Layers
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.ui.widgets.WidgetSizeGlyph
import androidx.compose.material.icons.outlined.Image
import androidx.compose.foundation.layout.Arrangement
import com.hoisly.launcher.ui.widgets.WidgetBody
import com.hoisly.launcher.data.PlaceholderEntry
import com.hoisly.launcher.data.AppRepository
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.settings.MenuAction
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.home.LauncherActions
import com.hoisly.launcher.ui.home.FolderIcon
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.icon.LocalIconLoader
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.theme.Tokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.hoisly.launcher.ui.theme.Motion
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.lockscreen.LockGlassStyle

/**
 * iOS-style long-press menu.
 *
 * Dims the screen, "lifts" a sharp copy of the pressed icon above the blurred home screen
 * and shows a menu card next to it. The card opens below the icon, or above it when there
 * is no room (dock icons). Items are reversed when the card is above, so the app shortcuts
 * always stay closest to the icon, like in the reference screenshots.
 */
@Composable
fun ContextMenuOverlay(
    target: MenuTarget?,
    dockIsFull: Boolean,
    repository: AppRepository,
    onDismiss: () -> Unit,
    onToggleDock: (HomeEntry) -> Unit,
    onHide: (AppInfo) -> Unit,
    onEditHome: () -> Unit,
    onRenameFolder: (FolderEntry, Rect) -> Unit,
    onEditFolderSize: (FolderEntry, Rect) -> Unit,
    onAddToHome: (AppInfo) -> Unit,
    library: LibraryMenuActions,
    widgetActions: WidgetMenuActions,
    actions: LauncherActions,
    onEditIconPack: (AppInfo) -> Unit = {},
    onTileColor: (AppInfo) -> Unit = {},
) {
    // Keep showing the last target while the close animation runs.
    val lastTarget = remember { mutableStateOf<MenuTarget?>(null) }
    SideEffect { if (target != null) lastTarget.value = target }
    // Read only in draw/layer lambdas: the animation itself never recomposes the menu.
    val progress = animateFloatAsState(
        targetValue = if (target != null) 1f else 0f,
        animationSpec = Motion.pop(),
        label = "menu",
    )
    // Jam efek cair (ms), sama dengan Add Shortcut di Control Center.
    val morph = remember { Animatable(0f) }
    LaunchedEffect(target != null) {
        val end = if (target != null) MORPH_OPEN_MS.toFloat() else 0f
        val time = if (target != null) (MORPH_OPEN_MS - morph.value).toInt() else MORPH_CLOSE_MS
        morph.animateTo(end, tween(time.coerceAtLeast(1), easing = LinearEasing))
    }
    val settled by remember { derivedStateOf { progress.value < 0.01f && morph.value < 1f } }
    val current = target ?: lastTarget.value ?: return
    if (target == null && settled) return

    val settings = LocalSettingsState.current
    val widget = current.entry as? PageWidgetEntry
    val entries = if (widget != null) {
        widgetEntries(widget, settings.hiddenMenuActions, settings.layoutLocked, onEditHome, widgetActions)
    } else {
        buildEntries(current, settings, dockIsFull, onDismiss, onToggleDock, onHide, onEditHome, onRenameFolder, onEditFolderSize, onAddToHome, library, actions, onEditIconPack, onTileColor)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Color.Black, alpha = settings.menuDim * progress.value) }
            .then(
                if (target != null) Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } }
                else Modifier
            ),
    ) {
        val density = LocalDensity.current
        val bounds: Rect = current.iconBounds
        val screenWidthPx = constraints.maxWidth
        val screenHeightPx = constraints.maxHeight
        val bottomInsetPx = WindowInsets.navigationBars.getBottom(density)

        // Decide the side before measuring, because the item order depends on it.
        val estimatedHeightPx = with(density) {
            entries.size * Tokens.MenuItemHeight.roundToPx() + 2 * Tokens.MenuVerticalPadding.roundToPx() +
                if (widget != null) SizeRowHeight.roundToPx() else 0
        }
        val gapPx = with(density) { 12.dp.roundToPx() }
        val above = bounds.bottom + gapPx + estimatedHeightPx > screenHeightPx - bottomInsetPx
        val alignRight = bounds.center.x > screenWidthPx / 2f

        // Lifted copy of the icon.
        val liftedModifier = Modifier
            .offset { IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()) }
            .graphicsLayer {
                val scale = 1f + 0.05f * progress.value
                scaleX = scale
                scaleY = scale
            }
        val liftedSize = with(density) { bounds.width.toDp() }
        when (val entry = current.entry) {
            is AppEntry -> AppIconImage(app = entry.app, size = liftedSize, modifier = liftedModifier)
            is FolderEntry -> FolderIcon(entry, liftedModifier, size = liftedSize)
            is PageWidgetEntry -> PageWidgetBody(entry, liftedModifier.size(liftedSize, with(density) { bounds.height.toDp() }), live = false)
            is PlaceholderEntry -> Unit
        }

        Layout(
            content = {
                MenuCard(
                    entries = if (above) entries.asReversed() else entries,
                    repository = repository,
                    header = widget?.takeIf { !settings.layoutLocked }?.let { w -> widgetActions.sizes(w).takeIf { it.size > 1 } }?.let { sizes ->
                        {
                            WidgetSizeRow(widget, sizes, available = { widgetActions.isSizeAvailable(widget, it) }) { span ->
                                widgetActions.resize(widget.id, span)
                            }
                        }
                    },
                    ms = { morph.value },
                    closing = target == null,
                    originX = if (alignRight) 1f else 0f,
                    originY = if (above) 1f else 0f,
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            // All items turned off in settings: no card, only the lifted icon (it can still be dragged).
            val card = measurables.firstOrNull()?.measure(constraints.copy(minWidth = 0, minHeight = 0))
                ?: return@Layout layout(constraints.maxWidth, constraints.maxHeight) {}
            val margin = 16.dp.roundToPx()
            val x = (if (alignRight) bounds.right - card.width else bounds.left).roundToInt()
                .coerceIn(margin, (constraints.maxWidth - card.width - margin).coerceAtLeast(margin))
            val y = (if (above) bounds.top - gapPx - card.height else bounds.bottom + gapPx).roundToInt()
                .coerceIn(margin, (constraints.maxHeight - card.height - margin).coerceAtLeast(margin))
            layout(constraints.maxWidth, constraints.maxHeight) { card.place(x, y) }
        }
    }
}

/** Solid list with no dividers, a soft edge highlight and large continuous corners, like iOS27L. */
@Composable
internal fun MenuCard(
    entries: List<MenuItem>,
    repository: AppRepository?,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    ms: () -> Float = { MORPH_OPEN_MS.toFloat() },
    closing: Boolean = false,
    originX: Float = 0f,
    originY: Float = 0f,
) {
    // Every item can be turned off in settings: then only the lifted icon is shown.
    if (entries.isEmpty() && header == null) return
    // Same liquid glass as the lock-screen tiles (blurred wallpaper + depth lens). The open/close animation is unchanged.
    LockGlassStyle {
        LiquidMorphPanel(
            ms = ms, closing = closing, originX = originX, originY = originY,
            surface = {
                val glassShape = ContinuousRoundedShape(Tokens.MenuRadius)
                Box(Modifier.clip(glassShape).glass(glassShape, tint = Color.White.copy(alpha = 0.14f), profile = GlassProfile.Panel))
            },
            modifier = modifier,
        ) {
            Column(Modifier.width(Tokens.MenuWidth).padding(vertical = Tokens.MenuVerticalPadding)) {
                header?.invoke()
                entries.forEach { MenuRow(it, repository) }
            }
        }
    }
}

/** Height of the widget size buttons row, with its padding. */
private val SizeRowHeight = 50.dp

/** What the widget menu can do. */
interface WidgetMenuActions {
    fun resize(id: String, span: Span)
    /** Sizes the widget can take, in cells. */
    fun sizes(widget: PageWidgetEntry): List<Span>
    /** False for a size a stack can't take because one of its widgets doesn't support it. */
    fun isSizeAvailable(widget: PageWidgetEntry, span: Span): Boolean = true
    fun remove(id: String)
    fun pickPhoto(id: String)
    /** Removes the photo / video background of a widget. */
    fun clearPhoto(id: String) {}
    fun editStack(id: String)
    fun cycleTextColor(id: String)
    fun editColors(id: String)
    fun chooseCity(id: String)
}

/** One button per size; the current one is highlighted, unavailable ones are dimmed. */
@Composable
private fun WidgetSizeRow(widget: PageWidgetEntry, sizes: List<Span>, available: (Span) -> Boolean, onResize: (Span) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (sizes.size > 4) 4.dp else 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        // Up to seven sizes (short, long, wide, tall...): the buttons share the menu width instead of overflowing it.
        sizes.forEach { size ->
            val current = size == widget.span
            val enabled = !current && available(size)
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(iosCorner(12.dp))
                    .background(if (current) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable(enabled = enabled) { onResize(size) },
                contentAlignment = Alignment.Center,
            ) { WidgetSizeGlyph(size, if (current || enabled) Tokens.TextPrimary else Tokens.TextSecondary.copy(alpha = 0.3f)) }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, repository: AppRepository?) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val color = when {
        !item.enabled -> Tokens.TextSecondary
        item.destructive -> Tokens.Destructive
        else -> Tokens.TextPrimary
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(Tokens.MenuItemHeight)
            .background(if (pressed) Color.White.copy(alpha = 0.1f) else Color.Transparent)
            .clickable(interaction, indication = null, enabled = item.enabled, onClick = item.onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when (val icon = item.icon) {
                is MenuIcon.Vector -> Icon(icon.image, null, tint = color, modifier = Modifier.size(22.dp))
                is MenuIcon.Shortcut -> if (repository != null) ShortcutIcon(icon.shortcut, repository)
                MenuIcon.MinusCircle -> MinusCircleIcon(color)
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(item.label, color = color, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ShortcutIcon(shortcut: ShortcutInfo, repository: AppRepository) {
    val resources = LocalResources.current
    val loader = LocalIconLoader.current
    val image: ImageBitmap? by produceState<ImageBitmap?>(null, shortcut.id) {
        // Loading and styling the icon is binder and pixel work: keep it off the main thread.
        value = withContext(Dispatchers.IO) {
            repository.shortcutIcon(shortcut, resources.displayMetrics.densityDpi)?.let(loader::render)
        }
    }
    image?.let {
        Image(it, null, Modifier.size(22.dp).clip(iosCorner(6.dp)))
    }
}

/** The "minus.circle" SF Symbol used by iOS for "Remove App". */
@Composable
private fun MinusCircleIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = 1.6.dp.toPx()
        val radius = size.minDimension / 2 - stroke
        drawCircle(color, radius, style = Stroke(stroke))
        val half = radius * 0.5f
        drawLine(color, Offset(center.x - half, center.y), Offset(center.x + half, center.y), stroke)
    }
}
