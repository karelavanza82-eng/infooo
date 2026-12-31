package com.hoisly.launcher

import com.hoisly.launcher.data.WidgetTextColor
import com.hoisly.launcher.ui.home.AppTransition
import com.hoisly.launcher.ui.home.AppTransitionPhase
import com.hoisly.launcher.ui.home.iconSurfaceColor
import android.app.Application
import android.appwidget.AppWidgetProviderInfo
import com.hoisly.launcher.data.AppWidgetItem
import com.hoisly.launcher.data.Span
import com.hoisly.launcher.data.usedAppWidgetIds
import com.hoisly.launcher.data.withoutDeadAppWidgets
import com.hoisly.launcher.ui.widgets.AppWidgets
import android.net.Uri
import com.hoisly.launcher.data.CalendarEvent
import com.hoisly.launcher.data.CalendarEvents
import com.hoisly.launcher.data.WeatherRepository
import com.hoisly.launcher.data.WidgetItem
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetPhotos
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.data.WidgetVisualStyle
import com.hoisly.launcher.data.WidgetTarget
import com.hoisly.launcher.data.addWidget
import com.hoisly.launcher.data.allWidgets
import com.hoisly.launcher.data.findWidget
import com.hoisly.launcher.data.removeWidget
import com.hoisly.launcher.data.updateWidget
import com.hoisly.launcher.data.PageWidget
import com.hoisly.launcher.data.WidgetStack
import com.hoisly.launcher.data.resizedTo
import com.hoisly.launcher.data.smartStack
import com.hoisly.launcher.ui.widgets.WidgetEnvironment
import android.content.pm.ShortcutInfo
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.AppItem
import com.hoisly.launcher.data.AppRepository
import com.hoisly.launcher.data.DropPosition
import com.hoisly.launcher.data.HomeEntry
import com.hoisly.launcher.data.HomeItem
import com.hoisly.launcher.data.HomeState
import com.hoisly.launcher.data.LayoutData
import com.hoisly.launcher.data.LaunchStats
import com.hoisly.launcher.data.LayoutRepository
import com.hoisly.launcher.data.addToHome
import com.hoisly.launcher.data.syncedWith
import com.hoisly.launcher.data.visibleApps
import com.hoisly.launcher.data.LayoutStore
import com.hoisly.launcher.data.removeFromHome
import com.hoisly.launcher.data.buildHomeLayout
import com.hoisly.launcher.data.move
import com.hoisly.launcher.data.renameFolder
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Long-press menu that is currently open: for which item, and where its icon is on screen. */
data class MenuTarget(
    val entry: HomeEntry,
    val iconBounds: Rect,
    val inDock: Boolean,
    val shortcuts: List<ShortcutInfo>,
    /** False for apps opened from the App Library that aren't on the Home Screen. */
    val onHome: Boolean = true,
    /** Opened from the App Library: offers pinning and the category there. */
    val inLibrary: Boolean = false,
)

/** Which search UI is open. */
enum class SearchMode {
    /** Home Screen search: suggestions and a search field above the keyboard. */
    Spotlight,
    /** The App Library search: every app in alphabetical order with a letter index. */
    Library,
}

/** A folder opened on top of the home screen; it grows out of [iconBounds]. */
data class OpenFolder(
    val id: String,
    val iconBounds: Rect,
    /** Opened via "Rename": focus the title field right away. */
    val renaming: Boolean = false,
    /** Opened from the folder context menu specifically to resize its panel. */
    val editingSize: Boolean = false,
)

/** Holds the home screen state and survives configuration changes. */
class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    val repository: AppRepository = AppRepository(app)
    val settings: LauncherSettings = LauncherSettings.get(app)
    private val layoutRepository = LayoutRepository.get(app)
    private val store: LayoutStore = layoutRepository.store

    /** The persisted arrangement; null until loaded. Always normalized for the current grid size. */
    private val layout: StateFlow<LayoutData?> = layoutRepository.layout

    private val initialHome: HomeState = HomeState()
    val homeLoaded: Boolean get() = state.value !== initialHome

    val state: StateFlow<HomeState> = combine(layout.filterNotNull(), repository.apps, settings.state) { layout, apps, prefs ->
        buildHomeLayout(layout, apps, prefs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialHome)

    val launchStats: LaunchStats = LaunchStats.get(app)

    /** Visible (not hidden) apps with custom labels applied, alphabetically. Used by search. */
    val visibleApps: StateFlow<List<AppInfo>> =
        combine(repository.apps, settings.state.map { it.hiddenApps to it.customLabels }.distinctUntilChanged()) { apps, _ ->
            visibleApps(apps, settings.state.value).filter { it.slot == null }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val search: MutableStateFlow<SearchMode?> = MutableStateFlow(null)

    val weather: WeatherRepository = WeatherRepository.get(app)
    val appWidgets: AppWidgets = AppWidgets.get(app)

    /** Upcoming events for the "Up Next" calendar widget; refreshed by [refreshWidgets]. */
    private val calendarEvents = MutableStateFlow<List<CalendarEvent>>(emptyList())
    private val calendarAllowed = MutableStateFlow(CalendarEvents.hasPermission(app))

    /** Everything widgets display, in one value for the composition. */
    val widgetEnvironment: StateFlow<WidgetEnvironment> = combine(
        weather.state,
        combine(visibleApps, launchStats.scores) { apps, _ -> launchStats.suggestions(apps, SUGGESTED_APPS) },
        calendarEvents,
        calendarAllowed,
    ) { weather, suggestions, events, allowed -> WidgetEnvironment(weather, suggestions, events, allowed) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WidgetEnvironment())

    /** The "Add Widget" sheet is open. */
    val widgetGallery: MutableStateFlow<Boolean> = MutableStateFlow(false)

    /** Widget manager can be opened even when the current home page has no widgets. */
    val widgetManager: MutableStateFlow<Boolean> = MutableStateFlow(false)

    /** iOS "jiggle mode": icons can be dragged, removed and grouped into folders. */
    val editMode: MutableStateFlow<Boolean> = MutableStateFlow(false)

    /** The open long-press menu, or `null`. */
    val menu: MutableStateFlow<MenuTarget?> = MutableStateFlow(null)

    val openFolder: MutableStateFlow<OpenFolder?> = MutableStateFlow(null)

    /** App whose "−" badge was tapped: shows the remove dialog. */
    val removeRequest: MutableStateFlow<AppInfo?> = MutableStateFlow(null)

    /** App whose "Edit icon pack" screen is open (long-press menu), or null. */
    val iconPackEdit: MutableStateFlow<AppInfo?> = MutableStateFlow(null)

    /** Id of the Quote widget whose text is being edited (shows the editor), or `null`. */
    val quoteEdit: MutableStateFlow<String?> = MutableStateFlow(null)

    /** The icon-to-screen surface of an app opening or closing, or `null`. */
    val appTransition: MutableStateFlow<AppTransition?> = MutableStateFlow(null)
    private var appTransitionIds: Long = 0

    /**
     * Id of the opening surface that has (almost) covered the screen. The app is started only then, so its
     * window can never pop over a half-grown card (that was the visible "skip" at the end of the animation).
     */
    val appSurfaceNearFull: MutableStateFlow<Long> = MutableStateFlow(0L)

    /** `true` while the live open overlay (LaunchFx) draws the animation: Home's own surface then draws nothing. */
    val liveSurface: MutableStateFlow<Boolean> = MutableStateFlow(false)

    /** Starts the surface growing out of the icon at [bounds] (window pixels). */
    fun beginAppTransition(bounds: Rect, icon: ImageBitmap?, snapshot: ImageBitmap? = null, label: String = "") {
        com.hoisly.launcher.ui.home.AppOrientationHint.reset()
        com.hoisly.launcher.ui.home.AppSnapshotStore.reset()
        appTransition.value = AppTransition(++appTransitionIds, AppTransitionPhase.Opening, bounds, icon, iconSurfaceColor(icon), snapshot = snapshot, label = label)
    }

    /** The surface of an app that was cancelled by tapping another icon: it shrinks away quickly. */
    var launchedPackage: String? = null
    val appTransitionOut: MutableStateFlow<AppTransition?> = MutableStateFlow(null)

    /**
     * Another icon was tapped while a surface was still running: the running one is cancelled
     * (its app never starts) and shrinks away next to the new one growing out of [bounds].
     */
    fun switchAppTransition(bounds: Rect, icon: ImageBitmap?, snapshot: ImageBitmap? = null, label: String = "") {
        val old = appTransition.value
        appTransitionOut.value = old?.copy(id = ++appTransitionIds, phase = AppTransitionPhase.Closing)
        appTransition.value = AppTransition(++appTransitionIds, AppTransitionPhase.Opening, bounds, icon, iconSurfaceColor(icon), snapshot = snapshot, label = label)
    }

    /** Removes the cancelled surface once it finished shrinking; a newer one stays. */
    fun endOutgoing(id: Long) {
        if (appTransitionOut.value?.id == id) appTransitionOut.value = null
    }

    /** Posisi ikon yang diketuk di dalam folder, dan tempat animasi tutupnya harus mendarat (ikon folder). */
    var folderReturn: Pair<Rect, Rect>? = null

    /** Turns an opening surface into a closing one. `false` if no app was opened through the surface. */
    fun beginAppClosing(): Boolean {
        val open = appTransition.value?.takeIf { it.phase == AppTransitionPhase.Opening } ?: return false
        appTransition.value = open.copy(
            id = ++appTransitionIds,
            phase = AppTransitionPhase.Closing,
            bounds = folderReturn?.takeIf { it.first == open.bounds }?.second ?: open.bounds,
            turnDeg = com.hoisly.launcher.ui.home.AppOrientationHint.consume(),
            snapshot = com.hoisly.launcher.ui.home.AppSnapshotStore.consume(),
        )
        return true
    }

    /**
     * The opening was aborted (home swipe / back) before the app started: the surface runs back into the icon and the
     * app never starts. `false` if no opening surface is running.
     */
    fun cancelAppLaunch(): Boolean {
        val open = appTransition.value?.takeIf { it.phase == AppTransitionPhase.Opening } ?: return false
        appTransition.value = open.copy(phase = AppTransitionPhase.Cancelled)
        return true
    }

    /** Removes the surface once its closing finished; a newer transition stays. */
    fun endAppTransition(id: Long) {
        if (appTransition.value?.id == id) appTransition.value = null
    }

    /** A real return from a launched app or a background Home Intent, for the return policy. */
    val returnToHome: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 1)

    /** Existing visual resume event, independent of Home command dispatch. */
    val returnedHome: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 1)

    /** Home was revealed by unlocking the Hoisly lock screen: play the Home half of the unlock animation. */
    val unlockedHome: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 1)

    /** Same cue for a Home that was not composed yet when the unlock happened; consumed once by HomeScreen. */
    @Volatile var pendingUnlock: Boolean = false

    /** Emits when Home is pressed while already on the home screen: close the top state or execute RepeatHome. */
    val homePressed: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 1)

    /** Blurred wallpaper for glass surfaces; `null` until loaded or when not accessible. */
    val glass: MutableStateFlow<GlassSource?> = MutableStateFlow(null)
    private val _homeWallpaper = MutableStateFlow<ImageBitmap?>(null)
    /** Unsaturated wallpaper for the full backdrop blur, independent of the glass toggle. */
    val homeWallpaper: StateFlow<ImageBitmap?> = _homeWallpaper
    /** Full-resolution wallpaper the home screen draws itself while it moves with the phone. */
    private val _parallaxWallpaper = MutableStateFlow<ImageBitmap?>(null)
    val parallaxWallpaper: StateFlow<ImageBitmap?> = _parallaxWallpaper
    private var wallpaperId = Int.MIN_VALUE
    private var wallpaperJob: Job? = null

    private val dockCapacity: Int get() = settings.state.value.dockSlots

    /** Every layout change goes through here; arranging stops while the layout is locked. */
    private val writer = LayoutWriter(layout, layoutRepository::update) { settings.state.value.layoutLocked }

    /** Whether the user may rearrange the Home Screen now (the layout isn't locked). */
    val canArrange: Boolean get() = writer.canArrange

    init {
        // The service takes pictures of the front app while app animations are on: the open card and the close card show the real app.
        viewModelScope.launch {
            settings.state.collect { com.hoisly.launcher.ui.home.AppSnapshotStore.enabled = it.openCloseAnimation || it.closeAnimationStyle != 0 }
        }
        viewModelScope.launch {
            layoutRepository.load()?.let { saved ->
                // Widget ids left over from an add that never finished (e.g. the app was killed).
                // Collected through stacks too: missing a nested widget here would delete it on every start.
                appWidgets.orphanIds(saved.usedAppWidgetIds()).forEach(appWidgets::deleteId)
            }
            // Keep the layout in sync with installed apps, hidden apps and the dock size. Not a
            // user arrangement, so it goes on while the layout is locked. The grid is the
            // layout's own and changes only through LayoutRepository.changeGrid.
            combine(repository.snapshot, settings.state) { apps, prefs -> apps to prefs }.collect { (snapshot, prefs) ->
                if (snapshot.apps.isEmpty()) return@collect
                viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { com.hoisly.launcher.ui.glass.FactoryWallpaper.migrateToBloom(getApplication<Application>()) }
                // Fresh install: set the factory wallpaper even if the setup screens are never finished.
                if (layout.value == null) {
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        com.hoisly.launcher.ui.glass.FactoryWallpaper.apply(getApplication<Application>())
                    }
                }
                val base = layout.value ?: store.initialLayout(visibleApps(snapshot.apps, prefs))
                val next = base.syncedWith(snapshot, prefs)
                    // A widget's app was uninstalled: its widget goes too.
                    .withoutDeadAppWidgets(appWidgets::isAlive, prefs.dockSlots)
                if (next != layout.value) layoutRepository.update(next)
            }
        }
    }

    // region Drag and drop

    /**
     * Moves the item [id] (a top-level item, or an app inside a folder) to [position].
     * New folders are named after the category of the app they were created on.
     */
    fun drop(id: String, position: DropPosition) {
        if (position is DropPosition.Library) {
            if (!canArrange || visibleApps.value.none { it.key == id } || !library.place(id, position)) return
        }
        writer.arrange { current ->
            val item = findItem(current, id) ?: return@arrange current
            current.move(item, position, dockCapacity) {
                val target = (position as? DropPosition.Merge)?.targetId
                store.folderNameFor(repository.apps.value.firstOrNull { it.key == target })
            }
        }
    }

    private fun findItem(layout: LayoutData, id: String): HomeItem? =
        (layout.pages.flatten() + layout.dock).firstOrNull { it.id == id }
            ?: AppItem(id).takeIf { id in layout.allAppKeys() }
            ?: visibleApps.value.firstOrNull { it.key == id }?.let { AppItem(it.key) }

    // endregion

    // region Edit mode, menus, folders

    private val homeSetupStore = com.hoisly.launcher.data.HomeSetupStore(app)

    /** Result text of the last "Simpan preset" from the Home Screen edit menu (shown as a toast). */
    val presetMessage = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Saves the whole current Home Screen (layout, widgets, photos, icons, settings) as a named preset. */
    fun saveHomePreset(name: String) {
        val clean = name.trim()
        val current = layout.value
        if (clean.isEmpty()) { presetMessage.value = "Masukkan nama preset dulu."; return }
        if (current == null) { presetMessage.value = "Home Screen belum siap dimuat."; return }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val resolved = current.syncedWith(repository.snapshot.value, settings.state.value)
                val preview = com.hoisly.launcher.data.HomeSetupPreviewRenderer.render(getApplication(), resolved, repository.apps.value)
                try { homeSetupStore.save(clean, resolved, store.legacyGrid(), preview, settings.exportValues()) }
                finally { preview.recycle() }
            }.onSuccess {
                presetMessage.value = "Preset \"$clean\" tersimpan."
            }.onFailure { e ->
                presetMessage.value = "Gagal menyimpan preset: ${e.message ?: "kesalahan tidak diketahui"}"
            }
        }
    }

    /** iOS "jiggle mode"; false (and nothing happens) while the layout is locked. */
    fun enterEditMode(): Boolean {
        closeMenu()
        if (!canArrange) return false
        editMode.value = true
        return true
    }

    fun exitEditMode() {
        editMode.value = false
    }

    fun openMenu(entry: HomeEntry, bounds: Rect, inDock: Boolean, inLibrary: Boolean = false) {
        val shortcuts = (entry as? AppEntry)?.let { repository.shortcuts(it.app) }.orEmpty()
        val onHome = entry !is AppEntry || layout.value?.allAppKeys()?.contains(entry.id) != false
        menu.value = MenuTarget(entry, bounds, inDock, shortcuts, onHome, inLibrary)
    }

    /** "Add to Home Screen" from the App Library: the app goes to the end of the last page. */
    fun addToHome(app: AppInfo) {
        closeMenu()
        writer.arrange { it.addToHome(app.key, dockCapacity) }
    }

    fun openSearch(mode: SearchMode) {
        closeMenu()
        search.value = mode
    }

    fun closeSearch() {
        search.value = null
    }

    fun closeMenu() {
        menu.value = null
    }

    fun openFolder(id: String, bounds: Rect, renaming: Boolean = false, editingSize: Boolean = false) {
        closeMenu()
        val rename = renaming && canArrange
        if (rename) editMode.value = true
        openFolder.value = OpenFolder(id, bounds, rename, editingSize && canArrange)
    }

    fun closeFolder() {
        openFolder.value = null
    }

    fun renameFolder(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        writer.arrange { it.renameFolder(id, trimmed) }
    }

    /** Menu action: put the item in the dock, or send it from the dock to the last page. */
    fun toggleDock(entry: HomeEntry) {
        closeMenu()
        val current = layout.value ?: return
        val inDock = current.dock.any { it.id == entry.id }
        drop(entry.id, if (inDock) DropPosition.Page(current.pages.lastIndex, Int.MAX_VALUE) else DropPosition.Dock(current.dock.size))
    }

    fun dockIsFull(): Boolean = (layout.value?.dock?.size ?: 0) >= dockCapacity

    /** "Remove from Home Screen": the app stays installed but is no longer on the Home Screen. */
    fun removeFromHome(app: AppInfo) {
        removeRequest.value = null
        writer.arrange { it.removeFromHome(app.key, dockCapacity) }
    }

    /** Removes every truly empty Home Screen page while always keeping at least one page. */
    fun removeEmptyPages() {
        writer.arrange { layout ->
            val remaining = layout.pages.filter { page -> page.isNotEmpty() }
            layout.copy(pages = remaining.ifEmpty { listOf(emptyList()) })
        }
    }

    /**
     * "Hide App": hidden everywhere until shown again in Settings → Hidden Apps. It takes the
     * app off the Home Screen, so the home menu doesn't offer it while the layout is locked.
     */
    fun hideApp(app: AppInfo) {
        closeMenu()
        removeRequest.value = null
        if (canArrange) settings.setAppHidden(app.key, hidden = true)
    }

    // endregion

    // region Widgets

    fun openWidgetGallery() {
        closeMenu()
        if (canArrange) widgetGallery.value = true
    }

    fun closeWidgetGallery() {
        widgetGallery.value = false
    }

    fun openWidgetManager() {
        closeMenu()
        widgetManager.value = true
    }

    fun closeWidgetManager() {
        widgetManager.value = false
    }

    /** Adds a Smart Stack of the built-in widgets of [size] (see [smartStack]). */
    fun addSmartStack(size: WidgetSize, target: WidgetTarget) {
        closeWidgetGallery()
        writer.arrange { it.addWidget(smartStack("stack-${System.currentTimeMillis()}", size), target, dockCapacity) }
        refreshWidgets()
    }

    /** Adds a widget at the top of a home page or at the end of the Today page. */
    fun addWidget(kind: WidgetKind, size: WidgetSize, visualStyle: WidgetVisualStyle, target: WidgetTarget, variant: Int = 1) {
        closeWidgetGallery()
        val widget = WidgetItem("widget-${System.currentTimeMillis()}", kind, size, visualStyle = visualStyle, variant = variant)
        writer.arrange { it.addWidget(widget, target, dockCapacity) }
        refreshWidgets()
    }

    /**
     * Another app's widget was bound (and configured): place it with the size it asks for.
     * When it can't be placed (the layout got locked meanwhile, or it is bigger than the
     * grid), its id is freed instead of keeping a widget nobody sees.
     */
    fun addAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo, target: WidgetTarget) {
        closeWidgetGallery()
        val widget = AppWidgetItem("appwidget-$appWidgetId", appWidgetId, info.provider.flattenToString(), appWidgets.defaultSpan(info))
        val placed = writer.arrange { it.addWidget(widget, target, dockCapacity) }
        if (!placed) appWidgets.deleteId(appWidgetId)
    }

    /** New size in cells; built-in widgets only take their own sizes, a stack only one all its widgets take. */
    fun resizeWidget(id: String, span: Span) {
        closeMenu()
        writer.arrange { current ->
            val resized = when (val widget = current.findWidget(id)) {
                is WidgetItem -> widget.kind.sizesFor(widget.variant).firstOrNull { it.span == span }?.let { widget.copy(size = it) }
                is AppWidgetItem -> widget.copy(span = span)
                is WidgetStack -> WidgetSize.entries.firstOrNull { it.span == span }?.let { widget.resizedTo(it, ::supportsSize) }
                null -> null
            } ?: return@arrange current
            current.updateWidget(resized, dockCapacity)
        }
    }

    /** Whether [widget] can take [size] (a built-in size, or one the hosted widget allows). */
    fun supportsSize(widget: PageWidget, size: WidgetSize): Boolean = when (widget) {
        is WidgetItem -> size in widget.kind.sizesFor(widget.variant)
        is AppWidgetItem -> appWidgets.info(widget.appWidgetId)?.let { appWidgets.spans(it, state.value.grid) }?.contains(size.span) == true
        is WidgetStack -> widget.items.all { supportsSize(it, size) }
    }

    fun removeWidget(id: String) {
        closeMenu()
        val widget = layout.value?.findWidget(id)
        // Its photo or hosted id is freed only once it is really gone from the layout.
        if (writer.arrange { it.removeWidget(id, dockCapacity) }) widget?.let(::releaseWidget)
    }

    /** Frees what a removed widget held: its photo file or hosted widget id; a stack frees all of its widgets. */
    private fun releaseWidget(widget: PageWidget) {
        when (widget) {
            is WidgetItem -> WidgetPhotos.delete(getApplication(), widget.id)
            is AppWidgetItem -> appWidgets.deleteId(widget.appWidgetId)
            is WidgetStack -> widget.items.forEach(::releaseWidget)
        }
    }

    /** App Library state and actions; each action is one settings change and one save. */
    val library: LibraryActions =
        LibraryActions(viewModelScope, settings, repository.snapshot, visibleApps, launchStats.scores, ::closeMenu)

    /** Smart Stack actions; each is one layout change and one save. */
    val stacks: StackActions = StackActions(layout, writer, { dockCapacity }, ::releaseWidget, ::closeMenu)

    /** Stores the picked image for a photo widget and shows it. */
    fun setWidgetPhoto(id: String, image: Uri) {
        viewModelScope.launch {
            if (!WidgetPhotos.import(getApplication(), id, image)) {
                android.widget.Toast.makeText(getApplication(), R.string.widget_media_failed, android.widget.Toast.LENGTH_LONG).show()
                return@launch
            }
            // A new picture in a placed widget doesn't move anything, so a locked layout allows it.
            writer.sync { current ->
                val widget = current.findWidget(id) as? WidgetItem ?: return@sync current
                current.updateWidget(widget.copy(photo = System.currentTimeMillis()), dockCapacity)
            }
        }
    }

    /** Next text colour of a widget; it moves nothing, so a locked layout allows it. */
    fun cycleWidgetTextColor(id: String) {
        viewModelScope.launch {
            writer.sync { current ->
                val widget = current.findWidget(id) as? WidgetItem ?: return@sync current
                val all = WidgetTextColor.entries
                current.updateWidget(widget.copy(textColor = all[(widget.textColor.ordinal + 1) % all.size]), dockCapacity)
            }
        }
    }

    /** Removes the chosen photo of a widget. */
    fun clearWidgetPhoto(id: String) {
        viewModelScope.launch {
            writer.sync { current ->
                val widget = current.findWidget(id) as? WidgetItem ?: return@sync current
                current.updateWidget(widget.copy(photo = null), dockCapacity)
            }
            WidgetPhotos.delete(getApplication(), id)
        }
    }

    /** Saves the text of a Quote widget; null / blank text goes back to the daily quote. A text change moves nothing, so a locked layout allows it. */
    fun setWidgetQuote(id: String, text: String?, author: String?) {
        quoteEdit.value = null
        val cleanText = text?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAuthor = author?.trim()?.takeIf { it.isNotEmpty() && cleanText != null }
        viewModelScope.launch {
            writer.sync { current ->
                val widget = current.findWidget(id) as? WidgetItem ?: return@sync current
                current.updateWidget(widget.copy(quoteText = cleanText, quoteAuthor = cleanAuthor), dockCapacity)
            }
        }
    }

    init {
        // Weather, sun and prayer widgets stay current while the launcher is open: every 10 minutes a stale
        // forecast is fetched again (refreshWidgets does nothing when no such widget is placed).
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(10 * 60_000L)
                refreshWidgets()
            }
        }
    }

    /** Refreshes the data of the widgets that are placed: weather (if stale) and calendar events. */
    fun refreshWidgets() {
        val kinds = layout.value?.allWidgets()?.map { it.kind }?.toSet().orEmpty()
        calendarAllowed.value = CalendarEvents.hasPermission(getApplication())
        viewModelScope.launch {
            // The sun and prayer widgets use the weather place (their times are computed offline), so they keep it fresh too.
            if (WidgetKind.Weather in kinds || WidgetKind.SunProgress in kinds || WidgetKind.Prayer in kinds) weather.refreshIfStale()
        }
        viewModelScope.launch {
            calendarEvents.value = if (WidgetKind.Calendar in kinds || WidgetKind.Agenda in kinds) CalendarEvents.upcoming(getApplication(), limit = 4) else emptyList()
        }
    }

    // endregion

    private fun parallaxWanted(): Boolean {
        val st = settings.state.value
        return !st.performanceMode
    }

    /** Re-blurs the wallpaper if it changed since the last call (or always when [force]). */
    fun refreshWallpaper(force: Boolean = false) {
        val id = WallpaperBlur.wallpaperId(getApplication())
        if (!force && id == wallpaperId && glass.value != null && _homeWallpaper.value != null &&
            (!parallaxWanted() || _parallaxWallpaper.value != null)) return
        wallpaperJob?.cancel()
        wallpaperJob = viewModelScope.launch {
            // Right after the screen turns on, some ROMs (HiOS / XOS / ColorOS) answer "no wallpaper" for a moment. That used to
            // overwrite the working glass with null, so the Liquid / Frosted blur vanished or reset until the next reload. Now:
            // try again a few times with a growing wait, and NEVER replace a working picture with nothing.
            var background: ImageBitmap? = null
            var surfaces: GlassSource? = null
            var wait = 300L
            for (attempt in 0 until 4) {
                background = WallpaperBlur.loadPreview(getApplication())
                surfaces = if (background != null) WallpaperBlur.load(getApplication(), sharp = background) else null
                if (background != null && surfaces != null) break
                kotlinx.coroutines.delay(wait)
                wait *= 2
            }
            if (background == null || surfaces == null) {
                // Still unreadable: keep what is on screen and let the next resume / colour change try again.
                wallpaperId = -1
                return@launch
            }
            wallpaperId = id
            _homeWallpaper.value = background
            glass.value = surfaces
            // Full-size copy is only for the moving-wallpaper (parallax) effect: not read at all when that effect is off
            // (it is the biggest bitmap of the app, and decoding it on every screen-on made the phone warm).
            val needParallax = parallaxWanted()
            if (needParallax) {
                WallpaperBlur.loadFull(getApplication())?.let { _parallaxWallpaper.value = it }
            } else if (_parallaxWallpaper.value != null) {
                _parallaxWallpaper.value = null
            }
        }
    }

    override fun onCleared() {
        repository.close()
    }

    private companion object {
        /** Apps a medium suggestions widget shows. */
        const val SUGGESTED_APPS = 8
    }
}
