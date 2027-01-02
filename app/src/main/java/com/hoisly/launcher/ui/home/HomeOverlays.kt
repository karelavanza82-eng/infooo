package com.hoisly.launcher.ui.home

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.runtime.produceState
import com.hoisly.launcher.ui.widgets.WidgetProviderGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.LauncherViewModel
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.FolderEntry
import com.hoisly.launcher.data.HomeState
import com.hoisly.launcher.data.AppLibraryState
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.data.WidgetVisualStyle
import com.hoisly.launcher.data.PageWidgetEntry
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.ui.library.CategoryChooser
import com.hoisly.launcher.ui.library.CategoryOverlay
import com.hoisly.launcher.ui.library.LibraryCallbacks
import com.hoisly.launcher.ui.menu.ContextMenuOverlay
import com.hoisly.launcher.ui.menu.WidgetMenuActions
import com.hoisly.launcher.ui.search.SearchCallbacks
import com.hoisly.launcher.ui.search.SearchOverlay
import com.hoisly.launcher.ui.widgets.WidgetGallery
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.performance.PerformanceFx
import com.hoisly.launcher.ui.theme.Motion

/**
 * Everything drawn above the home screen pages: the edit-mode bar, an open folder or App
 * Library category, search, the long-press menu, the widget gallery and dialogs.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeOverlays(
    vm: LauncherViewModel,
    actions: LauncherActions,
    state: HomeState,
    drag: DragController,
    library: AppLibraryState?,
    visibleApps: List<AppInfo>,
    folderIcons: HomeIconCallbacks,
    libraryCallbacks: LibraryCallbacks,
    searchCallbacks: SearchCallbacks,
    widgetMenu: WidgetMenuActions,
    onAddWidget: (WidgetKind, WidgetSize, WidgetVisualStyle, Int) -> Unit,
    onAddAppWidget: (AppWidgetProviderInfo) -> Unit,
    onAddStack: (WidgetSize) -> Unit,
) {
    val menu by vm.menu.collectAsStateWithLifecycle()
    val editMode by vm.editMode.collectAsStateWithLifecycle()
    val openFolder by vm.openFolder.collectAsStateWithLifecycle()
    val removeRequest by vm.removeRequest.collectAsStateWithLifecycle()
    val iconPackEdit by vm.iconPackEdit.collectAsStateWithLifecycle()
    val quoteEdit by vm.quoteEdit.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val openGroupId by vm.library.openGroup.collectAsStateWithLifecycle()
    val chooserApp by vm.library.choosingCategory.collectAsStateWithLifecycle()
    val gallery by vm.widgetGallery.collectAsStateWithLifecycle()
    val widgetManager by vm.widgetManager.collectAsStateWithLifecycle()
    val editingStack by vm.stacks.editing.collectAsStateWithLifecycle()

    var savePresetOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val presetMessage by vm.presetMessage.collectAsStateWithLifecycle()
    val toastContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(presetMessage) {
        presetMessage?.let { android.widget.Toast.makeText(toastContext, it, android.widget.Toast.LENGTH_LONG).show(); vm.presetMessage.value = null }
    }
    if (savePresetOpen) SavePresetDialog(
        onSave = { n -> savePresetOpen = false; vm.saveHomePreset(n) },
        onDismiss = { savePresetOpen = false },
    )

    var iconColorsOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    if (iconColorsOpen) com.hoisly.launcher.ui.icon.IconColorCustomizePanel(
        settings = LocalSettingsState.current,
        onUpdate = { change -> vm.settings.update(change) },
        onDismiss = { iconColorsOpen = false },
        sample = visibleApps.firstOrNull { it.packageName.contains("weather") } ?: visibleApps.firstOrNull { it.packageName == "com.whatsapp" } ?: visibleApps.firstOrNull(),
    )

    AnimatedVisibility(
        visible = editMode,
        enter = fadeIn(Motion.fade()),
        exit = fadeOut(Motion.fade()),
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .padding(top = 4.dp),
    ) {
        EditTopBar(
            onDone = vm::exitEditMode,
            onAddWidget = vm::openWidgetGallery,
            onCustomize = { iconColorsOpen = true; vm.exitEditMode() },
            onWallpapers = actions::openWallpaperPicker,
            onManageWidgets = vm::openWidgetManager,
            onRemoveEmptyPages = vm::removeEmptyPages,
            // Saving happens on the Preset Hoisly page, which shows the real Home as the photo of the preset.
            onSavePreset = {
                toastContext.startActivity(
                    android.content.Intent(toastContext, com.hoisly.launcher.SettingsActivity::class.java)
                        .putExtra(com.hoisly.launcher.SettingsActivity.EXTRA_ROUTE, com.hoisly.launcher.SettingsActivity.ROUTE_PRESETS),
                )
            },
            performanceMode = LocalSettingsState.current.performanceMode,
            onPerformanceMode = { on ->
                vm.settings.update { it.copy(performanceMode = on) }
                if (on) PerformanceFx.play()
            },
        )
    }


    FolderOverlay(
        open = openFolder,
        folder = openFolder?.let { state.findEntry(it.id) as? FolderEntry },
        editMode = editMode,
        startResizeMode = openFolder?.editingSize == true,
        drag = drag,
        iconCallbacks = folderIcons,
        onClose = vm::closeFolder,
        onRename = vm::renameFolder,
        onResize = { w, h -> vm.settings.update { it.copy(folders = it.folders.copy(width = w, height = h).sanitized()) } },
    )

    // Looked up by id each time: a rename shows at once; a group that was deleted or lost its
    // last app (hidden, uninstalled) closes.
    val openGroup = openGroupId?.let { id -> library?.cards?.firstOrNull { it.id == id } }
    if (openGroupId != null && library != null && openGroup == null) LaunchedEffect(openGroupId) { vm.library.close() }
    CategoryOverlay(group = openGroup, callbacks = libraryCallbacks, onClose = vm.library::close, drag = drag)

    SearchOverlay(
        mode = search,
        apps = visibleApps,
        suggestions = vm.launchStats.suggestions(visibleApps, 8),
        callbacks = searchCallbacks,
    )

    // Apps with widgets, read (off the main thread) each time the gallery opens.
    val appWidgets by produceState(emptyList<WidgetProviderGroup>(), gallery) {
        if (gallery) value = withContext(Dispatchers.IO) { vm.appWidgets.providers() }
    }
    WidgetGallery(
        visible = gallery,
        appWidgets = appWidgets,
        onAdd = onAddWidget,
        onAddApp = onAddAppWidget,
        onAddStack = onAddStack,
        onClose = vm::closeWidgetGallery,
    )

    ManageWidgetsDialog(
        visible = widgetManager,
        widgets = (state.pages.flatten() + state.today).filterIsInstance<PageWidgetEntry>().flattenForManagement(),
        onRemove = vm::removeWidget,
        onClose = vm::closeWidgetManager,
    )

    var tileApp by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.hoisly.launcher.data.AppInfo?>(null) }
    tileApp?.let { app ->
        val context = androidx.compose.ui.platform.LocalContext.current
        val global = LocalSettingsState.current
        com.hoisly.launcher.ui.icon.IconColorCustomizePanel(
            settings = com.hoisly.launcher.ui.icon.AppTiles.settingsFor(app.key, global),
            onUpdate = { change ->
                val tiles = com.hoisly.launcher.ui.icon.AppTiles
                tiles.set(context, app.key, change(tiles.settingsFor(app.key, global)))
            },
            onDismiss = { tileApp = null },
            sample = app,
            appTitle = app.label,
            onReset = { com.hoisly.launcher.ui.icon.AppTiles.reset(context, app.key); tileApp = null },
        )
    }

    ContextMenuOverlay(
        target = menu,
        dockIsFull = vm.dockIsFull(),
        repository = vm.repository,
        onDismiss = vm::closeMenu,
        onToggleDock = vm::toggleDock,
        onHide = vm::hideApp,
        onEditHome = vm::enterEditMode,
        onRenameFolder = { entry, bounds -> vm.openFolder(entry.id, bounds, renaming = true) },
        onEditFolderSize = { entry, bounds -> vm.openFolder(entry.id, bounds, editingSize = true) },
        onAddToHome = vm::addToHome,
        library = remember(vm) { libraryMenuActions(vm) },
        widgetActions = widgetMenu,
        actions = actions,
        onEditIconPack = { vm.iconPackEdit.value = it },
        onTileColor = { tileApp = it },
    )

    iconPackEdit?.let { app ->
        val customIcons = com.hoisly.launcher.settings.LocalSettingsState.current.customIcons
        com.hoisly.launcher.ui.settings.AppIconPackEditor(
            app = app,
            onReset = if (app.key in customIcons) ({ vm.settings.resetCustomIcon(app.key) }) else null,
            onDismiss = { vm.iconPackEdit.value = null },
        )
    }

    CategoryChooser(
        app = chooserApp,
        library = library,
        onAssign = vm.library::assign,
        onDismiss = vm.library::closeCategoryChooser,
    )

    StackEditor(
        stack = editingStack?.let(state::findStack),
        actions = remember(vm) { stackEditorActions(vm) },
    )

    val editedWidget = quoteEdit?.let { id ->
        (state.pages.flatten() + state.today).filterIsInstance<PageWidgetEntry>().flattenForManagement()
            .filterIsInstance<WidgetEntry>().firstOrNull { it.id == id }
    }
    com.hoisly.launcher.ui.widgets.WidgetColorPanel()
    QuoteEditDialog(
        entry = editedWidget?.takeIf { it.kind == WidgetKind.Quote },
        onSave = { text, author -> quoteEdit?.let { id -> vm.setWidgetQuote(id, text, author) } },
        onDismiss = { vm.quoteEdit.value = null },
    )
    // Countdown widgets keep their whole setting as one encoded string in the quote text field.
    RefEditDialog(
        entry = editedWidget?.takeIf { it.kind == WidgetKind.Countdown || it.kind == WidgetKind.CountdownList },
        onPickPhoto = { id -> actions.pickWidgetPhoto(id) },
        onRemovePhoto = vm::clearWidgetPhoto,
        onSave = { encoded -> quoteEdit?.let { id -> vm.setWidgetQuote(id, encoded, null) } },
        onDismiss = { vm.quoteEdit.value = null },
    )

    removeRequest?.let { app ->
        RemoveAppDialog(
            app = app,
            onRemoveFromHome = { vm.removeFromHome(app) },
            onUninstall = {
                vm.removeRequest.value = null
                actions.uninstall(app)
            },
            onDismiss = { vm.removeRequest.value = null },
        )
    }
}


