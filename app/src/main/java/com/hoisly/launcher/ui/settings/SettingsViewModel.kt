package com.hoisly.launcher.ui.settings

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.AppRepository
import com.hoisly.launcher.data.HomeState
import com.hoisly.launcher.data.LayoutRepository
import com.hoisly.launcher.data.LayoutStore
import com.hoisly.launcher.data.buildHomeLayout
import com.hoisly.launcher.data.AppLibraryState
import com.hoisly.launcher.data.AppSnapshot
import com.hoisly.launcher.data.CategoryEdit
import com.hoisly.launcher.data.GroupKind
import com.hoisly.launcher.data.LaunchStats
import com.hoisly.launcher.data.LibraryConfig
import com.hoisly.launcher.data.LibraryIds
import com.hoisly.launcher.data.LibraryTitles
import com.hoisly.launcher.data.createCategory
import com.hoisly.launcher.data.libraryStates
import com.hoisly.launcher.data.renameCategory
import com.hoisly.launcher.data.syncedWith
import com.hoisly.launcher.data.visibleApps
import com.hoisly.launcher.data.GridChange
import com.hoisly.launcher.data.HomeSetupStore
import com.hoisly.launcher.data.PresetShare
import com.hoisly.launcher.data.toJson
import com.hoisly.launcher.data.HomeSetupPreviewRenderer
import com.hoisly.launcher.data.GridSpec
import com.hoisly.launcher.data.LayoutData
import com.hoisly.launcher.data.withGrid
import com.hoisly.launcher.settings.GridAlignment
import com.hoisly.launcher.settings.GridMargins
import com.hoisly.launcher.settings.WidgetGridPrefs
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State shared by all settings screens. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    val settings: LauncherSettings = LauncherSettings.get(app)

    /** All installed apps, including hidden ones (the Hidden Apps screen needs them). */
    val repository: AppRepository = AppRepository(app)

    private val layoutStore = LayoutStore(app)
    private val homeSetupStore = HomeSetupStore(app)
    val homeSetups = MutableStateFlow(homeSetupStore.all(layoutStore.legacyGrid()))
    val homeSetupMessage = MutableStateFlow<String?>(null)

    private val _wallpaper = MutableStateFlow<ImageBitmap?>(null)
    /** Sharp wallpaper for the live home screen preview. */
    val wallpaper: StateFlow<ImageBitmap?> = _wallpaper

    private var glassJob: kotlinx.coroutines.Job? = null
    private val _glass = MutableStateFlow<GlassSource?>(null)
    /** Blurred wallpaper used as the background of sub pages. */
    val glass: StateFlow<GlassSource?> = _glass

    // Declared before init, which loads the layout.
    private val layoutRepository = LayoutRepository.get(app)

    /** The saved Home Screen layout; null until loaded or on a fresh install that never showed it. */
    val layout: StateFlow<LayoutData?> = layoutRepository.layout

    init {
        refreshGlass()
        viewModelScope.launch { layoutRepository.load() }
    }

    private var glassWallpaperVersion = Int.MIN_VALUE

    /** Reloads the blurred wallpaper only when [version] (see rememberWallpaperVersion) changed. */
    fun refreshGlassFor(version: Int) {
        if (version == glassWallpaperVersion) return
        val first = glassWallpaperVersion == Int.MIN_VALUE
        glassWallpaperVersion = version
        if (!first) refreshGlass()
    }

    /** Reloads wallpaper-based images (e.g. after the user granted access or changed wallpaper). */
    fun refreshGlass() {
        glassJob?.cancel()
        glassJob = viewModelScope.launch {
            // The sharp preview doubles as the rim of Liquid glass in the glass preview.
            val sharp = WallpaperBlur.loadPreview(getApplication())
            _wallpaper.value = sharp
            _glass.value = WallpaperBlur.load(getApplication(), sharp)
        }
    }

    /** The layout to show and change: the saved one, or what a fresh install would start with. */
    private fun currentLayout(apps: List<AppInfo>, prefs: SettingsState): LayoutData {
        val snapshot = repository.snapshot.value.takeIf { it.apps === apps } ?: AppSnapshot(apps, emptySet())
        return (layout.value ?: layoutStore.initialLayout(visibleApps(apps, prefs))).syncedWith(snapshot, prefs)
    }

    /** Grid of the saved layout, or the one a fresh install starts with. */
    fun savedGrid(): GridSpec = layout.value?.grid ?: layoutStore.legacyGrid()

    /** The home screen as it is, for previews. */
    fun homePreview(apps: List<AppInfo>, prefs: SettingsState): HomeState = buildHomeLayout(currentLayout(apps, prefs), apps, prefs)

    /**
     * The home screen moved to [grid], for the Screen Grid preview; nothing is saved. Null
     * when an item doesn't fit [grid] ([GridChange.Blocked]).
     */
    fun gridPreview(apps: List<AppInfo>, prefs: SettingsState, grid: GridSpec): HomeState? =
        (currentLayout(apps, prefs).withGrid(grid) as? GridChange.Applied)?.let { buildHomeLayout(it.layout, apps, prefs) }

    /**
     * "Apply" on the Screen Grid page: the grid change is one transformation and one save of
     * the layout (grid and cells in the same file), the margins one settings update.
     * Returns false and changes nothing when an item doesn't fit [grid].
     */
    suspend fun applyGrid(grid: GridSpec, margins: GridMargins, alignment: GridAlignment, widgetGrid: WidgetGridPrefs): Boolean {
        val prefs = settings.state.value
        val change = layoutRepository.changeGrid(grid) { currentLayout(repository.apps.value, prefs) }
        if (change is GridChange.Blocked) return false
        if (margins != prefs.gridMargins || alignment != prefs.gridAlignment || widgetGrid != prefs.widgetGrid) {
            settings.update { it.copy(gridMargins = margins, gridAlignment = alignment, widgetGrid = widgetGrid) }
        }
        return true
    }


    /** Part of "Auto Grid iOS": icon size, label size, label gap and names back to the iPhone look, with no per-area overrides. */
    fun resetToIosLook() {
        settings.update {
            it.copy(
                iconScale = 1f,
                customTextSize = false,
                textScale = 1f,
                labelSpacing = 6f,
                showLabels = true,
                homeStyle = com.hoisly.launcher.settings.AreaStyle.Inherit,
                dockStyle = com.hoisly.launcher.settings.AreaStyle.Inherit,
                folderStyle = com.hoisly.launcher.settings.AreaStyle.Inherit,
            )
        }
    }

    fun refreshHomeSetups() {
        // Previews are drawn live from each preset's stored layout (and its own wallpaper), so no thumbnails are rebuilt here.
        viewModelScope.launch(Dispatchers.IO) { homeSetups.value = homeSetupStore.all(layoutStore.legacyGrid()) }
    }

    /** The Home of a saved preset as [HomePreview][com.hoisly.launcher.ui.home.HomePreview] draws it: its own layout, today's apps. */
    fun presetPreview(layout: LayoutData, apps: List<AppInfo>, prefs: SettingsState): HomeState {
        val snapshot = repository.snapshot.value.takeIf { it.apps === apps } ?: AppSnapshot(apps, emptySet())
        return buildHomeLayout(layout.syncedWith(snapshot, prefs), apps, prefs)
    }

    /**
     * A copy of the system wallpaper's original image in the cache, or null when it cannot be copied (a live wallpaper,
     * or no permission to read it).
     */
    private fun snapshotWallpaper(): java.io.File? = runCatching {
        val context = getApplication<Application>()
        val manager = android.app.WallpaperManager.getInstance(context)
        if (manager.wallpaperInfo != null) return@runCatching null
        val descriptor = manager.getWallpaperFile(android.app.WallpaperManager.FLAG_SYSTEM) ?: return@runCatching null
        val out = java.io.File(context.cacheDir, "preset_wallpaper.tmp")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input -> out.outputStream().use { input.copyTo(it) } }
        out.takeIf { it.length() > 0 }
    }.getOrNull()

    /** Sets the system wallpaper of the Home screen to the image file of a preset. */
    private fun applyWallpaper(file: java.io.File): Boolean = runCatching {
        val manager = android.app.WallpaperManager.getInstance(getApplication())
        file.inputStream().use { manager.setStream(it, null, true, android.app.WallpaperManager.FLAG_SYSTEM) }
        true
    }.getOrDefault(false)

    /**
     * Saves the current Home as a preset. [screenshot] is the real Home (icons, widgets, dock, in the current icon pack
     * and glass) captured from the live preview on screen, without the wallpaper: the wallpaper is never part of a preset.
     */
    fun saveHomeSetup(name: String, screenshot: android.graphics.Bitmap?) {
        val current = layout.value ?: run { homeSetupMessage.value = "Home Screen belum siap dimuat."; return }
        val cleanName = name.trim()
        if (cleanName.isEmpty()) { homeSetupMessage.value = "Masukkan nama preset terlebih dahulu."; return }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val resolved = current.syncedWith(repository.snapshot.value, settings.state.value)
                // Old-style thumbnail only as a fallback when no screenshot could be captured.
                val fallback = if (screenshot == null) HomeSetupPreviewRenderer.render(getApplication(), resolved, repository.apps.value) else null
                val wallpaper = snapshotWallpaper()
                try { homeSetupStore.save(cleanName, resolved, layoutStore.legacyGrid(), fallback, settings.exportValues(), screenshot, wallpaper) to (wallpaper != null) }
                finally { fallback?.recycle(); screenshot?.recycle(); wallpaper?.delete() }
            }.onSuccess { (saved, withWallpaper) ->
                homeSetups.value = saved
                homeSetupMessage.value = if (withWallpaper) "Preset \"$cleanName\" tersimpan lengkap dengan wallpaper."
                    else "Preset \"$cleanName\" tersimpan, tapi wallpaper tidak bisa dibaca (live wallpaper atau izin foto belum diberikan)."
            }.onFailure { error ->
                homeSetupMessage.value = "Gagal menyimpan preset: ${error.message ?: "kesalahan tidak diketahui"}"
            }
        }
    }

    fun clearHomeSetupMessage() { homeSetupMessage.value = null }

    fun applyHomeSetup(id: String) {
        val setup = homeSetups.value.firstOrNull { it.id == id } ?: run { homeSetupMessage.value = "Setup tidak ditemukan."; return }
        viewModelScope.launch {
            var wallpaperApplied = false
            val ok = runCatching {
                if (setup.isFull) {
                    // 1) pictures first, so the layout and icons find them the moment they appear
                    withContext(Dispatchers.IO) { homeSetupStore.restoreAssets(setup.id) }
                    com.hoisly.launcher.data.WidgetPhotos.clearCache()
                    // 2) settings (icon pack, glass, animations, dock...)
                    check(settings.applyPreset(setup.settings.orEmpty())) { "settings" }
                }
                // 3) the wallpaper of the preset, when it has one
                val wallpaperPath = setup.wallpaperPath
                if (wallpaperPath != null) {
                    wallpaperApplied = withContext(Dispatchers.IO) { applyWallpaper(java.io.File(wallpaperPath)) }
                    if (wallpaperApplied) refreshGlass()
                }
                // 4) last, the layout, so the final state on screen is the preset's
                layoutRepository.update(setup.layout)
            }.isSuccess
            homeSetupMessage.value = when {
                !ok -> "Gagal menerapkan \"${setup.name}\"."
                setup.preserveAssets -> "Preset \"${setup.name}\" diterapkan. Gambar yang tidak ikut dibagikan tetap memakai milikmu."
                setup.isFull && wallpaperApplied -> "Preset \"${setup.name}\" diterapkan: layout, ikon, widget, foto widget, dan wallpaper."
                setup.isFull && setup.hasWallpaper -> "Preset \"${setup.name}\" diterapkan, tapi wallpaper-nya gagal dipasang."
                setup.isFull -> "Preset \"${setup.name}\" diterapkan. Preset ini disimpan sebelum wallpaper ikut tersimpan, jadi wallpaper tidak berubah. Simpan ulang sekali supaya wallpaper ikut."
                else -> "Setup lama \"${setup.name}\" hanya berisi layout, jadi hanya layout yang diterapkan. Atur Home seperti yang kamu mau lalu simpan ulang supaya icon pack, foto widget, dan wallpaper ikut."
            }
        }
    }

    fun deleteHomeSetup(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { homeSetupStore.delete(id, layoutStore.legacyGrid()) }
                .onSuccess { homeSetups.value = it; homeSetupMessage.value = "Setup dihapus." }
                .onFailure { homeSetupMessage.value = "Gagal menghapus setup." }
        }
    }

    /** QR frames of a saved preset (heavy: shrinks images and compresses), built off the main thread. */
    suspend fun buildPresetShare(setup: HomeSetupStore.Setup): PresetShare.Built = withContext(Dispatchers.Default) {
        PresetShare.build(setup.name, PresetShare.shareSafeLayout(setup.layout).toJson(), setup.settings.orEmpty())
    }

    suspend fun buildPresetMedia(setup: HomeSetupStore.Setup) = withContext(Dispatchers.IO) {
        runCatching { homeSetupStore.shareMedia(setup.id) }.getOrNull()
    }

    /** Saves a preset received through a QR code and, when [applyNow], puts it on the Home right away. */
    fun importSharedPreset(shared: PresetShare.Shared, applyNow: Boolean) {
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) {
                runCatching { homeSetupStore.importShared(shared, layoutStore.legacyGrid()) }.getOrNull()
                    ?.also { homeSetups.value = homeSetupStore.all(layoutStore.legacyGrid()) }
            }
            if (id == null) { homeSetupMessage.value = "QR ini tidak berisi preset Hoisly yang valid."; return@launch }
            if (applyNow) applyHomeSetup(id)
            else homeSetupMessage.value = "Preset \"${shared.name}\" dari QR tersimpan. Tekan Terapkan untuk memakainya."
        }
    }

    // region App Library

    private val launchStats = LaunchStats.get(app)

    /** Visible apps with custom labels, for the category and pin editors. */
    val visibleApps: StateFlow<List<AppInfo>> =
        combine(repository.apps, settings.state.map { it.hiddenApps to it.customLabels }.distinctUntilChanged()) { apps, _ ->
            visibleApps(apps, settings.state.value)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Group names in the UI language; set by the settings activity's composition. */
    val libraryTitles: MutableStateFlow<LibraryTitles?> = MutableStateFlow(null)

    /** The App Library as the launcher shows it, built by the same code. */
    val library: StateFlow<AppLibraryState?> =
        libraryStates(visibleApps, settings.state, launchStats.scores, libraryTitles).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** One App Library change, one save; see [LauncherSettings.updateLibrary]. */
    fun editLibrary(transform: (LibraryConfig) -> LibraryConfig) {
        val apps = repository.snapshot.value
        settings.updateLibrary(apps.apps.mapTo(HashSet()) { it.key }, apps.unavailableUsers, transform)
    }

    /** Names a user category may not take: the system groups shown now. */
    private fun reservedNames(): List<String> =
        library.value?.allGroups.orEmpty().filter { it.kind == GroupKind.System }.map { it.title }

    /** Creates an empty category; saved only when the name is accepted. */
    fun createCategory(name: String): CategoryEdit {
        val config = settings.state.value.library
        val id = LibraryIds.newUser(System.currentTimeMillis(), config.categories.map { it.id })
        return config.createCategory(name, id, reservedNames()).also { edit ->
            if (edit is CategoryEdit.Done) editLibrary { edit.config }
        }
    }

    fun renameCategory(id: String, name: String): CategoryEdit =
        settings.state.value.library.renameCategory(id, name, reservedNames()).also { edit ->
            if (edit is CategoryEdit.Done) editLibrary { edit.config }
        }

    // endregion


    override fun onCleared() {
        repository.close()
    }
}

/** Things only the hosting Activity can do. */
interface SettingsActions {
    /** Whether Hoisly is currently the default home app. */
    val isDefaultHome: Boolean
    val versionName: String
    /** Whether the wallpaper can be read (needed for the glass effect). */
    val hasWallpaperAccess: Boolean
    /** Whether Android lets Hoisly ask to become the home app. */
    val isHomeRoleAvailable: Boolean

    fun requestDefaultHome()
    fun requestWallpaperAccess()
    fun requestIslandWindowAccess(): Unit
    /** App info, where Android lifts "restricted settings" for apps installed from a file. */
    fun openIslandAppInfo(): Unit
    fun requestIslandMusicAccess(): Unit
    fun reconnectIsland(): Unit
    /** Switches Hoisly's UI language (`null` = follow the system); recreates the activity. */
    fun setAppLanguage(tag: String?)
    /** "Get Started": marks the onboarding as done and goes home. */
    fun completeOnboarding()
}
