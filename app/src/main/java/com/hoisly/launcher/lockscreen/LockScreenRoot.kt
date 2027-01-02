package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.mutableIntStateOf
import com.hoisly.launcher.R

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifListener
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.GlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.effectiveGlassMode
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.lockscreen.elasticUnlockShape
import android.os.Build
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.home.UnlockMotion
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_DATE_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_SHORTCUT_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColorPanel
import com.hoisly.launcher.ui.widgets.WidgetColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Actions stay in the Activity so system functions are isolated from screen presentation. */
class LockActions(
    val unlock: () -> Unit,
    val toggleTorch: () -> Unit,
    val openCamera: () -> Unit,
    /** Remembers an app (first installed package) to open once the device is unlocked; false if none is installed. */
    val openApp: (List<String>) -> Boolean,
)

/**
 * The Hoisly lock screen — one fixed look copied from the "PRESET V11 iOS GLASS" KLCK preset:
 * lock icon, "Senin, 2 Nov" date, the huge tall glass clock, the battery widget with the phone's
 * type name, glass music widget, stacked scrolling notifications on blurred wallpaper, fingerprint
 * ring (removed), flashlight / "● N Notification" / camera and the home bar.
 *
 * Hold the lock screen to open the customise studio (clock, date, shortcuts and widgets, notifications).
 */
/** Last wallpaper fingerprint the automatic depth cut-out was attempted for (per process). */
private var depthAttemptKey: String? = null

@Composable
fun HoislyLockScreen(
    actions: LockActions,
    torchOn: Boolean,
    settingsSignal: Int,
    /** Set when the device was unlocked: the lock screen plays its half of the unlock animation. */
    exit: UnlockExit? = null,
    /** Called once the lock half of the animation has finished; the Activity closes then. */
    onExitDone: () -> Unit = {},
    /** Settings opened the lock screen straight on the passcode pad to create / change / remove the PIN. */
    pinSetup: PinSetupAction? = null,
    onPinSetupDone: () -> Unit = {},
) {
    val base = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        // Responsive: the layout was tuned on a 390 x 844 dp phone. Every dp / sp inside is scaled by how much
        // the real screen differs from that (the smaller of the width and height ratios, so nothing is pushed
        // off a short or narrow screen), and the system font size is capped so big text cannot break the layout.
        val scale = minOf(maxWidth.value / REF_WIDTH_DP, maxHeight.value / REF_HEIGHT_DP).coerceIn(MIN_SCALE, MAX_SCALE)
        val scaled = Density(base.density * scale, fontScale = 1f) // font HP tidak mengubah susunan
        CompositionLocalProvider(LocalDensity provides scaled) {
            LockScreenContent(actions, torchOn, settingsSignal, exit, onExitDone, pinSetup, onPinSetupDone)
        }
    }
}

private const val REF_WIDTH_DP = 390f
private const val REF_HEIGHT_DP = 844f
private const val MIN_SCALE = 0.72f
private const val MAX_SCALE = 1.35f
/** Space (dp) kept free at the top for the island overlay: it ends about 11 + 31 + 6 dp below the screen edge. */
private const val LOCK_TOP_SAFE_DP = 54f

@Composable
private fun LockScreenContent(actions: LockActions, torchOn: Boolean, settingsSignal: Int, exit: UnlockExit?, onExitDone: () -> Unit, pinSetup: PinSetupAction? = null, onPinSetupDone: () -> Unit = {}) {
    // Read here, before the content column consumes the insets (inside it they would read as 0).
    val reportedTopLive = maxOf(
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
    )
    // When the screen turns on the system can report the insets as 0 for a moment and then the real value, which used to
    // make the clock jump. The last real value is kept and used instead of such a transient 0.
    var reportedTopKept by remember { mutableFloatStateOf(0f) }
    val reportedTop = if (reportedTopLive.value > 0f) reportedTopLive else reportedTopKept.dp
    SideEffect { if (reportedTopLive.value > 0f && reportedTopLive.value != reportedTopKept) reportedTopKept = reportedTopLive.value }
    val islandClearance = (LOCK_TOP_SAFE_DP.dp - reportedTop).coerceAtLeast(0.dp)
    // The content column no longer pads the status bar itself (the clock position is set freely from the screen's top edge),
    // so the automatic position adds the bar's height back and looks exactly as before.
    val systemTopLive = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
    var systemTopKept by remember { mutableFloatStateOf(0f) }
    val systemTop = if (systemTopLive.value > 0f) systemTopLive else systemTopKept.dp
    SideEffect { if (systemTopLive.value > 0f && systemTopLive.value != systemTopKept) systemTopKept = systemTopLive.value }
    val context = LocalContext.current
    val launcherSettings by LauncherSettings.get(context).state.collectAsState()
    val activeGlassMode = resolveGlassMode(launcherSettings.effectiveGlassMode, Build.VERSION.SDK_INT, isLiquidGlassReady())
    val prefs by LockScreenPreferences.state.collectAsState()
    val mediaList by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    val wallpaper by rememberLockScreenWallpaper()
    // Selama warna digeser, pekerjaan berat (blur, tint, potong depth) tetap memakai gambar yang sudah tetap.
    val sliding = HoislyWaves.active
    val settled = if (sliding) HoislyWaves.shown else wallpaper
    // Dua wallpaper: lockscreen punya foto sendiri, home memakai wallpaper sistem.
    val ownWallVersion by LockScreenOwnWallpaper.version.collectAsState()
    val homeWall by rememberLockWallpaper("")
    androidx.compose.runtime.LaunchedEffect(settled) {
        val image = settled ?: return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                // A small software copy: hardware bitmaps cannot be read pixel by pixel.
                val copy = image.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                val small = android.graphics.Bitmap.createScaledBitmap(copy, 24, 48, true)
                var sum = 0f
                for (x in 0 until small.width) for (y in 0 until small.height) {
                    sum += androidx.core.graphics.ColorUtils.calculateLuminance(small.getPixel(x, y)).toFloat()
                }
                com.hoisly.launcher.ui.icon.LockInk.lightWallpaper = sum / (small.width * small.height) > 0.55f
            }
        }
    }
    val adaptiveClockTint = remember(settled) { adaptiveLockClockTint(settled) }
    // Depth effect (manual): the clock's rectangle on screen and the transparent PNG the user picked.
    var clockBounds by remember { mutableStateOf(Rect.Zero) }
    val lockDeck = remember { DeckScroll() }
    val widgetStore = remember { context.getSharedPreferences("hoisly_widgets", 0) }
    var wantTop by remember { mutableStateOf(widgetStore.getBoolean("top", false)) }
    var lockSlotsH by remember { mutableIntStateOf(0) }
    val subjectLayer by rememberSubjectLayer()
    val wakeZoom = rememberWakeZoom()
    Lock3d.Sensors()
    val battery = rememberBattery(context)
    val preset = LockPreset.from(prefs.preset)
    // Hoisly 2: stacked clock on the left, logos + battery widget on the right, no notifications.
    val stacked = preset == LockPreset.HOISLY_2
    // Hoisly 3: Hoisly 1 with a solid red SF bold date + clock and a row of three widgets under the clock.
    val h3 = preset == LockPreset.HOISLY_3
    // Hoisly 1, 2 and 3 all have the layers menu (Depth Effect, Slot Widget) and the widget slots.
    val slotPreset = preset == LockPreset.IOS_GLASS || stacked || h3
    // Each preset keeps its own slots: switch to the ones of the preset on screen before anything reads them.
    remember(preset) { LockWidgetSlotsPrefs.select(context, preset.id) }
    val glassLike = preset == LockPreset.IOS_GLASS || h3
    val clockColorId = if (h3) LOCK_H3_CLOCK_COLOR_ID else LOCK_CLOCK_COLOR_ID
    val weather = rememberLockWeather()
    val backdrop = remember { LockBackdropState() }
    var dragDistance by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    // Tarik ke bawah di tampilan awal (karet ala iOS): pullRaw = jarak jari, pullBack = pantulan saat dilepas.
    var pullRaw by remember { mutableFloatStateOf(0f) }
    val pullBack = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var expanded by remember { mutableStateOf(false) }
    var notifHidden by remember { mutableStateOf(false) }
    // Mode sidik jari (Hoisly 1 / 3): notifikasi tersembunyi sampai digeser ke atas.
    val fingerMode = glassLike && remember { FingerprintPref.isOn(context) }
    var fingerNotifOpen by remember { mutableStateOf(false) }
    val notifHide by androidx.compose.animation.core.animateFloatAsState(
        if (if (fingerMode) !fingerNotifOpen else notifHidden) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 260f), label = "notifHide",
    )
    // 0 = stack under the music, 1 = every notification spread over the screen. The clock, the list and the
    // stack morph all follow this one value, so they move together and never jump.
    val spreadT = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        spreadT.animateTo(
            if (expanded) 1f else 0f,
            spring(dampingRatio = 1f, stiffness = 210f, visibilityThreshold = 0.0005f),
        )
    }
    // Finger-follow: while a swipe is in progress dragP (0..1) replaces the animated value; -1 = not dragging.
    var dragP by remember { mutableFloatStateOf(-1f) }
    val spreadValue: () -> Float = { if (dragP >= 0f) dragP else spreadT.value }
    val spreadRangePx = with(LocalDensity.current) { 300.dp.toPx() }
    fun spreadDrag(deltaY: Float) {
        if (notifications.size <= 1) return
        val base = if (dragP >= 0f) dragP else spreadT.value
        dragP = (base - deltaY / spreadRangePx).coerceIn(0f, 1f)
    }
    fun spreadRelease(velocityY: Float) {
        if (dragP < 0f) return
        val p = dragP
        val open = if (kotlin.math.abs(velocityY) > 700f) velocityY < 0f else p > 0.45f
        scope.launch {
            spreadT.snapTo(p); dragP = -1f; expanded = open
            spreadT.animateTo(
                if (open) 1f else 0f,
                spring(dampingRatio = 1f, stiffness = 210f, visibilityThreshold = 0.0005f),
                initialVelocity = -velocityY / spreadRangePx,
            )
        }
    }
    var feedTopPx by remember { mutableFloatStateOf(0f) }
    val topInsetPx = WindowInsets.systemBars.getTop(LocalDensity.current)
    val feedGrowPx = (feedTopPx - topInsetPx - with(LocalDensity.current) { 4.dp.toPx() }).coerceAtLeast(0f)
    var musicFull by remember { mutableStateOf(false) }
    // Musik: 0 = kapsul di bawah (bawaan), 1 = kartu di atas notifikasi.
    val musicCard = remember { MusicCardState() }
    val cardShown by remember { derivedStateOf { musicCard.t.value > 0.001f } }
    DisposableEffect(Unit) {
        val listener = object : ScreenStateController.Listener {
            override fun onScreenOff() { musicFull = false; fingerNotifOpen = false; scope.launch { musicCard.t.snapTo(0f) } }
        }
        ScreenStateController.addListener(listener)
        onDispose { ScreenStateController.removeListener(listener) }
    }
    val musicT = remember { Animatable(0f) }
    var musicArtBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var musicBlur by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    // Shared-element transition: the mini cover grows into the full player while the
    // clock/date lift away. A slightly softer spring avoids the abrupt snap of the old preset.
    LaunchedEffect(musicFull) {
        musicT.animateTo(
            if (musicFull) 1f else 0f,
            // Open: a touch of overshoot like the video; close: quicker and fully damped.
            if (musicFull) spring(dampingRatio = 0.80f, stiffness = 230f) else spring(dampingRatio = 0.92f, stiffness = 320f),
        )
    }
    var aodActive by remember { mutableStateOf(false) }
    LaunchedEffect(prefs.aodEnabled) {
        if (!prefs.aodEnabled) aodActive = false
    }
    DisposableEffect(Unit) {
        onDispose { LockScreenPreferences.setAodActive(false) }
    }
    var showPinGate by remember { mutableStateOf(pinSetup != null) }
    LaunchedEffect(pinSetup) { if (pinSetup != null) showPinGate = true }
    // Dikunci lagi di tengah animasi buka: kembali ke tampilan awal.
    LaunchedEffect(LockEnter.relocked) {
        if (pinSetup == null) { showPinGate = false; fingerNotifOpen = false }
    }
    // PIN OFF skips only the app-level PIN gate; it does not disable or replace Android Keyguard.
    // The existing lock-screen exit and Home hand-off still run through the normal unlock action.
    val requestUnlock = {
        if (HoislyPinSecurity.isEnabled(context)) showPinGate = true
        else actions.unlock()
    }
    // Lock half of the unlock animation (see UnlockMotion): 0 -> 1 over UnlockMotion.LOCK_MS, then the Activity closes.
    val exiting = exit != null
    val latestExit by rememberUpdatedState(exit)
    val exitProgress = remember { Animatable(0f) }
    val exitFx = remember(exiting) { derivedStateOf { if (exiting) UnlockMotion.lockFx(exitProgress.value) else null } }
    val exitDone by rememberUpdatedState(onExitDone)
    // Statusbar overlay (strip tipis di bawah ikon) mengikuti tarikan lockscreen: kirim lift + progres buka kunci.
    LaunchedEffect(Unit) {
        snapshotFlow { maxOf(dragDistance, settle.value) to (if (latestExit != null) exitProgress.value else 0f) }
            .collect { (l, e) -> LockUiBus.set(l, e) }
    }
    DisposableEffect(Unit) {
        LockUiBus.showing.value = true
        onDispose { LockUiBus.set(0f, 0f); LockUiBus.showing.value = false; LockUiBus.editing.value = false }
    }
    LaunchedEffect(exit) {
        val request = exit ?: return@LaunchedEffect
        UnlockMotion.playLock(exitProgress, request.speedPercent)
        exitDone()
    }
    // Edit mode: a double tap on the home bar frames date, clock, widgets and shortcuts right on the lock screen.
    // Only the clock can be customised for now: its size (finger drag on the corner handle), thickness and colour.
    var editMode by remember { mutableStateOf(false) }
    // Widget slots (Hoisly 1): where they are on screen and which slot's gallery is open (-1 = none).
    var slotRects by remember { mutableStateOf(emptyList<Rect>()) }
    var galleryIndex by remember { mutableStateOf(-1) }
    // Hold the lock screen: the Hoisly 1 / Hoisly 2 picker.
    var presetPickerOpen by remember { mutableStateOf(false) }
    // Hoisly 2: real height (px) of the space between the date and the bottom controls, which the stacked clock fills.
    var stackedSlotPx by remember { mutableFloatStateOf(0f) }
    // The slot is measured only while the layout is settling (start, or the position was just edited). After that it is
    // frozen, so waking the phone cannot nudge the stacked clock by a few pixels.
    var stackedSlotOpen by remember { mutableStateOf(true) }
    var colorPanelOpen by remember { mutableStateOf(false) }
    // Colour tile of another element (date / left widget / right shortcuts) and the small depth tile (hold the clock).
    var otherPanel by remember { mutableStateOf<String?>(null) }
    // A widget slot opens its picture gallery first; "Warna" there switches to the colour panel of the slot.
    var widgetColorsOpen by remember { mutableStateOf(false) }
    LaunchedEffect(otherPanel) { widgetColorsOpen = false }
    var depthTileOpen by remember { mutableStateOf(false) }
    var depthBusy by remember { mutableStateOf(false) }
    var depthFailed by remember { mutableStateOf(false) }
    var depthError by remember { mutableStateOf("") }
    var dateBounds by remember { mutableStateOf(Rect.Zero) }
    var widgetsBounds by remember { mutableStateOf(Rect.Zero) }
    var shortcutsBounds by remember { mutableStateOf(Rect.Zero) }
    var h3Bounds by remember { mutableStateOf(Rect.Zero) }
    // While a finger / the slider is moving the value is only held here; it is saved when the finger lifts.
    var liveStretch by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var liveWeight by remember { mutableStateOf<Float?>(null) }
    var liveGap by remember { mutableStateOf<Float?>(null) }
    // While the corner handle is held the clock is only scaled on the GPU (cheap, smooth); the glass relief is rebuilt once on release.
    var dragBase by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var resizeStartSize by remember { mutableStateOf(0f to 0f) }
    var snapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    LaunchedEffect(prefs.clockStretchX, prefs.clockStretchY) { liveStretch = null }
    LaunchedEffect(prefs.clockWeight) { liveWeight = null }
    var liveScale by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(prefs.clockScale) { liveScale = null }
    LaunchedEffect(prefs.clockGapDp) { liveGap = null }
    LaunchedEffect(Unit) { WidgetColors.load(context) }
    LaunchedEffect(exiting, showPinGate, aodActive) {
        if (exiting || showPinGate || aodActive) { editMode = false; presetPickerOpen = false; colorPanelOpen = false; otherPanel = null; depthTileOpen = false }
    }
    LaunchedEffect(preset, prefs.clockGapDp, prefs.clockOffsetY, prefs.showDate, prefs.clockFont, liveGap) {
        stackedSlotOpen = true
        delay(700)
        stackedSlotOpen = false
    }
    LaunchedEffect(editMode) { LockUiBus.editing.value = editMode }
    LaunchedEffect(editMode) { if (!editMode) { colorPanelOpen = false; otherPanel = null; depthTileOpen = false; galleryIndex = -1 } }
    // Depth effect: when it is on and there is no cut-out for the current wallpaper (new wallpaper, first time),
    // the wallpaper's subject is cut out automatically.
    LaunchedEffect(prefs.clockDepth, Lock3d.on, settled, if (sliding) null else subjectLayer, sliding) {
        if (sliding) return@LaunchedEffect
        val wp = settled
        if ((prefs.clockDepth || Lock3d.on) && wp != null) {
            val soft = withContext(Dispatchers.Default) {
                val b = wp.asAndroidBitmap()
                if (b.config == android.graphics.Bitmap.Config.ARGB_8888 && !b.isRecycled) b else b.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            }
            val key = withContext(Dispatchers.Default) { runCatching { LockSubjectLayer.fingerprint(soft) }.getOrDefault("") }
            // Missing, left over from another wallpaper, or from an older version: make it again for THIS wallpaper.
            if (LockSubjectLayer.isCurrent(context, key)) return@LaunchedEffect
            // HOISLY-WAKE-FIX: try each picture once per process. When the wallpaper read differs from wake to wake (a ROM that fails
            // right after SCREEN_ON falls back to another picture), the key never matched and ML Kit ran again on EVERY wake
            // (heavy CPU and memory while the screen is coming on: freezes and crashes).
            if (key.isEmpty() || LockSubjectLayer.samePicture(key, depthAttemptKey.orEmpty())) return@LaunchedEffect
            depthAttemptKey = key
            depthBusy = true
            val ok = LockSubjectCutout.generate(context, soft)
            depthBusy = false
            depthFailed = !ok
            depthError = LockSubjectCutout.lastError
            // The switch stays as the user set it; only the cut-out of the other picture is dropped.
            if (!ok) LockSubjectLayer.remove(context)
        }
    }
    LaunchedEffect(Unit) {
        // The screen shows hours and minutes only: wake up once a minute (on the minute) instead of every second. Every
        // wake-up recomposes the whole lock screen, so this saves a lot of work (battery / heat) for the same picture.
        while (true) {
            val now = LocalDateTime.now()
            currentTime = now
            delay((60_000L - (now.second * 1_000L + now.nano / 1_000_000L)).coerceIn(500L, 60_000L))
        }
    }
    LaunchedEffect(settled, launcherSettings.blurEffect, activeGlassMode) {
        val source = settled
        // Lock Screen follows the selected global material: Liquid samples the sharp Home
        // wallpaper; only Frosted is allowed to generate a blurred backdrop.
        backdrop.blurred = if (source == null || !launcherSettings.blurEffect) {
            null
        } else {
            // Remembered per wallpaper picture: screen-on only looks it up instead of blurring on the CPU again.
            GlassBodyCache.peek(source, activeGlassMode == GlassMode.Liquid)
                ?: withContext(Dispatchers.Default) { GlassBodyCache.compute(source, activeGlassMode == GlassMode.Liquid) }
        }
    }
    LaunchedEffect(notifications.size) {
        if (notifications.size <= 1) expanded = false
        if (notifications.isEmpty()) fingerNotifOpen = false
    }
    // A new notification, or a fresh wake, shows the stack again.
    LaunchedEffect(notifications.firstOrNull()?.key, aodActive) { notifHidden = false }

    val hour12 = com.hoisly.launcher.lockscreen.Hour12.on(androidx.compose.ui.platform.LocalContext.current)
    val clock = remember(currentTime.hour, currentTime.minute, hour12) { clockParts(currentTime.hour, currentTime.minute, is24Hour = !hour12) }
    // v138 Smith Date: when on, the date above the clock is the user's own template (emoji / text + live {tokens}).
    val smithDate = rememberSmithDate()
    val dateText = remember(currentTime.toLocalDate(), prefs.datePattern, smithDate, currentTime.hour, currentTime.minute) {
        if (smithDate.enabled) smithDateText(smithDate, System.currentTimeMillis()) else {
            val locale = Locale.getDefault()
            SimpleDateFormat(prefs.datePattern, locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
        }
    }
    val aodDateText = remember(currentTime.toLocalDate()) {
        val locale = Locale.getDefault()
        SimpleDateFormat("EEEE, d MMMM", locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
    }
    val h3DateText = remember(currentTime.toLocalDate(), smithDate, currentTime.hour, currentTime.minute) {
        if (smithDate.enabled) smithDateText(smithDate, System.currentTimeMillis()) else {
            val locale = Locale.getDefault()
            SimpleDateFormat("EEEE, d MMMM", locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
        }
    }
    val presetDate = remember(currentTime.toLocalDate()) { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date()) }
    val dayName = remember(currentTime.toLocalDate()) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    // Pause / skip / seek must not remove the player: stay on the same session as long as it exists.
    var mediaKey by remember { mutableStateOf<String?>(null) }
    val media = mediaList.firstOrNull { it.playing }
        ?: mediaList.firstOrNull { it.key == mediaKey }
        ?: mediaList.firstOrNull()
    SideEffect { mediaKey = media?.key }
    LaunchedEffect(media == null) { if (media == null) musicFull = false }
    LaunchedEffect(media?.art, settled, musicFull) {
        val src = media?.art ?: settled
        if (musicFull && src != null) musicBlur = withContext(Dispatchers.Default) { blurForGlass(src) }
    }
    val unlockThresholdPx = with(LocalDensity.current) { 115.dp.toPx() }
    val revealThresholdPx = with(LocalDensity.current) { 38.dp.toPx() }
    // iOS: the clock steps back (smaller) while the notification list is spread open.

    val screenPx = rememberRealScreenPx()
    val lockGlassSource = remember(wallpaper, backdrop.blurred, activeGlassMode, launcherSettings.blurEffect, screenPx) {
        val full = wallpaper
        if (full == null) null else {
            val screenW = screenPx.first.toInt()
            val screenH = screenPx.second.toInt()
            val landscape = screenW > screenH
            val sharp = if (landscape) cropToScreen(full, screenW / LOCK_WALLPAPER_DOWNSCALE, screenH / LOCK_WALLPAPER_DOWNSCALE) else full
            // Liquid Glass must remain active even when the user turns wallpaper blur off.
            // In that case the same sharp wallpaper feeds both shader inputs: the lens and
            // rim still refract it, while the flat body stays clear instead of falling back.
            val soft = if (launcherSettings.blurEffect) backdrop.blurred ?: full else full
            // Versi blur dipotong sama, dengan skala bulat supaya tidak bergeser.
            val k = (screenW / soft.width).coerceAtLeast(1)
            val sampled = if (!landscape) soft else if (soft === full) sharp else cropToScreen(soft, screenW / k, screenH / k)
            val body = runCatching {
                if (sampled.width == sharp.width && sampled.height == sharp.height) sampled
                else Bitmap.createScaledBitmap(
                    sampled.asAndroidBitmap(), sharp.width, sharp.height, true,
                ).asImageBitmap()
            }.getOrNull()
            if (body == null) null else GlassSource(
                image = sampled,
                // Both bitmaps are smaller than the screen: express their scale against the SCREEN, not against each other.
                downscale = ((sharp.width * LOCK_WALLPAPER_DOWNSCALE) / sampled.width).coerceAtLeast(1),
                sharp = sharp,
                sharpDownscale = LOCK_WALLPAPER_DOWNSCALE,
                body = body,
            )
        }
    }
    val lockGlassStyle = GlassStyle(
        tintAlpha = launcherSettings.glassTint,
        edge = launcherSettings.glassEdge,
        mode = activeGlassMode,
        refraction = launcherSettings.glassRefraction,
        fallback = Color.White.copy(alpha = 0.14f),
        flat = launcherSettings.performanceMode,
        blurStrength = if (launcherSettings.blurEffect) launcherSettings.glassBlurStrength else 0f, // ikut slider blur global (0 = bening)
    )
    // Saat lembar digeser, yang ada di belakangnya adalah Home, bukan wallpaper layar kunci: kaca tidak boleh
    // lagi mengambil gambar wallpaper layar kunci, supaya bening dan warnanya tidak tabrakan.
    val sheetMoving by remember { derivedStateOf { dragDistance > 0f || settle.value > 0.5f } }
    // Semua yang menggeser jam: usap ke atas, tarik ke bawah, notifikasi dan pemutar musik.
    val clockMotion: () -> Float = { maxOf(dragDistance, settle.value) + pullRaw + pullBack.value + spreadValue() + musicT.value }
    CompositionLocalProvider(
        LocalGlassSource provides if (sheetMoving || exiting) null else lockGlassSource,
        // Jam tetap memakai wallpaper yang sama saat digeser, supaya warnanya tidak berubah jadi putih susu.
        LocalClockGlassSource provides lockGlassSource,
        LocalClockGlassMotion provides clockMotion,
        // Saat digeser kaca tidak punya gambar sumber: pakai lapisan gelap tipis, bukan putih (terlalu cerah).
        LocalGlassStyle provides if (sheetMoving || exiting) lockGlassStyle.copy(fallback = Color.Black.copy(alpha = .28f)) else lockGlassStyle,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black)
                .combinedClickable(
                    enabled = true,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    // Hold the lock screen: pick Hoisly 1 or Hoisly 2 (the editor opens from there with "Customize").
                    onLongClick = { if (!showPinGate && !editMode && !aodActive && exit == null && dragDistance == 0f) presetPickerOpen = true },
                    onDoubleClick = {
                        if (prefs.aodEnabled && !showPinGate && !editMode) aodActive = !aodActive
                    },
                )
                // Video behaviour: with notifications, a swipe up anywhere above the bottom zone spreads ALL of them
                // right away (then scroll; pull down at the top of the list to tuck them away). Unlock = swipe up
                // starting in the bottom zone (home bar / flashlight / camera row), or anywhere when there is nothing to spread.
                // Initial pass: sees the swipe before the cards do, and only takes it for hide / show.
                .pointerInput(notifications.size, prefs.showNotifications, stacked, editMode, showPinGate, fingerMode) {
                    if (stacked || editMode || showPinGate || !prefs.showNotifications || notifications.isEmpty()) return@pointerInput
                    val pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent(pass).changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                            val y = down.position.y
                            if (expanded || spreadValue() > 0.001f) continue
                            // Mode sidik jari: geser dari mana saja; biasa: hanya area notifikasi.
                            if (!fingerMode && (y < size.height * 0.35f || y > size.height - 150.dp.toPx())) continue
                            var mine = false
                            while (true) {
                                val c = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) { if (mine) c.consume(); break }
                                val dy = c.position.y - down.position.y
                                if (!mine && kotlin.math.abs(dy) > viewConfiguration.touchSlop) {
                                    val hidden = if (fingerMode) !fingerNotifOpen else notifHidden
                                    val wanted = if (hidden) dy < 0f else dy > 0f
                                    if (!wanted || kotlin.math.abs(c.position.x - down.position.x) > kotlin.math.abs(dy)) break
                                    mine = true
                                    if (fingerMode) fingerNotifOpen = hidden else notifHidden = !notifHidden
                                }
                                if (mine) c.consume()
                            }
                        }
                    }
                }
                .pointerInput(notifications.size, prefs.showNotifications, stacked, editMode, fingerMode) {
                    val canSpread = !stacked && prefs.showNotifications && notifications.size > 1
                    val bottomZonePx = 190.dp.toPx()
                    var startedInBottom = true
                    var lastDelta = 0f
                    val speed = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { start ->
                            startedInBottom = !fingerMode && (!canSpread || start.y > size.height - bottomZonePx)
                            lastDelta = 0f
                            speed.resetTracking()
                        },
                        onDragEnd = {
                            if (pullRaw > 0f) {
                                val from = rubberBand(pullRaw, size.height * 0.28f)
                                scope.launch {
                                    pullBack.snapTo(from); pullRaw = 0f
                                    pullBack.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 380f))
                                }
                            }
                            if (!startedInBottom) {
                                spreadRelease(lastDelta * 60f)
                                dragDistance = 0f
                            } else {
                                val pulled = dragDistance
                                // Flick cepat ke atas juga membuka kunci, tidak harus ditarik jauh.
                                val flick = pulled > 24.dp.toPx() && speed.calculateVelocity().y > 800.dp.toPx()
                                if (pulled > unlockThresholdPx || flick) {
                                    if (HoislyPinSecurity.isEnabled(context)) {
                                        // Lanjut meluncur dari posisi jari, halaman PIN muncul di atasnya.
                                        scope.launch { settle.snapTo(pulled); dragDistance = 0f; requestUnlock() }
                                    } else {
                                        // Keep going up from where the finger left it: no snap back, no shrink-fade.
                                        val offscreen = size.height.toFloat()
                                        scope.launch {
                                            settle.snapTo(pulled); dragDistance = 0f
                                            // No Hoisly PIN: ask Android to unlock RIGHT NOW, in parallel with the slide, instead of after it
                                            // (waiting for the slide first left ~1 s of bare wallpaper before Home appeared).
                                            WallGlide.commit()
                                            actions.unlock()
                                            settle.animateTo(offscreen, tween(durationMillis = 280, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                                            // Unlock cancelled (system PIN dismissed): bring the lock screen back.
                                            delay(1_500L)
                                            if (latestExit == null) settle.snapTo(0f)
                                        }
                                    }
                                } else {
                                    scope.launch {
                                        settle.snapTo(pulled); dragDistance = 0f
                                        settle.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 420f))
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            if (pullRaw > 0f) {
                                val from = rubberBand(pullRaw, size.height * 0.28f)
                                scope.launch { pullBack.snapTo(from); pullRaw = 0f; pullBack.animateTo(0f, spring(stiffness = 420f)) }
                            }
                            if (!startedInBottom) spreadRelease(0f)
                            scope.launch { settle.snapTo(dragDistance); dragDistance = 0f; settle.animateTo(0f, spring(stiffness = 420f)) }
                        },
                        onVerticalDrag = { change, delta ->
                            if (!editMode) {
                                lastDelta = delta
                                val atRest = dragDistance == 0f && !showPinGate && !expanded && spreadValue() <= 0.001f
                                if (pullRaw > 0f || (delta > 0f && atRest)) pullRaw = (pullRaw + delta).coerceAtLeast(0f)
                                else if (!startedInBottom) spreadDrag(delta)
                                else {
                                    if (settle.value != 0f || settle.isRunning) scope.launch { settle.snapTo(0f) }
                                    dragDistance = (dragDistance - delta).coerceAtLeast(0f)
                                    speed.addPosition(change.uptimeMillis, androidx.compose.ui.geometry.Offset(0f, dragDistance))
                                }
                            }
                        },
                    )
                },
        ) {
            // Isi lockscreen meluncur ke atas saat halaman PIN muncul, dan turun lagi saat dibatalkan.
            // Android batal membuka kunci: kembali ke lockscreen.
            val cancelledUnlock = LockUiBus.unlockCancelled.intValue
            LaunchedEffect(cancelledUnlock) { if (cancelledUnlock > 0) WallGlide.reset() }
            LaunchedEffect(cancelledUnlock) {
                if (cancelledUnlock > 0 && showPinGate && pinSetup == null) { showPinGate = false; settle.snapTo(0f) }
            }
            var pinLeaving by remember { mutableStateOf(false) }
            // true = kembali dari PIN: lockscreen cukup memudar masuk, tidak jatuh dari atas.
            var pinReturning by remember { mutableStateOf(false) }
            LaunchedEffect(showPinGate) { if (showPinGate) pinReturning = false else pinLeaving = false }
            val pinAway = animateFloatAsState(
                if (showPinGate && !pinLeaving) 1f else 0f,
                // Masuk PIN: langsung melaju lalu melambat, menyambung gerakan jari (tidak berhenti dulu).
                tween(if (pinReturning) 240 else 300, easing = if (pinReturning) androidx.compose.animation.core.FastOutSlowInEasing else androidx.compose.animation.core.LinearOutSlowInEasing),
                label = "pin-away",
            )
            val behindPin = wallpaper
            val blurredPin by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, behindPin) {
                value = behindPin?.let { withContext(Dispatchers.Default) { blurForGlass(it, 360) } }
            }
            val pinBackdrop by remember { derivedStateOf { pinAway.value > 0.001f } }
            if ((showPinGate || pinBackdrop) && behindPin != null) {
                // Dua wallpaper: saat PIN benar, foto lockscreen memudar ke foto home (tidak "cut").
                val pinDual = ownWallVersion > 0L && homeWall != null && homeWall !== behindPin
                val pinHome = homeWall
                if (pinDual && pinHome != null) androidx.compose.foundation.Image(
                    pinHome, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                val outAlpha: () -> Float = { if (pinDual) exitFx.value?.contentAlpha ?: 1f else 1f }
                androidx.compose.foundation.Image(
                    behindPin, null, Modifier.fillMaxSize().graphicsLayer { alpha = outAlpha(); scaleX = Lock3d.scale(); scaleY = scaleX },
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                blurredPin?.let { soft ->
                    androidx.compose.foundation.Image(
                        soft, null, Modifier.fillMaxSize().graphicsLayer { alpha = pinAway.value * outAlpha(); scaleX = Lock3d.scale(); scaleY = scaleX },
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    )
                }
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = pinAway.value * outAlpha() }.background(Color.Black.copy(alpha = .12f)))
            }
            val lockVisible by remember { derivedStateOf { !showPinGate || pinAway.value < 0.999f } }
            if (lockVisible) {
            Crossfade(
                targetState = aodActive,
                animationSpec = tween(durationMillis = 120),
                label = "hoisly-aod-transition",
                modifier = Modifier.hoislyEditGestures(
                    editMode && !colorPanelOpen && otherPanel == null && !depthTileOpen && galleryIndex < 0, { slotRects },
                    { top -> wantTop = top; widgetStore.edit().putBoolean("top", top).apply() },
                ),
            ) { showingAod ->
                SideEffect { LockScreenPreferences.setAodActive(showingAod) }
                if (showingAod) {
                    AodClockOnly(
                        clockText = clock.text,
                        dateText = aodDateText,
                        prefs = prefs,
                        screenHeight = maxHeight,
                        topClearance = islandClearance,
                        // AOD ikut bentuk jam di lockscreen: jam kecil tetap kecil, dan menitnya ikut berjalan.
                        compactText = if (prefs.clockCompact && prefs.showDate && !stacked && !h3 && prefs.clockStyle != "minimal") "$dateText  ${clock.text}" else null,
                        compactTop = if (prefs.clockGapDp >= 0f) prefs.clockGapDp.dp else systemTop + 5.dp + islandClearance + prefs.clockOffsetY.dp,
                    )
                } else {
            val screenHeight = maxHeight
            val screenWidthDp = maxWidth
            val screenHeightDpNow = maxHeight
            val current = wallpaper
            // Aktif hanya kalau lockscreen punya foto sendiri; kalau tidak, semuanya seperti sebelumnya.
            val dualWall = ownWallVersion > 0L && current != null && homeWall != null && homeWall !== current
            val wallShot = androidx.compose.ui.graphics.rememberGraphicsLayer()
            val sheetShot = androidx.compose.ui.graphics.rememberGraphicsLayer()
            // Clock geometry. Default (stretch 1 x 1) = exactly the old look: the font's digits fitted into the default box.
            // The finger-resize stretches that ink in width / height; the thickness only changes the strokes of the same font.
            val clockDensity = LocalDensity.current
            val clockFontRes = if (h3 && prefs.clockFont != "custom") R.font.ios_sf_bold else when (prefs.clockFont) {
                "custom" -> CustomClockFont.res
                "tall" -> R.font.hoisly_lock_tall
                "sf" -> R.font.lock_sf_ui
                "rothe" -> R.font.lock_rothefight
                "disclaimer" -> R.font.lock_disclaimer
                "hy" -> R.font.lock_hywenhei
                "antonio" -> R.font.lock_antonio
                "bebas" -> R.font.lock_bebas
                else -> R.font.hoisly_lock_clock
            }
            val clockWeight = liveWeight ?: prefs.clockWeight
            val clockStretch = liveStretch ?: (prefs.clockStretchX to prefs.clockStretchY)
            // 24-hour format with a two-digit hour (01:55), as the lock screen clock already is.
            val klckText = clock.text
            // v136: the SF Pro variable clock is sized from a fixed reference text (all digits 0), so the box and the pull limit do not change with the minute.
            val sizingText = if (!stacked && !h3) stableClockText(klckText) else klckText
            val clockInk = rememberClockInk(sizingText, clockFontRes, clockWeight)
            val realScreen = rememberRealScreenPx()
            val clockMaxWpx = realScreen.first
            // Hoisly 2: the digits of each stacked line, and "08" as the reference width of a line.
            val hoursInk = if (stacked) rememberClockInk(clock.hours, clockFontRes, clockWeight) else clockInk
            val minutesInk = if (stacked) rememberClockInk(clock.minutes, clockFontRes, clockWeight) else clockInk
            val referenceInk = if (stacked) rememberClockInk("08", clockFontRes, clockWeight) else clockInk
            val clockMaxHpx = realScreen.second * (if (stacked) 0.92f else if (h3) 0.30f else MAX_CLOCK_SCREEN_HEIGHT)
            val clockBaseWpx = if (stacked) realScreen.first * Hoisly2Layout.CLOCK_WIDTH else if (h3) realScreen.first * Hoisly3Layout.CLOCK_WIDTH else clockMaxWpx * maxOf(DEFAULT_CLOCK_WIDTH_FRACTION, 0.96f)
            val clockBaseHpx = if (h3) clockBaseWpx * Hoisly3Layout.CLOCK_ASPECT else if (stacked) {
                // The block fills the space between the date and the bottom controls (the sketch's top and bottom lines).
                if (stackedSlotPx > 0f) stackedSlotPx else realScreen.second * Hoisly2Layout.SLOT_FALLBACK
            } else with(clockDensity) {
                realScreen.second * DEFAULT_CLOCK_HEIGHT_FRACTION * 1.12f
            }
            // Stacked: the base box IS the region, so the ink "fits" it exactly and the default size is the sketch's.
            val fitInkW = if (stacked || h3) clockBaseWpx else clockInk.first
            val fitInkH = if (stacked || h3) clockBaseHpx else clockInk.second
            val clockFit = LockClockLayout.fit(clockBaseWpx, clockBaseHpx, fitInkW, fitInkH)
            val clockSizeRaw = LockClockLayout.size(
                clockBaseWpx, clockBaseHpx, fitInkW, fitInkH,
                clockStretch.first, clockStretch.second, clockMaxWpx, clockMaxHpx,
            )
            // Lebar jam TETAP; tarikan hanya menambah tinggi ke bawah. Font dan rumus tarik SF Pro variable (lihat SfVar).
            val growing = isVariableClockFont(clockFontRes) && !stacked && !h3
            val morphW = if (isTallClockFont(clockFontRes)) SfVar.tallWidth(realScreen.first) else realScreen.first * CLOCK_MORPH_WIDTH
            val smallH = morphW * clockInk.second / clockInk.first
            val tallH = if (isTallClockFont(clockFontRes)) maxOf(smallH, minOf(clockMaxHpx, morphW * CLOCK_TALL_RATIO)) else smallH
            ClockSizePref.load(context)
            val clockScale = ClockSizePref.scale
            val clockSizeFull = if (growing) {
                val u = ((clockStretch.second - 1f) / CLOCK_PULL_RANGE).coerceIn(0f, 1f)
                morphW to smallH + (tallH - smallH) * u
            } else clockSizeRaw
            val clockSizeLive = clockSizeFull.first * clockScale to clockSizeFull.second * clockScale
            // Layout size: frozen at the size the drag started with, so nothing is re-laid out or re-rendered per finger move.
            // v133: the variable SF Pro clock is re-fitted (wght / wdth / height) on EVERY finger move, like jam-tarik-sfpro.html, so nothing is frozen.
            // Other fonts keep the old frozen box + scaled preview.
            val frozenSize = if (isVariableClockFont(clockFontRes)) null else dragBase
            val clockSize = frozenSize ?: clockSizeLive
            val previewScaleX = if (frozenSize != null && frozenSize.first > 0f) clockSizeLive.first / frozenSize.first else 1f
            val previewScaleY = if (frozenSize != null && frozenSize.second > 0f) clockSizeLive.second / frozenSize.second else 1f
            // A colour picked by the user wins; the untouched default turns black over a light wallpaper.
            val clockColor = WidgetColors.text(if (h3) LOCK_H3_CLOCK_COLOR_ID else LOCK_CLOCK_COLOR_ID)
                ?: (if (h3) Hoisly3Layout.SILVER else lockClockTint(prefs.clockTint))
                    .let { if (com.hoisly.launcher.ui.icon.LockInk.dark && (h3 || it == Color.White)) Color.Black else it }
            // The whole lock screen is a "sheet": it slides up with the finger, with rounded bottom corners.
            // Posisi jari hanya dibaca saat menggambar (lambda), supaya lock screen tidak disusun ulang tiap frame.
            val liftNow: () -> Float = { maxOf(dragDistance, settle.value) }
            val maxCornerPx = with(LocalDensity.current) { 48.dp.toPx() }
            val filled = Lock3d.rememberFilled(current, if (prefs.clockDepth || Lock3d.on) subjectLayer else null)
            // Behind the sheet: the real wallpaper, as-is (no blur, no dimming), so the revealed area follows it live.
            Box(Modifier.fillMaxSize().swipeRefraction(liftNow, maxCornerPx).graphicsLayer { alpha = if (current != null) 1f - pinAway.value else 1f }.recordInto(wallShot).background(Color.Black).glideShift { _, height ->
                // Seluruh latar bergeser bareng, jadi garis wallpaper lock dan Home tetap pas.
                if (launcherSettings.performanceMode) 0f
                else if (WallGlide.committed) WallGlide.offset()
                else maxOf(
                    WallGlide.dragging(0f, liftNow() / (height * 0.45f)),
                    // Layar baru menyala: liukan tipis yang mereda bersama zoom.
                    if (WallGlide.enabled) (wakeZoom.value - 1f) * 1.2f else 0f,
                )
            }) {
                val home = homeWall
                if (dualWall && home != null) {
                    // Melebur mengikuti jari (bisa maju-mundur): foto lockscreen memudar, foto home muncul.
                    val morph: (Float) -> Float = { height ->
                        val x = (liftNow() / (height * 0.5f)).coerceIn(0f, 1f)
                        val byFinger = x * x * (3f - 2f * x)
                        if (WallGlide.enabled) maxOf(byFinger, exitFx.value?.let { 1f - it.contentAlpha } ?: 0f) else 0f
                    }
                    Image(home, null, Modifier.fillMaxSize().graphicsLayer {
                        // Ukuran 1x, hanya bergeser (glideShift), sama persis dengan yang dilanjutkan Home.
                        if (launcherSettings.performanceMode) {
                            scaleX = 1.10f - 0.10f * morph(size.height); scaleY = scaleX
                        }
                    }, contentScale = ContentScale.Crop)
                    if (current != null && Lock3d.on) {
                        // 3D juga untuk wallpaper lock yang berbeda dari Home (dulu hanya jalan kalau sama).
                        Lock3d.DepthWallpaper(filled ?: current, Modifier.fillMaxSize().graphicsLayer {
                            val p = morph(size.height)
                            alpha = 1f - p
                            scaleX = wakeZoom.value * Lock3d.scale() * 1f; scaleY = scaleX
                        })
                        val front = subjectLayer
                        if (filled != null && front != null) Image(front, null, Modifier.fillMaxSize().graphicsLayer {
                            val p = morph(size.height)
                            val s = Lock3d.subjectShift(size.width, size.height)
                            alpha = 1f - p
                            scaleX = wakeZoom.value * Lock3d.subjectScale() * 1f; scaleY = scaleX
                            translationX = s.x
                            translationY = s.y
                        }, contentScale = ContentScale.Crop)
                    } else if (current != null) Image(current, null, Modifier.fillMaxSize().graphicsLayer {
                        val p = morph(size.height)
                        alpha = 1f - p
                        scaleX = wakeZoom.value * 1f; scaleY = scaleX
                    }, contentScale = ContentScale.Crop)
                } else if (current != null) {
                    // 3D: latar digambar sebagai mesh berkedalaman, bukan digeser utuh.
                    if (Lock3d.on) Lock3d.DepthWallpaper(
                        filled ?: current,
                        Modifier.fillMaxSize().graphicsLayer {
                            scaleX = wakeZoom.value * Lock3d.scale()
                            scaleY = scaleX
                        },
                    ) else Image(
                        current, null,
                        Modifier.fillMaxSize().graphicsLayer {
                            // Diam saat diusap; hanya bergerak (zoom-out halus) saat layar baru menyala.
                            scaleX = wakeZoom.value
                            scaleY = wakeZoom.value
                        },
                        contentScale = ContentScale.Crop,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
                    )
                    if (HoislyWaves.active) HoislyWaves.Reveal(front = false)
                    val front = subjectLayer
                    if (filled != null && front != null) Image(
                        front, null,
                        Modifier.fillMaxSize().graphicsLayer {
                            val s = Lock3d.subjectShift(size.width, size.height)
                            scaleX = wakeZoom.value * Lock3d.subjectScale()
                            scaleY = scaleX
                            translationX = s.x
                            translationY = s.y
                        },
                        contentScale = ContentScale.Crop,
                    )
                    if (HoislyWaves.active && front != null) HoislyWaves.Reveal(front = true)
                }
            }
            // Gradasi gelap diam di belakang lembar: tidak ikut bergeser, jadi tidak ada garis belang.
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (liftNow() / (unlockThresholdPx * 0.45f)).coerceIn(0f, 1f) }.background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f),
            )))
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val away = pinAway.value
                        val lift = liftNow()
                        val pull = if (pullRaw > 0f) rubberBand(pullRaw, size.height * 0.28f) else pullBack.value
                        val travel = if (pinReturning) 24.dp.toPx() else size.height - lift
                        translationY = -(lift + travel * away) + pull * (1f - away)
                        alpha = if (pinReturning) 1f - away else 1f - away * away
                        shape = liftedSheetShape((lift * 1.4f).coerceIn(0f, maxCornerPx))
                        clip = true
                        // Unlock exit: ONE fade + shrink for the whole sheet, so the clock, date, notifications and the
                        // shortcuts / flashlight / camera row all leave at the same moment, never one part before another.
                        val fx = exitFx.value
                        if (fx != null && settle.value <= unlockThresholdPx) {
                            scaleX = fx.contentScale
                            scaleY = fx.contentScale
                            alpha = fx.contentAlpha * (1f - away * away)
                        }
                    }
                    .recordInto(sheetShot)
                    // Faint, thin silhouette line along the curved sides/bottom: only a hint of the edge,
                    // the depth itself comes from the glass plate underneath.
                    .drawWithContent {
                        drawContent()
                        val lift = liftNow()
                        if (lift > 1f) drawOutline(
                            liftedSheetShape((lift * 1.4f).coerceIn(0f, maxCornerPx)).createOutline(size, layoutDirection, this),
                            brush = Brush.verticalGradient(
                                0f to Color.White.copy(alpha = 0.10f),
                                0.72f to Color.White.copy(alpha = 0.03f),
                                1f to Color.White.copy(alpha = if (lift > 1f) 0.30f else 0.08f),
                            ),
                            style = Stroke(1.6.dp.toPx()),
                        )
                    }
                    // No full-screen glass plate here: the wallpaper must stay exactly the Home wallpaper.
                    // Only the individual elements (clock, keys, cards, buttons) are glass.
            ) {
            // Satu wallpaper: tidak digambar lagi di sini, hanya UI yang bergeser.
            // Lembar dibuat bening: tanpa lapisan putih, hanya tepi bawahnya yang membias.
            musicBlur?.let { blurred ->
                if (musicT.value > 0.001f) Box(Modifier.fillMaxSize().graphicsLayer { alpha = musicT.value.coerceIn(0f, 1f) }) {
                    Image(blurred, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                }
            }
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .graphicsLayer {
                        // The full player owns the screen: nothing of the lock UI shows through its blur.
                        // No fade while swiping: the clock just moves up behind the object.
                        alpha = (1f - musicT.value * 1.6f).coerceIn(0f, 1f)
                        // Ketuk 2x: hanya UI yang turun dari atas; wallpaper dan depth diam.
                        translationX = 120.dp.toPx() * LockEnter.slideLeft()
                        translationY = -96.dp.toPx() * LockEnter.slideLeft()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Only the height changes: the clock keeps its size and shape, it is just lowered (see settings).
                // The Dynamic Island overlay hangs below the status bar on most phones and used to cover the lock icon
                // and the date. Whatever the device reports, the block starts at least LOCK_TOP_SAFE_DP from the top.
                // Free position: [LockScreenPreferences.clockGapDp] from the very top edge of the screen (slider in the editor), whatever the
                // status bar does. Automatic (-1) = the old position below the status bar / island.
                val clockGap = liveGap ?: prefs.clockGapDp
                Spacer(Modifier.height(if (clockGap >= 0f) clockGap.dp else systemTop + 5.dp + islandClearance + prefs.clockOffsetY.dp))
                if (glassLike || stacked || prefs.clockStyle != "preset") {
                    val compact = prefs.clockCompact && prefs.showDate && !stacked && !h3 && prefs.clockStyle != "minimal"
                    val morphState = androidx.compose.animation.core.animateFloatAsState(if (compact) 1f else 0f, spring(1f, 170f), label = "jam-kecil")
                    val morphDone by remember { androidx.compose.runtime.derivedStateOf { morphState.value > 0.85f } }
                    val clockVisible by remember { androidx.compose.runtime.derivedStateOf { morphState.value < 0.999f } }
                    // Widget di atas hanya boleh saat jam sejajar date atau berukuran paling kecil.
                    val widgetsTop = wantTop && preset == LockPreset.IOS_GLASS && !stacked && !h3 &&
                        (compact || clockSize.second <= clockSize.first * 0.45f)
                    LaunchedEffect(compact) { if (compact) clockBounds = androidx.compose.ui.geometry.Rect.Zero }
                    if (prefs.showDate) {
                        LockDate(if (h3) h3DateText else if (compact && morphDone) "$dateText  ${clock.text}" else dateText, modifier = Modifier.graphicsLayer {
                            val t = musicT.value.coerceIn(0f, 1f)
                            alpha = (1f - t) * ((1f - spreadValue()) / 0.15f).coerceIn(0f, 1f)
                            translationY = -36.dp.toPx() * t
                            scaleX = 1f - 0.035f * t
                            scaleY = 1f - 0.035f * t
                        }.onGloballyPositioned { c ->
                            val r = c.boundsInRoot(); if (r != dateBounds) dateBounds = r
                        }, fontRes = if (h3) R.font.sfui_text_bold else R.font.ios_bold_tann,
                        colorId = if (h3) LOCK_H3_DATE_COLOR_ID else LOCK_DATE_COLOR_ID,
                        lockColor = !(smithDate.enabled && smithDate.color != 0L),
                        defaultColor = if (smithDate.enabled) (if (smithDate.color != 0L) smithColor(smithDate.color) else com.hoisly.launcher.ui.icon.LockInk.color).copy(alpha = smithDate.alpha)
                            else if (com.hoisly.launcher.ui.icon.LockInk.dark) Color.Black else if (h3) Hoisly3Layout.SILVER else Color(HOISLY_DATE_ARGB),
                        fontWeight = if (smithDate.enabled) (if (smithDate.bold) FontWeight.Bold else FontWeight.Normal) else if (h3) FontWeight.Bold else null,
                        fontSize = if (smithDate.enabled) smithDate.size.sp else if (h3) 21.sp else 20.sp)
                        Spacer(Modifier.height(if (h3) Hoisly3Layout.DATE_GAP_DP.dp else 4.dp))
                    }
                    if (widgetsTop && compact) {
                        LockWidgetSlots(
                            editMode, { s -> if (s != slotRects) slotRects = s },
                            Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                .graphicsLayer { alpha = (1f - musicT.value) * (1f - spreadValue() * 1.35f).coerceIn(0f, 1f) },
                            layout = SlotLayout.ROW,
                            onOpenApp = { p -> if (actions.openApp(p)) requestUnlock() },
                        )
                    }
                    if (stacked) {
                        // Hoisly 2: "02" over "27" in the left half. The slot takes all the room between the date and the bottom row.
                        Box(
                            Modifier.fillMaxWidth().weight(1f)
                                .onSizeChanged { if (it.height > 0 && (stackedSlotOpen || stackedSlotPx <= 0f) && kotlin.math.abs(it.height - stackedSlotPx) > 1f) stackedSlotPx = it.height.toFloat() },
                        ) {
                        Box(
                            Modifier.fillMaxSize()
                                .subjectInFront(
                                    if (prefs.clockDepth || Lock3d.on) subjectLayer else null,
                                    liftPx = { maxOf(dragDistance, settle.value) },
                                    visible = { true },
                                    alpha = { (1f - musicT.value) },
                                    zoom = { wakeZoom.value },
                                ),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            HoislyVerticalClock(
                                clock.hours, clock.minutes, hoursInk, minutesInk, referenceInk,
                                blockWidth = with(clockDensity) { clockSize.first.toDp() },
                                blockHeight = with(clockDensity) { clockSize.second.toDp() },
                                brightness = prefs.clockBrightness, fontRes = clockFontRes, tint = clockColor,
                                weight = clockWeight, silver = prefs.clockLook == "silver",
                                modifier = Modifier
                                    .requiredSize(with(clockDensity) { clockSize.first.toDp() }, with(clockDensity) { clockSize.second.toDp() })
                                    .offset(x = screenWidthDp * (Hoisly2Layout.CLOCK_CENTER_X - 0.5f))
                                    .graphicsLayer {
                                        val t = musicT.value.coerceIn(0f, 1f)
                                        alpha = 1f - t
                                        translationY = -72.dp.toPx() * t
                                        scaleX = previewScaleX * (1f - 0.055f * t)
                                        scaleY = previewScaleY * (1f - 0.055f * t)
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                    }
                                    .onGloballyPositioned { c -> if (liftNow() == 0f && exit == null && LockEnter.enter >= 1f) { val r = c.boundsInRoot(); if (r != clockBounds) clockBounds = r } },
                            )
                        }
                        // Hoisly 2: the slot widgets sit on the right, next to the stacked clock (a text widget on top, two round ones below).
                        LockWidgetSlots(
                            editMode, { r -> if (r != slotRects) slotRects = r },
                            Modifier.align(Alignment.TopStart)
                                .offset(x = screenWidthDp * Hoisly2Layout.SLOTS_LEFT, y = screenHeightDpNow * Hoisly2Layout.SLOTS_TOP_OFFSET)
                                .width(screenWidthDp * Hoisly2Layout.SLOTS_WIDTH)
                                .graphicsLayer { alpha = 1f - musicT.value.coerceIn(0f, 1f) },
                            layout = SlotLayout.GRID2,
                            onOpenApp = { p -> if (actions.openApp(p)) requestUnlock() },
                        )
                        }
                    } else if (!h3 && prefs.clockStyle == "minimal") {
                        GlassClock(
                            clock.text,
                            prefs.clockBrightness,
                            Modifier.fillMaxWidth().height(124.dp).padding(vertical = 8.dp).graphicsLayer {
                                val t = musicT.value.coerceIn(0f, 1f)
                                alpha = (1f - t) * ((1f - spreadValue()) / 0.15f).coerceIn(0f, 1f)
                                translationY = -54.dp.toPx() * t
                                scaleX = 1f - 0.045f * t
                                scaleY = 1f - 0.045f * t
                            }
                                .onGloballyPositioned { c -> if (liftNow() == 0f && exit == null && LockEnter.enter >= 1f) { val r = c.boundsInRoot(); if (r != clockBounds) clockBounds = r } },
                            fontRes = when (prefs.clockFont) {
                                "custom" -> CustomClockFont.res
                                "tall" -> R.font.hoisly_lock_tall
                                "sf" -> R.font.lock_sf_ui
                                "rothe" -> R.font.lock_rothefight
                                "disclaimer" -> R.font.lock_disclaimer
                                "hy" -> R.font.lock_hywenhei
                                "antonio" -> R.font.lock_antonio
                                "bebas" -> R.font.lock_bebas
                                else -> R.font.hoisly_lock_clock
                            },
                            tint = lockClockTint(prefs.clockTint),
                        )
                    } else if (clockVisible) Box(Modifier
                        .subjectInFront(
                            if (prefs.clockDepth || Lock3d.on) subjectLayer else null,
                            liftPx = { maxOf(dragDistance, settle.value) },
                            // The subject stays in front while the notifications spread: the clock slides up BEHIND it (it does not
                            // pop out of the depth when the list is swiped).
                            // Same while the music player opens: the clock lifts up BEHIND the object and both fade out together,
                            // so the digits never jump out of the depth effect.
                            visible = { true },
                            alpha = { (1f - musicT.value) },
                            zoom = { wakeZoom.value },
                        )
                        .layout { measurable, constraints ->
                            val morph = morphState.value
                            val p = measurable.measure(constraints)
                            layout(p.width, (p.height * (1f - morph)).toInt().coerceAtLeast(0)) { p.place(0, 0) }
                        }
                        .graphicsLayer {
                            // Jam mengecil dan bergerak ke posisi jam di baris date.
                            val morph = morphState.value
                            val dateH = dateBounds.height
                            val timeW = dateH * 2.2f
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            scaleX = 1f + (timeW / clockSize.first - 1f) * morph
                            scaleY = 1f + (dateH / clockSize.second - 1f) * morph
                            translationX = (dateBounds.width - timeW) / 2f * morph
                            translationY = -(dateH + 4.dp.toPx()) * morph
                            alpha = 1f - ((morph - 0.8f) / 0.2f).coerceIn(0f, 1f)
                        }) {
                        // The slot keeps the old height (so everything below stays where it was) and only grows when the clock does.
                        Box {
                        Box(
                            Modifier.fillMaxWidth().height(androidx.compose.animation.core.animateDpAsState(
                                // Widget di atas: tinggi slot pas dengan jam, jadi widget menempel di bawahnya.
                                with(clockDensity) { (if (widgetsTop) clockSize.second else maxOf(clockBaseHpx, clockSize.second)).toDp() },
                                spring(1f, 300f), label = "slot-jam",
                            ).value).graphicsLayer {
                                val t = musicT.value.coerceIn(0f, 1f)
                                // Jam menyusut HANYA tingginya (jarak pinggir tetap), dan hanya saat kartu teratas mendekat.
                                val h = clockSize.second
                                // Shrink all the way to the small clock (height about a third of its width) before it may fade.
                                val minH = minOf(h, clockSize.first * 0.35f)
                                val sp = spreadValue().coerceIn(0f, 1f)
                                val slots = (if (widgetsTop) lockSlotsH else 0) * (1f - sp * 1.35f).coerceIn(0f, 1f)
                                val cardTop = feedTopPx + lockDeck.topY - (feedGrowPx * sp).toInt()
                                val near = h > 0f && feedTopPx > 0f && lockDeck.topY > 0f && clockBounds.height > 0f
                                val room = if (near) cardTop - clockBounds.top - slots - 8.dp.toPx() else h
                                val squeeze = if (near) room.coerceIn(minH, h) / h else 1f
                                val fade = if (room < minH) 1f - (minH - room) / (minH * 0.5f) else 1f
                                alpha = (1f - t) * fade.coerceIn(0f, 1f)
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                translationY = -72.dp.toPx() * t
                                scaleX = 1f - 0.055f * t
                                scaleY = (1f - 0.055f * t) * squeeze
                            },
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            GlassClock(
                                klckText, prefs.clockBrightness,
                                Modifier.size(with(clockDensity) { clockSize.first.toDp() }, with(clockDensity) { clockSize.second.toDp() })
                                    .graphicsLayer { scaleX = previewScaleX; scaleY = previewScaleY; transformOrigin = TransformOrigin(0.5f, 0f) }
                                    .onGloballyPositioned { c -> if (liftNow() == 0f && exit == null && LockEnter.enter >= 1f) { val r = c.boundsInRoot(); if (r != clockBounds) clockBounds = r; if (!h3 && dragBase == null && musicT.value < 0.01f && spreadValue() < 0.01f && r.height >= clockSize.second - 2f) LockClockGeometry.save(context, r) } },
                                fontRes = clockFontRes,
                                tint = clockColor,
                                weight = clockWeight,
                                stretch = true,
                                lite = dragBase != null,
                                // Clock look chosen in the lock-screen editor: "glass" (Kaca preset) or "silver".
                                silver = prefs.clockLook == "silver",
                                klck = true,
                                // Hoisly 3: flat red digits, nothing of the glass.
                                // Black is drawn as a solid, opaque fill: through the glass renderer it only looked grey.
                                solid = if (h3) clockColor else if (clockColor.red < 0.05f && clockColor.green < 0.05f && clockColor.blue < 0.05f) Color.Black else Color.Unspecified,
                            )
                        }
                        }
                    }
                    // Widget ikut di bawah jam: saat jam pindah ke baris tanggal, widget naik sendiri dengan halus.
                    if (widgetsTop && !compact) {
                        LockWidgetSlots(
                            editMode, { r -> if (r != slotRects) slotRects = r },
                            Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                                .onSizeChanged { lockSlotsH = it.height }
                                .graphicsLayer { alpha = (1f - musicT.value) * (1f - spreadValue() * 1.35f).coerceIn(0f, 1f) },
                            layout = SlotLayout.ROW,
                            onOpenApp = { p -> if (actions.openApp(p)) requestUnlock() },
                        )
                    }
                    if (!stacked) Spacer(Modifier.height(8.dp))
                    if (h3) {
                        // Hoisly 3: the slot widgets in a row right under the clock.
                        Spacer(Modifier.height(Hoisly3Layout.WIDGET_GAP_DP.dp))
                        LockWidgetSlots(
                            editMode, { r -> if (r != slotRects) slotRects = r },
                            Modifier.padding(horizontal = 18.dp).graphicsLayer {
                                val t = musicT.value.coerceIn(0f, 1f)
                                alpha = (1f - t) * (1f - spreadValue() * 1.35f).coerceIn(0f, 1f)
                            },
                            layout = SlotLayout.ROW,
                            onOpenApp = { p -> if (actions.openApp(p)) requestUnlock() },
                        )
                    }
                } else {
                    PresetHeader(preset, presetDate, requestUnlock, prefs)
                    Spacer(Modifier.height(6.dp))
                    PresetBody(
                        preset,
                        PresetData(clock, battery.first, battery.second, weather, dayName, remember { deviceTypeName(context) }),
                        prefs,
                    )
                }
                // Hoisly 2 has no notifications (and no feed): the stacked clock takes that space.
                if (!stacked) {
                    LockFeed(
                        deck = lockDeck,
                        media = if (prefs.showMusic && (cardShown || !glassLike)) media else null,
                        musicProgress = { if (glassLike) musicCard.t.value else 1f },
                        notifications = if (prefs.showNotifications) notifications else emptyList(),
                        expanded = expanded,
                        notificationStyle = prefs.notificationStyle,
                        onExpandedChange = { expanded = it },
                        onMusicExpand = { musicFull = !musicFull },
                        musicArtAlpha = 1f - musicT.value,
                        onMusicArtBounds = { r -> if (r != musicArtBounds && musicT.value == 0f) musicArtBounds = r },
                        spreadProvider = { spreadValue() },
                        onSpreadDrag = { spreadDrag(it) },
                        onSpreadRelease = { spreadRelease(it) },
                        modifier = Modifier.weight(1f).padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)
                            .graphicsLayer {
                                // Fully hidden: moved off screen so the invisible cards cannot be tapped.
                                translationY = if (notifHide > 0.999f) size.height * 3f else notifHide * 160.dp.toPx()
                                alpha = (1f - notifHide).coerceIn(0f, 1f)
                            }
                            .onGloballyPositioned { c -> if (spreadValue() < 0.001f) { val y = c.positionInRoot().y; if (y != feedTopPx) feedTopPx = y } }
                            .layout { measurable, constraints ->
                                val extra = (feedGrowPx * spreadValue()).toInt()
                                val placeable = measurable.measure(constraints.copy(minHeight = constraints.maxHeight + extra, maxHeight = constraints.maxHeight + extra))
                                layout(placeable.width, constraints.maxHeight) { placeable.place(0, -extra) }
                            },
                    )
                }
                if (glassLike || stacked) {
                    LockBottomControls(
                        notificationCount = notifications.size,
                        torchOn = torchOn,
                        batteryLevel = battery.first,
                        charging = battery.second,
                        onTorch = actions.toggleTorch,
                        onCamera = actions.openCamera,
                        onNotifications = {
                            if (fingerMode && !fingerNotifOpen) fingerNotifOpen = notifications.isNotEmpty()
                            else if (notifications.size > 1) expanded = !expanded
                        },
                        onOpenApp = { packages -> if (actions.openApp(packages)) requestUnlock() },
                        // Hoisly 2 moves the battery widget and the logos to the right side of the screen.
                        shortcutApp1 = prefs.shortcutApp1,
                        shortcutApp2 = prefs.shortcutApp2,
                        showBattery = prefs.showWidgets && !stacked,
                        showWidgetSlots = preset == LockPreset.IOS_GLASS && !(wantTop && !stacked && !h3 && ((prefs.clockCompact && prefs.showDate) || clockSize.second <= clockSize.first * 0.45f)),
                        onSlotsBounds = { r -> if (r != slotRects) slotRects = r },
                        showShortcuts = !stacked,
                        widgetKind = prefs.lockWidgetKind,
                        editing = editMode,
                        removable = true,
                        onShortcut = { i ->
                            runCatching { context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                .onSuccess { requestUnlock() }
                        },
                        onHomeBarDoubleTap = { if (exit == null && liftNow() == 0f) editMode = true },
                        center = {
                            val item = if (prefs.showMusic) media else null
                            if (item != null) LockMusicCapsule(
                                item, musicCard,
                                artAlpha = 1f - musicT.value,
                                onArtBounds = { r -> if (!cardShown && musicT.value == 0f && r != musicArtBounds) musicArtBounds = r },
                                onOpenFull = { musicFull = true },
                                swipeToCard = !stacked,
                            )
                        },
                        onWidgetsBounds = { r -> if (r != widgetsBounds) widgetsBounds = r },
                        onShortcutsBounds = { r -> if (r != shortcutsBounds) shortcutsBounds = r },
                    )
                } else {
                    PresetBottomControls(
                        preset = preset,
                        notificationCount = notifications.size,
                        owner = prefs.ownerName.ifBlank { remember { deviceTypeName(context) } },
                        torchOn = torchOn,
                        onTorch = actions.toggleTorch,
                        onCamera = actions.openCamera,
                        onNotifications = { if (notifications.size > 1) expanded = !expanded },
                    )
                }
            }
            }
            // Depth effect (manual): the transparent PNG the user picked is drawn OVER the clock, so the digits pass
            // behind it. Only inside the clock's own rectangle (widgets and notifications stay in front). It fades out
            // as soon as the sheet is pulled up and during the unlock animation, so it never follows the swipe.
            // Hoisly 2: the side widgets (device battery, Spotify, TikTok shortcuts) were removed on purpose.
            LockMusicFull(musicT.value, media, musicArtBounds, clock.text, dateText, onClose = { musicFull = false }, modifier = Modifier.fillMaxSize())
            if (presetPickerOpen && !editMode) {
                LockThemeGallery(
                    wall = wallShot, sheet = sheetShot,
                    onApplied = { wantTop = widgetStore.getBoolean("top", false) },
                    onCustomize = { presetPickerOpen = false; editMode = true },
                    onDismiss = { presetPickerOpen = false },
                )
            }
            if (editMode) {
                val inline = prefs.clockCompact && prefs.showDate && !stacked && !h3 && prefs.clockStyle != "minimal"
                val timeShare = (clock.text.length.toFloat() / (dateText.length + 2 + clock.text.length) + 0.03f).coerceIn(0.2f, 0.45f)
                val splitX = dateBounds.right - dateBounds.width * timeShare
                LockEditOverlay(
                    compactClock = inline,
                    resizable = !(growing && tallH <= smallH),
                    swipeWallpaper = slotPreset && !colorPanelOpen && !depthTileOpen && otherPanel == null && galleryIndex < 0,
                    dateBounds = if (inline) Rect(dateBounds.left, dateBounds.top, splitX - 6f, dateBounds.bottom) else dateBounds,
                    clockBounds = if (inline) Rect(splitX + 6f, dateBounds.top, dateBounds.right + 24f, dateBounds.bottom) else if (frozenSize != null && !clockBounds.isEmpty) Rect(
                        clockBounds.center.x - clockSizeLive.first / 2f, clockBounds.top,
                        clockBounds.center.x + clockSizeLive.first / 2f, clockBounds.top + clockSizeLive.second,
                    ) else clockBounds,
                    widgetsBounds = widgetsBounds,
                    shortcutsBounds = shortcutsBounds,
                    extraBounds = h3Bounds,
                    onExtraTap = { colorPanelOpen = false; depthTileOpen = false; otherPanel = LOCK_H3_WIDGET_COLOR_ID },
                    topInset = 18.dp,
                    onClockTap = { otherPanel = null; depthTileOpen = false; colorPanelOpen = true },
                    onDateTap = { depthTileOpen = false; colorPanelOpen = false; otherPanel = if (h3) LOCK_H3_DATE_COLOR_ID else LOCK_DATE_COLOR_ID },
                    onWidgetsTap = { colorPanelOpen = false; depthTileOpen = false; otherPanel = LOCK_WIDGET_COLOR_ID },
                    onShortcutsTap = { colorPanelOpen = false; depthTileOpen = false; otherPanel = LOCK_SHORTCUT_COLOR_ID },
                    slotRects = if (slotPreset) slotRects else emptyList(),
                    onSlotTap = { i -> colorPanelOpen = false; otherPanel = null; depthTileOpen = false; galleryIndex = i },
                    layers = if (slotPreset) ({
                        LockLayersLayer(
                            depthOn = prefs.clockDepth,
                            depthBusy = depthBusy, depthFailed = depthFailed, depthError = depthError,
                            onDepth = {
                                depthFailed = false
                                depthAttemptKey = null
                                LockScreenPreferences.update(context) { it.copy(clockDepth = !it.clockDepth) }
                            },
                        )
                    }) else null,
                    onResizeStart = { snapJob?.cancel(); resizeStartSize = clockSize; dragBase = clockSize },
                    onResize = { dx, dy ->
                        liveStretch = if (growing) {
                            // Font pendek tidak bisa ditarik; tinggi font kedua yang tersimpan tidak diubah.
                            if (tallH <= smallH) 1f to clockStretch.second else
                            // Tinggi kotak mengikuti jari persis; stretch = posisi tarikan antara kecil dan paling panjang.
                            1f to 1f + CLOCK_PULL_RANGE * (((resizeStartSize.second + dy) / clockScale - smallH) / (tallH - smallH)).coerceIn(0f, 1f)
                        } else LockClockLayout.stretchAfterDrag(
                            clockFit.first, clockFit.second, resizeStartSize.first / clockScale, resizeStartSize.second / clockScale,
                            dx / clockScale, dy / clockScale, clockMaxWpx, clockMaxHpx,
                        )
                    },
                    onResizeEnd = {
                        val st = liveStretch
                        if (st == null) {
                            dragBase = null
                        } else {
                            val target = st.second
                            snapJob = scope.launch {
                                androidx.compose.animation.core.animate(st.second, target, animationSpec = spring(stiffness = 300f)) { v, _ ->
                                    liveStretch = st.first to v
                                }
                                LockScreenPreferences.update(context) { it.copy(clockStretchX = st.first, clockStretchY = target) }
                                dragBase = null
                                if (clockBounds.width > 0f) LockClockGeometry.save(context, clockBounds)
                            }
                        }
                    },
                    onDone = { editMode = false },
                    cancellable = true,
                )
            }
            if (fingerMode && !aodActive && !showPinGate && !editMode && !presetPickerOpen && !musicFull && exit == null) {
                // Di area notifikasi; hilang sementara selama notifikasi dibuka.
                if (notifHide < 0.999f || !fingerNotifOpen) LockFingerprint(
                    enabled = !fingerNotifOpen,
                    onTouch = { LockEnter.byFinger = true; requestUnlock() },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 118.dp)
                        .graphicsLayer { alpha = notifHide.coerceIn(0f, 1f) },
                )
            }
            if (editMode && galleryIndex >= 0 && slotPreset) {
                LockGlassStyle { LockWidgetStockSheet(index = galleryIndex, onClose = { galleryIndex = -1 }) }
            }
            if (editMode && colorPanelOpen) {
                // The clock editor: "Font & Color" on frosted glass (fonts as "12", thickness, colours, dark / light).
                LockClockFontColorPanel(
                    font = prefs.clockFont,
                    onFont = { f ->
                        liveStretch = null
                        // Font tinggi selalu mulai dari ukuran terpendeknya.
                        LockScreenPreferences.update(context) {
                            it.copy(clockFont = f, clockStretchY = if (f == "tall" && it.clockFont != "tall") 1f else it.clockStretchY)
                        }
                    },
                    weight = clockWeight,
                    onWeightChange = { liveWeight = it },
                    onWeightDone = {
                        val w = liveWeight
                        if (w != null) LockScreenPreferences.update(context) { it.copy(clockWeight = w) }
                    },
                    look = prefs.clockLook,
                    onLook = { l -> LockScreenPreferences.update(context) { it.copy(clockLook = l) } },
                    gap = liveGap ?: (if (prefs.clockGapDp >= 0f) prefs.clockGapDp else (systemTop + 5.dp + islandClearance + prefs.clockOffsetY.dp).value),
                    onGapChange = { liveGap = it },
                    onGapDone = {
                        val g = liveGap
                        if (g != null) LockScreenPreferences.update(context) { it.copy(clockGapDp = g) }
                    },
                    onReset = {
                        liveStretch = null
                        liveWeight = null
                        liveGap = null
                        liveScale = null
                        WidgetColors.set(clockColorId, true, null)
                        WidgetColors.save(context, clockColorId)
                        LockScreenPreferences.update(context) { it.copy(clockScale = 1f, clockWeight = USER_DEFAULT_CLOCK_WEIGHT, clockStretchX = 1f, clockStretchY = HOISLY_CLOCK_STRETCH_Y, clockGapDp = if (LockPreset.from(it.preset) == LockPreset.IOS_GLASS) HOISLY_CLOCK_GAP_DP else CLOCK_GAP_AUTO) }
                    },
                    onClose = { WidgetColors.save(context, clockColorId); colorPanelOpen = false },
                    colorId = clockColorId,
                    compact = prefs.clockCompact,
                    onCompact = if (h3 || prefs.clockStyle == "minimal" || !prefs.showDate) null else {
                        { LockScreenPreferences.update(context) { it.copy(clockCompact = !it.clockCompact) } }
                    },
                )
            }
                                if (editMode && otherPanel != null) {
                    val target = otherPanel!!
                    LockGlassStyle { WidgetColorPanel(
                        forId = target,
                        inline = true,
                        glassStyle = true,
                        onClose = { otherPanel = null },
                        extra = when (target) {
                            else -> null
                        },
                    ) }
                }
                }
            }
            }
            if (showPinGate) {
                // Saat PIN terbuka, lembar lockscreen masih "terangkat" sehingga sumber kaca di atas dimatikan
                // (tombol jadi kaca datar). Keypad diberi sumber dan gayanya sendiri supaya tetap Liquid Glass.
                val pinStyle = if (activeGlassMode == GlassMode.Liquid) lockGlassStyle.copy(
                    edge = true,
                    blurStrength = minOf(lockGlassStyle.blurStrength, 0.15f),
                    refraction = maxOf(lockGlassStyle.refraction, 0.8f),
                ) else lockGlassStyle
                CompositionLocalProvider(LocalGlassSource provides lockGlassSource, LocalGlassStyle provides pinStyle) {
                HoislyPinGate(
                    // Keep the PIN canvas crisp; glass controls may sample their own backdrop,
                    // but the full-screen wallpaper must not inherit the notification blur.
                    wallpaper = wallpaper,
                    // Setelah PIN benar, showPinGate TETAP true: kalau dimatikan, isi lockscreen turun lagi.
                    onAuthenticated = { if (pinSetup != null) { showPinGate = false; onPinSetupDone() } else actions.unlock() },
                    onDismiss = { showPinGate = false; scope.launch { settle.snapTo(0f) }; if (pinSetup != null) onPinSetupDone() },
                    setup = pinSetup,
                    onLeaving = { if (pinSetup == null) { pinReturning = true; pinLeaving = true; scope.launch { settle.snapTo(0f) } } },
                )
                }
            }

        }
    }
}

/** Lebar jam Hoisly (tetap), bagian dari lebar layar; tinggi maksimal = lebar x CLOCK_TALL_RATIO. */
private const val CLOCK_MORPH_WIDTH = 528f / 604f
private const val CLOCK_TALL_RATIO = 799f / 528f

/** Rentang stretch dari jam terkecil (1) sampai paling panjang (1 + nilai ini). */
private const val CLOCK_PULL_RANGE = 2f

/** Tahanan karet ala iOS: makin jauh ditarik makin berat, tidak pernah melewati [limit]. */
private fun rubberBand(distance: Float, limit: Float): Float =
    if (limit <= 0f) 0f else limit * (1f - 1f / (distance * 0.55f / limit + 1f))
