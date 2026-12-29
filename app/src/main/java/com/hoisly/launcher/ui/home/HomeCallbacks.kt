package com.hoisly.launcher.ui.home

import com.hoisly.launcher.data.PageWidgetEntry
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.hoisly.launcher.LauncherViewModel
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.DropPosition
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.AppWidgetEntry
import com.hoisly.launcher.data.Span
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.data.WidgetStackEntry
import com.hoisly.launcher.ui.menu.LibraryMenuActions
import com.hoisly.launcher.ui.menu.WidgetMenuActions
import com.hoisly.launcher.ui.widgets.MediaWidgetBridge
import com.hoisly.launcher.ui.widgets.suggestionAt
import com.hoisly.launcher.data.PlaceholderEntry
import com.hoisly.launcher.ui.library.LibraryCallbacks
import com.hoisly.launcher.ui.search.SearchCallbacks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Connects icon gestures to the view model and the drag controller for one [source]. */
internal fun iconCallbacks(
    vm: LauncherViewModel,
    actions: LauncherActions,
    drag: DragController,
    source: DragSource,
): HomeIconCallbacks = object : HomeIconCallbacks {
    override fun onTap(entry: HomeEntry, iconBounds: Rect) {
        when (entry) {
            is AppEntry -> if (!vm.editMode.value) {
                val folder = vm.openFolder.value?.iconBounds
                vm.folderReturn = if (source == DragSource.Folder && folder != null) {
                    // Mengecil masuk ke tengah ikon folder.
                    val half = folder.width * 0.17f
                    iconBounds to Rect(folder.center.x - half, folder.center.y - half, folder.center.x + half, folder.center.y + half)
                } else null
                if (source == DragSource.Folder) vm.closeFolder()
                actions.launch(entry.app, iconBounds)
            }
            is FolderEntry -> vm.openFolder(entry.id, iconBounds)
            is PlaceholderEntry, is PageWidgetEntry -> Unit
        }
    }

    override fun onLongPress(entry: HomeEntry, iconBounds: Rect, pointer: Offset) {
        vm.openMenu(entry, iconBounds, inDock = source == DragSource.Dock)
        // A locked layout shows the menu, but the icon can't be dragged out of it.
        if (vm.canArrange) drag.prepare(entry, source, iconBounds, pointer)
    }

    override fun onDragStart(entry: HomeEntry, iconBounds: Rect, pointer: Offset) {
        if (vm.canArrange) drag.start(entry, source, iconBounds, pointer)
    }

    override fun onRemove(entry: AppEntry) {
        vm.removeRequest.value = entry.app
    }
}

/**
 * Widget gestures: a tap does what the widget is about (open the clock, the calendar…),
 * a long-press opens the widget menu and, on home pages, may turn into a drag.
 */
internal fun widgetCallbacks(
    vm: LauncherViewModel,
    actions: LauncherActions,
    drag: DragController,
    onToday: Boolean,
): WidgetCallbacks = object : WidgetCallbacks {
    private val menu = widgetMenuActions(vm, actions)

    override fun resizeSizes(entry: PageWidgetEntry): List<Span> =
        if (vm.settings.state.value.layoutLocked) emptyList() else menu.sizes(entry).filter { menu.isSizeAvailable(entry, it) || it == entry.span }

    override fun onResize(entry: PageWidgetEntry, span: Span) = vm.resizeWidget(entry.id, span)

    override fun onTap(entry: PageWidgetEntry, position: Offset, bounds: Rect) {
        // Other apps' widgets handle their own taps.
        if (vm.editMode.value || entry !is WidgetEntry) return
        val environment = vm.widgetEnvironment.value
        when (entry.kind) {
            // The whole widget opens the clock, wherever the finger lands (text, digits, ring).
            WidgetKind.Clock, WidgetKind.DigitalClock, WidgetKind.BoldClock -> actions.openClock()
            WidgetKind.Calendar, WidgetKind.Agenda, WidgetKind.DateBig -> if (environment.calendarAllowed) actions.openCalendar() else actions.requestCalendarPermission()
            WidgetKind.Weather -> actions.openWeatherSettings()
            WidgetKind.Photo -> if (entry.photo == null) actions.pickWidgetPhoto(entry.id) else actions.openWidgetPhoto(entry.id)
            WidgetKind.Battery, WidgetKind.DeviceBattery -> actions.openBatterySettings()
            WidgetKind.Music -> MediaWidgetBridge.onTap(position.x, position.y, wide = entry.size != WidgetSize.Small)
            WidgetKind.Suggestions -> suggestionAt(entry, environment.suggestions, position)?.let { actions.launch(it, bounds) }
            // Tap a quote to write your own text.
            WidgetKind.Quote, WidgetKind.Countdown, WidgetKind.CountdownList -> vm.quoteEdit.value = entry.id
            // Album card: the round button toggles play / pause, anywhere else opens the player.
            WidgetKind.AlbumArt -> MediaWidgetBridge.onTapAlbum(position.x, position.y, tall = entry.size == WidgetSize.Tall)
            // These two use the weather place: without one, a tap opens the place settings.
            WidgetKind.SunProgress, WidgetKind.Prayer -> if (environment.weather.place == null) actions.openWeatherSettings()
            else -> Unit
        }
    }

    override fun onLongPress(entry: PageWidgetEntry, bounds: Rect, pointer: Offset) {
        // The clock widgets open their own settings on a long press; then the generic widget menu stays closed.
        if (com.hoisly.launcher.ui.widgets.WidgetCustomizeBridge.consumeIfHandled(entry.id)) return
        vm.openMenu(entry, bounds, inDock = false)
        if (!onToday && vm.canArrange) drag.prepare(entry, DragSource.Page, bounds, pointer)
    }

    override fun onDragStart(entry: PageWidgetEntry, bounds: Rect, pointer: Offset) {
        if (!onToday && vm.canArrange) drag.start(entry, DragSource.Page, bounds, pointer)
    }

    override fun onRemove(entry: PageWidgetEntry) = vm.removeWidget(entry.id)

    override fun onStackSettled(stackId: String, index: Int) = vm.stacks.show(stackId, index)
}

internal fun widgetMenuActions(vm: LauncherViewModel, actions: LauncherActions): WidgetMenuActions = object : WidgetMenuActions {
    override fun resize(id: String, span: Span) = vm.resizeWidget(id, span)
    override fun remove(id: String) = vm.removeWidget(id)
    override fun pickPhoto(id: String) {
        vm.closeMenu()
        actions.pickWidgetPhoto(id)
    }

    override fun clearPhoto(id: String) {
        vm.closeMenu()
        vm.clearWidgetPhoto(id)
    }

    override fun sizes(widget: PageWidgetEntry): List<Span> = when (widget) {
        is WidgetEntry -> widget.kind.sizesFor(widget.variant).map { it.span }
        is AppWidgetEntry -> vm.appWidgets.info(widget.appWidgetId)?.let { vm.appWidgets.spans(it, vm.state.value.grid) } ?: listOf(widget.span)
        // Every size one of its widgets takes; the others are shown but unavailable.
        is WidgetStackEntry -> widget.items.flatMap(::sizes).filter { span -> WidgetSize.entries.any { it.span == span } }.distinct()
            .sortedWith(compareBy({ it.columns * it.rows }, { it.columns }))
    }

    override fun isSizeAvailable(widget: PageWidgetEntry, span: Span): Boolean =
        widget !is WidgetStackEntry || widget.items.all { span in sizes(it) }

    override fun editStack(id: String) = vm.stacks.openEditor(id)

    override fun editColors(id: String) {
        vm.closeMenu()
        com.hoisly.launcher.ui.widgets.WidgetColors.editing = id
    }

    override fun chooseCity(id: String) {
        vm.closeMenu()
        com.hoisly.launcher.ui.widgets.WidgetColors.cityRequest = id
    }

    override fun cycleTextColor(id: String) {
        vm.closeMenu()
        vm.cycleWidgetTextColor(id)
    }
}

internal fun stackEditorActions(vm: LauncherViewModel): StackEditorActions = object : StackEditorActions {
    override fun move(stackId: String, from: Int, to: Int) = vm.stacks.move(stackId, from, to)
    override fun remove(stackId: String, itemId: String) = vm.stacks.remove(stackId, itemId)
    override fun takeOut(stackId: String, itemId: String) = vm.stacks.takeOut(stackId, itemId)
    override fun close() = vm.stacks.closeEditor()
}

internal fun libraryCallbacks(vm: LauncherViewModel, actions: LauncherActions, drag: DragController): LibraryCallbacks = object : LibraryCallbacks {
    override fun onLaunch(app: AppInfo, bounds: Rect) {
        vm.library.close()
        actions.launch(app, bounds)
    }

    override fun onLongPress(app: AppInfo, bounds: Rect, pointer: Offset) {
        val entry = AppEntry(app)
        vm.openMenu(entry, bounds, inDock = false, inLibrary = true)
        if (vm.canArrange) drag.prepare(entry, DragSource.Library, bounds, pointer)
    }
}

internal fun libraryMenuActions(vm: LauncherViewModel): LibraryMenuActions = object : LibraryMenuActions {
    override fun isPinned(app: AppInfo): Boolean = vm.library.isPinned(app)
    override fun togglePin(app: AppInfo) = vm.library.togglePin(app)
    override fun chooseCategory(app: AppInfo) = vm.library.chooseCategory(app)
}

internal fun searchCallbacks(vm: LauncherViewModel, actions: LauncherActions): SearchCallbacks = object : SearchCallbacks {
    override fun onLaunch(app: AppInfo, bounds: Rect) {
        vm.closeSearch()
        actions.launch(app, bounds)
    }

    override fun onLongPress(app: AppInfo, bounds: Rect) = vm.openMenu(AppEntry(app), bounds, inDock = false)

    override fun onWebSearch(query: String) {
        vm.closeSearch()
        actions.webSearch(query)
    }

    override fun onClose() = vm.closeSearch()
}

/** [firstHomePage] is the pager index of home page 0 (the Today page comes before it). */
internal class HomeDragCallbacks(
    private val vm: LauncherViewModel,
    private val scope: CoroutineScope,
    private val pager: PagerState,
    private val firstHomePage: () -> Int,
) : DragController.Callbacks {
    override fun onDragActivated() {
        vm.enterEditMode()
    }

    override fun onDrop(id: String, position: DropPosition) = vm.drop(id, position)

    override fun onFlipPage(page: Int) {
        vm.library.close()
        scope.launch { pager.animateScrollToPage(page + firstHomePage()) }
    }

    override fun onLeaveFolder() = vm.closeFolder()
}
