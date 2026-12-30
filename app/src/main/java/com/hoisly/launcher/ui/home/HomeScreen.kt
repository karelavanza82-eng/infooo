package com.hoisly.launcher.ui.home

import com.hoisly.launcher.ui.theme.rememberIosPagerFling
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.hoisly.launcher.ui.theme.Tokens
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.settings.IconArea
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.LauncherViewModel
import androidx.compose.runtime.CompositionLocalProvider
import com.hoisly.launcher.data.WidgetTarget
import com.hoisly.launcher.ui.widgets.LocalWidgetEnvironment
import com.hoisly.launcher.SearchMode
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.data.libraryTitles
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.library.AppLibraryPage
import com.hoisly.launcher.ui.theme.Motion
import androidx.compose.runtime.snapshotFlow
import com.hoisly.launcher.lockscreen.UnlockHandoff
import com.hoisly.launcher.lockscreen.WallGlide
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.NotificationCenterGuide
import com.hoisly.launcher.lockscreen.NotificationCenterBridge
import com.hoisly.launcher.lockscreen.NotificationCenterHost
import com.hoisly.launcher.lockscreen.NotificationCenterState
import com.hoisly.launcher.lockscreen.notificationCenterPull
import com.hoisly.launcher.lockscreen.ncEdgeLens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.hoisly.launcher.ui.theme.launcherHaptics
import com.hoisly.launcher.ui.theme.Haptics

/** Actions that need an Activity: launching apps and opening system screens. */
interface LauncherActions {
    fun launch(app: AppInfo, bounds: Rect)
    fun launchShortcut(shortcut: ShortcutInfo, bounds: Rect)
    fun openAppInfo(app: AppInfo)
    fun uninstall(app: AppInfo)
    fun requestGlassAccess()
    fun openSettings()
    fun openWallpaperPicker()
    /** Opens the user's browser / search app for [query]. */
    fun webSearch(query: String)

    // Widget taps.
    fun openClock()
    fun openCalendar()
    fun requestCalendarPermission()
    fun openBatterySettings()
    fun openWeatherSettings()
    fun pickWidgetPhoto(widgetId: String)
    /** Opens the phone's gallery app (a tap on a photo widget that already has its photo). */
    fun openGallery()
    /** Opens the photo of a photo widget straight in the gallery/viewer; falls back to [openGallery]. */
    fun openWidgetPhoto(widgetId: String)
    /** Binds (asking the user if needed), configures and places another app's widget. */
    fun addAppWidget(info: AppWidgetProviderInfo, target: WidgetTarget)
}

/** Jumlah frame jeda setelah Home RESUMED sebelum spring unlock mulai. Naikkan bila awalnya masih patah. */
private const val UNLOCK_SETTLE_FRAMES = 6

/**
 * Root of the launcher UI: swipeable pages, the page pill, the glass dock, and the layers
 * above them (edit bar, open folder, long-press menu, the icon being dragged).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: LauncherViewModel, actions: LauncherActions) {
    val state by vm.state.collectAsStateWithLifecycle()
    val homeWallpaper by vm.homeWallpaper.collectAsStateWithLifecycle()
    val parallaxWallpaper by vm.parallaxWallpaper.collectAsStateWithLifecycle()
    val menu by vm.menu.collectAsStateWithLifecycle()
    val editMode by vm.editMode.collectAsStateWithLifecycle()
    val openFolder by vm.openFolder.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val gallery by vm.widgetGallery.collectAsStateWithLifecycle()
    val widgetEnvironment by vm.widgetEnvironment.collectAsStateWithLifecycle()
    val library by vm.library.state.collectAsStateWithLifecycle()
    val openGroupId by vm.library.openGroup.collectAsStateWithLifecycle()
    val chooserApp by vm.library.choosingCategory.collectAsStateWithLifecycle()
    val visibleApps by vm.visibleApps.collectAsStateWithLifecycle()
    val settings = LocalSettingsState.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Group names follow the UI language; read from the Activity so the in-app language applies.
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    LaunchedEffect(locale) { vm.library.titles.value = libraryTitles(context) }

    val pagerMap = remember { androidx.compose.runtime.mutableStateOf(HomePages(state.pages.size, settings.homeBehavior.showToday, settings.appLibrary)) }
    val pager = rememberPagerState(initialPage = pagerMap.value.main(settings.homeBehavior.mainPage)) { pagerMap.value.count }
    var pagerInitialized by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val drag = remember {
        DragController(
            scope = scope,
            slopPx = with(density) { 10.dp.toPx() },
            edgePx = with(density) { 28.dp.toPx() },
            pageSwipePx = with(density) { Tokens.DragPageSwipeThreshold.toPx() },
            callbacks = HomeDragCallbacks(vm, scope, pager) { pagerMap.value.firstHome },
        )
    }

    // A tick when a dragged item is about to make (or join) a folder or a stack.
    val haptic = launcherHaptics()
    // Whenever the home screen stops moving (page swiped, icon dropped, folder or edit mode closed, layout changed), the
    // blurred picture kept for the Control Center is refreshed in the background, so pulling the Control Center
    // right after never shows an older version of Home.
    LaunchedEffect(pager) {
        snapshotFlow { Triple(pager.isScrollInProgress, pager.currentPage, drag.isDragging) }
            .collectLatest { (scrolling, _, dragging) ->
                if (!scrolling && !dragging) com.hoisly.launcher.controlcenter.ShadeBackdrop.requestRefresh()
            }
    }
    LaunchedEffect(state, editMode, openFolder == null) {
        com.hoisly.launcher.controlcenter.ShadeBackdrop.requestRefresh()
    }
    LaunchedEffect(drag) {
        snapshotFlow { drag.mergeArmed }.collect { armed -> if (armed) haptic.performHapticFeedback(Haptics.Tick) }
    }

    // While dragging, show the layout with a gap where the item would land.
    val pages = if (drag.isDragging) drag.previewPages() else state.pages
    val dock = if (drag.isDragging) drag.previewDock() else state.dock
    val pageMap = HomePages(pages.size, settings.homeBehavior.showToday, settings.appLibrary)
    SideEffect {
        val previous = pagerMap.value
        when {
            !pagerInitialized && vm.homeLoaded -> {
                pager.requestScrollToPage(pageMap.main(settings.homeBehavior.mainPage))
                pagerInitialized = true
            }
            previous != pageMap -> pager.requestScrollToPage(pageMap.position(previous.page(pager.currentPage), settings.homeBehavior.mainPage))
        }
        pagerMap.value = pageMap
    }
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Each area resolves its own icon size and names; the pages leave room for the dock it measures.
    val homeMetrics = rememberAreaMetrics(settings, IconArea.Home)
    val dockMetrics = rememberAreaMetrics(settings, IconArea.Dock)
    // Today, then the Home Screen pages, then the App Library (-1 when it is turned off).
    val libraryPage = pageMap.libraryPosition
    SideEffect {
        drag.state = state
        drag.pageMap = pageMap
        drag.currentPage = pager.currentPage - pageMap.firstHome
        drag.screenWidth = windowWidth
        drag.rtl = rtl
        drag.dockCapacity = settings.dockSlots
    }
    // Locking the layout mid-drag drops nothing: the item goes back and edit mode ends.
    LaunchedEffect(settings.layoutLocked) {
        if (settings.layoutLocked) {
            drag.cancel()
            vm.exitEditMode()
        }
    }
    LaunchedEffect(drag.isDragging) {
        if (drag.isDragging && drag.session?.source == DragSource.Library) {
            vm.library.close()
            pager.scrollToPage(pageMap.firstHome + state.pages.lastIndex)
        }
    }

    val pageIcons = remember { iconCallbacks(vm, actions, drag, DragSource.Page) }
    val dockIcons = remember { iconCallbacks(vm, actions, drag, DragSource.Dock) }
    val folderIcons = remember { iconCallbacks(vm, actions, drag, DragSource.Folder) }
    val libraryCallbacks = remember { libraryCallbacks(vm, actions, drag) }
    val searchCallbacks = remember { searchCallbacks(vm, actions) }
    val pageWidgets = remember { widgetCallbacks(vm, actions, drag, onToday = false) }
    val todayWidgets = remember { widgetCallbacks(vm, actions, drag, onToday = true) }
    val widgetMenu = remember { widgetMenuActions(vm, actions) }

    val dispatcher = remember(vm, actions, drag, pager, scope) { homeDispatcher(vm, actions, drag, pager, scope) }
    LaunchedEffect(dispatcher) {
        vm.homePressed.collect {
            val prefs = vm.settings.state.value
            dispatcher.home(prefs.homeBehavior.repeatHome, prefs.appLibrary, drag.isDragging)
        }
    }
    LaunchedEffect(dispatcher) {
        vm.returnToHome.collect { dispatcher.returned(vm.settings.state.value.homeBehavior.returnPolicy) }
    }
    BackHandler(enabled = menu != null || openFolder != null || editMode || drag.isDragging) {
        when {
            drag.isDragging -> { drag.cancel(); vm.exitEditMode() }
            menu != null -> vm.closeMenu()
            openFolder != null -> vm.closeFolder()
            else -> vm.exitEditMode()
        }
    }

    // New widgets go to the page being looked at: Today, or the top of a home page.
    fun widgetTarget(): WidgetTarget = if (pageMap.page(pager.currentPage) == HomePage.Today) {
        WidgetTarget.Today
    } else {
        WidgetTarget.Page((pager.currentPage - pageMap.firstHome).coerceIn(0, state.pages.lastIndex))
    }

    // iOS-like "resume" animation: coming back from an app, the icons zoom into place.
    val resume = remember { Animatable(1f) }
    // 0 = at the icon, 1 = full screen: the app surface, see AppTransitionOverlay.
    val appProgress = remember { Animatable(0f) }
    val appTransition by vm.appTransition.collectAsStateWithLifecycle()
    // Capture the delegated State value in an immutable local for graphicsLayer lambdas.
    // Kotlin cannot smart-cast a delegated property across a captured lambda.
    val currentAppTransition = appTransition
    val launchSource = rememberUpdatedState(appTransition?.bounds)
    val resumeEnabled by rememberUpdatedState(settings.resumeAnimation)
    LaunchedEffect(Unit) {
        vm.returnedHome.collect {
            if (!resumeEnabled) return@collect
            resume.snapTo(0f)
            resume.animateTo(1f, Motion.expand())
        }
    }

    // Second half of the unlock animation (the lock screen plays the first half): see UnlockMotion. Both values
    // are read only in layer / draw blocks, so the animation never recomposes the home screen.
    val unlockActive = remember { mutableStateOf(false) }
    val unlockProgress = remember { Animatable(0f) }
    // Passed down as a lambda and read only inside graphicsLayer blocks. Passing `unlockProgress.value` (a Float)
    // made the whole Home page (every icon and widget) recompose on every frame of the unlock, which is what
    // made it stutter.
    // True hanya saat pegas setelah Notification Center ditutup: wallpaper Home ikut mantul.
    val ncWallMotion = remember { mutableStateOf(false) }
    val unlockProgressProvider = remember(unlockProgress) { { unlockProgress.value } }
    val unlockRootView = LocalView.current.rootView
    val unlockSpringPercent by rememberUpdatedState(settings.unlockSpringPercent)
    val notificationSpringPercent by rememberUpdatedState(settings.notificationSpringPercent)
    // True from the first frame of playUnlock until its last: a second cue meanwhile is dropped.
    val unlockRunning = remember { mutableStateOf(false) }
    // iOS shows the main Home page the moment the phone unlocks: jump there instantly (no scroll animation)
    // BEFORE anything moves, so a side page is never seen first. scrollToPage costs a frame even when it changes
    // nothing, so it only runs when Home really is on another page.
    val goToMainPage: suspend () -> Unit = {
        val live = vm.settings.state.value
        // After unlocking Home always shows home page 1 (the first desktop page, never Today, the App Library or
        // the "main page" chosen in Settings), so the grid never jumps to another page.
        val mainPage = HomePages(vm.state.value.pages.size, live.homeBehavior.showToday, live.appLibrary).firstHome
        if (pager.currentPage != mainPage || pager.currentPageOffsetFraction != 0f) pager.scrollToPage(mainPage)
    }
    // The lock screen is translucent and Home is already alive underneath it. The moment the lock screen starts its
    // half (UnlockHandoff.pending) Home is put into the START state of its half: invisible icons over the same
    // softened, zoomed wallpaper the lock screen ends on. When the lock screen closes Home is therefore already drawn
    // and nothing flashes: the long gap with only wallpaper (Home had to build its window again) is gone.
    LaunchedEffect(Unit) {
        snapshotFlow { UnlockHandoff.pending.value }.collectLatest { pending ->
            if (!pending) return@collectLatest
            if (!unlockRunning.value) {
                goToMainPage()
                unlockProgress.snapTo(0f)
                unlockActive.value = true
            }
            // Ikon tidak boleh tertahan kosong: kalau lockscreen sudah tutup tapi animasi belum mulai, mulai dari sini.
            var waited = 0
            while (!UnlockHandoff.lockGone.value && !unlockRunning.value && waited < 1_500) {
                delay(16L)
                waited += 16
            }
            delay(120L)
            if (!unlockRunning.value && UnlockHandoff.pending.value) {
                UnlockHandoff.consume()
                vm.unlockedHome.tryEmit(Unit)
            }
            // Cadangan terakhir: lepaskan tahanan.
            delay(500L)
            if (!unlockRunning.value) {
                unlockActive.value = false
                UnlockHandoff.release()
            }
        }
    }
    val homeContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(vm) {
        // Create the blur effects the unlock needs now (idle), not during its first, heaviest frames.
        UnlockMotion.prewarmBlur()
        WallGlide.load(homeContext)
        var springJob: kotlinx.coroutines.Job? = null
        var springStartedAt = 0L
        suspend fun playUnlock(jumpToMainPage: Boolean = true, springPercent: Int = unlockSpringPercent) {
            // Spring lama yang masih jalan (lambat di 0 %, atau tertahan saat layar mati) tidak boleh menelan
            // buka kunci berikutnya. Pemicu dobel untuk buka kunci yang sama (< 700 ms) tetap diabaikan.
            if (unlockRunning.value) {
                if (!jumpToMainPage || android.os.SystemClock.uptimeMillis() - springStartedAt < 700L) return
                springJob?.cancel()
                springJob?.join()
            }
            springStartedAt = android.os.SystemClock.uptimeMillis()
            kotlinx.coroutines.coroutineScope {
            springJob = launch {
            unlockRunning.value = true
            try {
                if (jumpToMainPage) goToMainPage()
                unlockProgress.snapTo(0f)
                unlockActive.value = true
                ncWallMotion.value = !jumpToMainPage
                // Buka kunci tanpa lock screen Hoisly: mulai dari posisi samping penuh. Kalau sudah jalan, diabaikan.
                if (jumpToMainPage && !WallGlide.committed) { WallGlide.dragging(0f, 0f); WallGlide.commit() }
                // Setelah unlock: tunggu perpindahan Activity selesai (Home RESUMED) lalu beberapa frame, supaya
                // frame awal spring tidak bertabrakan dengan penutupan lockscreen. unlockRunning sudah true,
                // jadi pemicu lain (onResume, cadangan 120 ms) tidak bisa memulai spring lebih dulu.
                // Selama menunggu, ikon sudah digambar nyaris transparan (lihat UnlockMotion.elementFx).
                if (jumpToMainPage) {
                    val owner = homeContext as? androidx.lifecycle.LifecycleOwner
                    var waited = 0
                    while (owner != null && !owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) && waited < 500) {
                        delay(16L)
                        waited += 16
                    }
                    repeat(UNLOCK_SETTLE_FRAMES) { androidx.compose.runtime.withFrameNanos { } }
                }
                UnlockMotion.playHome(unlockProgress, springPercent)
            } finally {
                unlockActive.value = false
                ncWallMotion.value = false
                unlockRunning.value = false
                UnlockHandoff.release()
                if (jumpToMainPage) WallGlide.release()
            }
            }
            }
        }
        // Start the moment the lock screen closes (Home is visible under it). consume() makes sure only one path
        // plays, so a later onResume cannot spring a second time.
        launch {
            snapshotFlow { UnlockHandoff.lockGone.value }.collectLatest { gone ->
                if (!gone) return@collectLatest
                // Home can still be a few frames from STARTED when the lock closes: wait instead of skipping the spring.
                val owner = homeContext as? androidx.lifecycle.LifecycleOwner ?: return@collectLatest
                var waited = 0
                while (!owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) && waited < 1000) {
                    delay(16L)
                    waited += 16
                }
                if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) && UnlockHandoff.consume()) playUnlock()
            }
        }
        // Home was not composed yet when the unlock happened (cold start): play the stored cue once.
        if (vm.pendingUnlock) {
            vm.pendingUnlock = false
            playUnlock()
        }
        // The Notification Center starts to close (over Home): icons and widgets spring back in like after the PIN,
        // but Home stays on the page it was on.
        launch {
            // collectLatest: a new close while the previous spring still plays RESTARTS it (it used to be dropped = "sometimes no spring").
            NotificationCenterBridge.homeSpring.collectLatest {
                // Only while Home is really in front: a sheet closed over another app must never spring Home later.
                if (NotificationCenterBridge.homeResumed) playUnlock(jumpToMainPage = false, springPercent = notificationSpringPercent)
            }
        }
        vm.unlockedHome.collect {
            vm.pendingUnlock = false
            playUnlock()
        }
    }

    // 0 = sharp, 1 = fully blurred. Read only in layer blocks: it never recomposes the screen.
    val overlayOpen = (appTransition?.phase == AppTransitionPhase.Opening && AppMotion.openLookId(settings.openAnimationStyle) == 0) || menu != null || openFolder != null || search != null || openGroupId != null || chooserApp != null || gallery
    val blur = animateFloatAsState(
        if (overlayOpen && settings.homeBlur) 1f else 0f,
        Motion.fade(),
        label = "blur",
    )
    // Flagship styles also drive the home blur from the surface progress (blurred while the app is up, clearing as it closes).
    val openStyleNow = rememberUpdatedState(settings.openAnimationStyle)
    val closeStyleNow = rememberUpdatedState(settings.closeAnimationStyle)
    val phaseNow = rememberUpdatedState(appTransition?.phase)
    val homeBlurOn = rememberUpdatedState(settings.homeBlur)
    val blurShown = remember(blur, appProgress) {
        derivedStateOf {
            val id = if (phaseNow.value == AppTransitionPhase.Closing) AppMotion.closeLookId(closeStyleNow.value) else AppMotion.openLookId(openStyleNow.value)
            val styled = if (id != 0 && homeBlurOn.value) AppMotion.homeBlurFor(id, phaseNow.value == AppTransitionPhase.Closing, appProgress.value) else 0f
            // While a flagship surface runs, the blur follows its progress exactly (the separate fade would lag it).
            if (id != 0 && phaseNow.value != null) styled else maxOf(blur.value, styled)
        }
    }
    val homeLayer = rememberGraphicsLayer()
    // Edit mode hides the status bar and shows the Edit/Done bar: the grid moves down a bit.
    val editInsetSpring by animateDpAsState(if (editMode) 44.dp else 0.dp, Motion.settle(), label = "editInset")
    // The spring undershoots below zero on the way back, and padding must be non-negative.
    val editInset = editInsetSpring.coerceAtLeast(0.dp)
    val liftedId = menu?.entry?.id

    // Notification Center: a swipe down that starts in a zone near the top pulls down a copy of the lock screen (no PIN).
    remember { LockScreenPreferences.init(context) }
    val lockPrefs by LockScreenPreferences.state.collectAsStateWithLifecycle()
    val ncState = remember(scope) { NotificationCenterState(scope, onCloseStart = { NotificationCenterBridge.homeSpring.tryEmit(Unit) }) }
    val ncAllowed by rememberUpdatedState(
        lockPrefs.ncEnabled && !vm.globalGestureBlocked(drag) && appTransition == null &&
            // Not blocked while the spring-in plays (that made the pull randomly "not work" right after closing).
            !UnlockHandoff.pending.value && (libraryPage < 0 || pager.currentPage != libraryPage),
    )
    val ncZoneTop by rememberUpdatedState(lockPrefs.ncZoneTopDp)
    val ncZoneHeight by rememberUpdatedState(lockPrefs.ncZoneHeightDp)

    CompositionLocalProvider(
        LocalWidgetEnvironment provides widgetEnvironment,
        LocalLaunchSourceBounds provides launchSource,
    ) {
    Box(
        Modifier
            .fillMaxSize()
            // Follow the finger at the root, so a drag survives its page scrolling away.
            .pointerInput(drag) {
                awaitPointerEventScope {
                    while (true) drag.onPointerEvent(awaitPointerEvent(PointerEventPass.Initial))
                }
            }
            .notificationCenterPull(
                state = ncState,
                zoneTopDp = { ncZoneTop },
                zoneHeightDp = { ncZoneHeight },
                allowed = { ncAllowed },
            ),
    ) {
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
            NotificationCenterBridge.homeResumed = true
            onPauseOrDispose { NotificationCenterBridge.homeResumed = false }
        }
        Box(Modifier.fillMaxSize().ncEdgeLens(ncState)) {
        ParallaxWallpaper(
            parallaxWallpaper,
            enabled = !settings.performanceMode,
            move = settings.homeBehavior.wallpaperParallax,
            modifier = Modifier.graphicsLayer {
                var zoom = 1f + 0.14f * appProgress.value.coerceIn(0f, 1f)
                if (ncWallMotion.value) {
                    // Lebih lambat dari ikon, supaya gerakannya masih terlihat setelah backdrop pudar.
                    zoom *= UnlockMotion.wallpaperZoom(unlockProgress.value)
                }
                scaleX = zoom
                scaleY = zoom
            },
        )
        // UI Lab: darken the wallpaper behind the icons (icons and glass keep their own look).
        if (settings.wallpaperDim > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black.copy(alpha = settings.wallpaperDim)) },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = resume.value
                    val transition = currentAppTransition
                    if (unlockActive.value) {
                        // Each icon now plays its own (row-delayed) homeFx in HomeIcon's graphicsLayer, so the
                        // wrapper just stays put and visible; it no longer scales/blurs the whole grid as one block.
                        alpha = 1f
                    } else {
                        val lookId = if (transition?.phase == AppTransitionPhase.Closing) AppMotion.closeLookId(closeStyleNow.value) else AppMotion.openLookId(openStyleNow.value)
                        val scale = (1.15f - 0.15f * p) * AppMotion.homeScaleFor(lookId, transition?.phase == AppTransitionPhase.Closing, appProgress.value)
                        scaleX = scale
                        scaleY = scale
                        alpha = p.coerceIn(0f, 1f)
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .recordHomeContent(homeLayer, blurShown, hasWallpaper = homeWallpaper != null)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
            ) {
                HorizontalPager(
                    state = pager,
                    flingBehavior = rememberIosPagerFling(pager),
                    userScrollEnabled = !drag.isDragging,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    key = { if (it < pageMap.count) pageMap.key(it) else "retired_$it" },
                ) { page ->
                    if (page !in 0 until pageMap.count) return@HorizontalPager
                    if (pageMap.page(page) == HomePage.Today) {
                        TodayPage(
                            widgets = state.today,
                            editMode = editMode,
                            liftedId = liftedId,
                            callbacks = todayWidgets,
                            onEnterEdit = vm::enterEditMode,
                            onExitEdit = vm::exitEditMode,
                            modifier = Modifier
                                .hideSidePageWhileUnlocking(unlockActive, page == pager.currentPage)
                                .pageTransition(settings.pageTransition) { (page - pager.currentPage) - pager.currentPageOffsetFraction }
                                .padding(top = editInset)
                                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
                        )
                        return@HorizontalPager
                    }
                    if (page == libraryPage) {
                        AppLibraryPage(
                            library = library,
                            onSearch = { vm.openSearch(SearchMode.Library) },
                            onOpenGroup = vm.library::open,
                            onViewChange = vm.library::setView,
                            callbacks = libraryCallbacks,
                            drag = drag,
                            modifier = Modifier
                                .hideSidePageWhileUnlocking(unlockActive, page == pager.currentPage)
                                .padding(top = editInset)
                                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
                        )
                        return@HorizontalPager
                    }
                    val homePage = page - pageMap.firstHome
                    val entries = pages.getOrElse(homePage) { emptyList() }
                    PageContent(
                        page = homePage,
                        entries = entries,
                        grid = state.grid,
                        metrics = homeMetrics,
                        cells = if (drag.isDragging) drag.previewCells() else state.cells,
                        isCurrent = page == pager.currentPage,
                        editMode = editMode,
                        drag = drag,
                        liftedId = liftedId,
                        callbacks = pageIcons,
                        widgetCallbacks = pageWidgets,
                        showGlassPrompt = homePage == 0 && !editMode && settings.blurEffect && LocalGlassSource.current == null && !WallpaperBlur.hasAccess(),
                        onGlassPrompt = actions::requestGlassAccess,
                        onEnterEdit = vm::enterEditMode,
                        onExitEdit = vm::exitEditMode,
                        behavior = settings.homeBehavior,
                        gesturesEnabled = !vm.globalGestureBlocked(drag),
                        onAction = { dispatcher.execute(it, vm.settings.state.value.appLibrary, vm.globalGestureBlocked(drag)) },
                        // Only the page on screen plays the unlock motion; its neighbours (kept composed by
                        // beyondViewportPageCount) would otherwise zoom in from the side.
                        unlockActive = unlockActive.value && page == pager.currentPage,
                        unlockProgress = unlockProgressProvider,
                        modifier = Modifier
                            .hideSidePageWhileUnlocking(unlockActive, page == pager.currentPage)
                            .pageTransition(settings.pageTransition) {
                                (page - pager.currentPage) - pager.currentPageOffsetFraction
                            }
                            .padding(top = editInset, bottom = settings.bottomBarHeight(dockMetrics.labelBlock))
                            .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility),
                    )
                }

                // Page pill and dock slide away while the Today page or the App Library comes in.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                        .graphicsLayer {
                            val position = pager.currentPage + pager.currentPageOffsetFraction
                            val today = if (pageMap.today) (pageMap.firstHome - position).coerceIn(0f, 1f) else 0f
                            val library = if (libraryPage < 0) 0f else (position - (libraryPage - 1)).coerceIn(0f, 1f)
                            val away = maxOf(today, library)
                            alpha = 1f - away
                            translationY = away * size.height
                        },
                ) {
                    if (settings.showPagePill) {
                        PagePill(
                            pager = pager,
                            firstPage = pageMap.firstHome,
                            pageCount = pages.size,
                            editMode = editMode,
                            onSearch = { vm.openSearch(SearchMode.Spotlight) },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = SettingsState.PILL_MARGIN),
                        )
                    }
                    // A hidden dock is no drop target either.
                    if (!settings.showDock) SideEffect { drag.dockBounds = null }
                    if (settings.showDock) DockBar(
                        entries = dock,
                        metrics = dockMetrics,
                        slots = settings.dockSlots,
                        height = settings.dockHeight(dockMetrics.labelBlock),
                        // Unlock: the whole dock (bar and icons together) rises from below and overshoots a little;
                        // it does not zoom (see UnlockMotion).
                        modifier = Modifier.graphicsLayer {
                            translationY = if (unlockActive.value) {
                                UnlockMotion.dockOffsetPx(unlockProgress.value, unlockRootView.height.toFloat())
                            } else 0f
                        },
                        background = settings.dockBackground,
                        glassAlpha = { if (unlockActive.value) UnlockMotion.dockGlassAlpha(unlockProgress.value) else 1f },
                        onBounds = { drag.dockBounds = it },
                        dropOrigin = drag::takeDropOrigin,
                    ) { entry, slot ->
                        val dockIndex = dock.indexOf(entry)
                        HomeIcon(
                            entry = entry,
                            slot = slot,
                            editMode = editMode,
                            jiggleSeed = 1000 + dockIndex,
                            callbacks = dockIcons,
                            hidden = entry.id == liftedId,
                            mergeTarget = drag.mergeArmed && drag.mergeCandidate == entry.id,
                            // No unlockActive here: the dock bar itself rises (see above); each dock icon only adds its
                            // own small entrance (scale, fade, rise) after the icon before it.
                            modifier = Modifier.graphicsLayer {
                                if (unlockActive.value) {
                                    val fx = UnlockMotion.dockIconFx(unlockProgress.value, dockIndex, density.density)
                                    alpha = fx.alpha
                                    scaleX = fx.scale
                                    scaleY = fx.scale
                                    translationY = fx.translationY
                                } else {
                                    alpha = 1f
                                    scaleX = 1f
                                    scaleY = 1f
                                    translationY = 0f
                                }
                            },
                        )
                    }
                }
            }
            BlurredHomeCopy(homeLayer, homeWallpaper, blurShown, settings.homeBlurRadius.dp, Modifier.matchParentSize())
        }

        HomeOverlays(
            vm = vm,
            actions = actions,
            state = state,
            drag = drag,
            library = library,
            visibleApps = visibleApps,
            folderIcons = folderIcons,
            libraryCallbacks = libraryCallbacks,
            searchCallbacks = searchCallbacks,
            widgetMenu = widgetMenu,
            onAddWidget = { kind, size, visualStyle, variant -> vm.addWidget(kind, size, visualStyle, widgetTarget(), variant) },
            onAddAppWidget = { info -> actions.addAppWidget(info, widgetTarget()) },
            onAddStack = { size -> vm.addSmartStack(size, widgetTarget()) },
        )

        AppTransitionOverlay(vm, appProgress)

        DraggedIcon(drag)

        }

        if (lockPrefs.ncEnabled && lockPrefs.ncShowGuide) NotificationCenterGuide(lockPrefs.ncZoneTopDp, lockPrefs.ncZoneHeightDp)
        NotificationCenterHost(ncState, enabled = lockPrefs.ncEnabled)

        // UI Lab: live frame-rate readout.
        if (settings.showFps) FpsMeter()
    }
    }
}
