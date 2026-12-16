package com.hoisly.launcher.controlcenter

import androidx.compose.ui.layout.boundsInRoot
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassStyle
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.effectiveGlassMode
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.settings.LauncherSettings
import android.os.Build

/** The blurred wallpaper that used to cover the app until the first picture landed: it flashed as a different background, so it is off. */
private const val SHOW_WALLPAPER_STAND_IN = false

/** How long the blurred backdrop takes to disappear once a close has started. */
private const val BACKDROP_CLOSE_MS = 70

private fun frac(v: Float, start: Float, end: Float) = ((v - start) / (end - start)).coerceIn(0f, 1f)

/** Content margins taken from the reference: 34 on the left, the page rail on the right. */
private const val LEFT = 34f
private const val CONTENT_W = 291f


/**
 * The whole shade, laid out like the reference control center. One stage: pulling the shade
 * down opens it fully. Three pages, switched from the rail on the right edge:
 * heart = the main layout, music = players, antenna = connectivity.
 */
@Composable
fun ShadePanel(controller: ShadeController, tiles: TileRepository, host: ShadeService) {
    val ctx = LocalContext.current
    val launcherSettings by LauncherSettings.get(ctx).state.collectAsState()
    // Control Center uses Liquid glass (lens + specular rim like the iOS 26 photo) whenever the device can draw it, otherwise Frosted.
    // Its glass source is fully blurred (body AND rim, see WallpaperBlur.fromScreenshot(deepFrost)), so nothing is see-through.
    val activeGlassMode = remember(launcherSettings.glassMode) {
        resolveGlassMode(launcherSettings.glassMode, android.os.Build.VERSION.SDK_INT, runCatching { com.hoisly.launcher.ui.glass.isLiquidGlassReady() }.getOrDefault(false))
    }
    val config = LocalConfiguration.current
    val palette = remember(config.uiMode, config.hashCode()) { ShadePalette.from(ctx) }
    val states by tiles.state.collectAsState()
    val placed by tiles.placed.collectAsState()
    val tileSizes by TileLayoutStore.sizes(ctx).collectAsState()
    val media by MediaRepo.items.collectAsState()
    ControlCenterPreferences.init(ctx)
    val ccPrefs by ControlCenterPreferences.state.collectAsState()
    // Text colour of the notification side follows the real brightness behind the shade.
    val backdropLum by ShadeBackdrop.luminance.collectAsState()
    val light = ShadeBackdrop.isLight(backdropLum, ccPrefs.backgroundDim)
    val tonePalette = remember(palette, light, ccPrefs.indicatorColor) {
        val base = palette.adaptTo(light)
        when (ccPrefs.indicatorColor) {
            1 -> base.copy(active = Color(0xFF0A84FF), onActive = Color.White, sliderTrack = Color(0xFF0A84FF).copy(alpha = 0.28f))
            2 -> base.copy(active = Color(0xFF30B36B), onActive = Color.White, sliderTrack = Color(0xFF30B36B).copy(alpha = 0.28f))
            3 -> base.copy(active = Color(0xFFFF9F0A), onActive = Color(0xFF171717), sliderTrack = Color(0xFFFF9F0A).copy(alpha = 0.30f))
            else -> base
        }
    }
    val tileZoom = remember { TileZoomState() }
    val focusPresets = remember { FocusPresetState() }
    val connExpand = remember { ConnectivityExpandState() }
    // While any overlay (zoom card, preset list, big connectivity view) is open, the Control Center behind it is really blurred.
    val overlayOpen = focusPresets.open || connExpand.open || tileZoom.request != null
    val overlayBlur by androidx.compose.animation.core.animateDpAsState(
        if (overlayOpen) 26.dp else 0.dp, androidx.compose.animation.core.tween(240), label = "overlayBlur",
    )
    var page by remember { mutableIntStateOf(0) }
    // Continuous page position (1.0 = page 1): follows the finger while dragging, then springs to the page.
    var pagePos by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val swipeZones = remember { SwipeZones() }
    val sidePager = rememberPagerState(initialPage = 1, pageCount = { 2 })
    val shadeScope = rememberCoroutineScope()
    val goToPage: (Int) -> Unit = { target ->
        page = target
        settleJob?.cancel()
        settleJob = shadeScope.launch {
            androidx.compose.animation.core.animate(
                initialValue = pagePos, targetValue = target.toFloat(),
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 330f),
            ) { v, _ -> pagePos = v }
        }
    }
    LaunchedEffect(config.orientation) {
        if (page > 2) { page = 0; pagePos = 0f }
    }
    val closed by remember(controller) { derivedStateOf { controller.expansion.value == 0f } }
    LaunchedEffect(closed) {
        if (closed) {
            page = 0
            pagePos = 0f
            sidePager.scrollToPage(1)
        }
    }
    // A new wallpaper changes the fallback brightness too.
    val wallpaperVersion = com.hoisly.launcher.ui.glass.rememberWallpaperVersion()
    // (wallpaper brightness is no longer read: text colour does not depend on the wallpaper)

    // Fallback source for devices without Android cross-window blur. Keep this image sharp here;
    // the Compose blur modifier below applies the user's live intensity (including a true 0 dp).
    val wallpaperSource: GlassSource? = null

    // Real-time backdrop: with cross-window blur the window itself blurs the live app behind it every frame.
    // Without it, the backdrop is a snapshot of the real screen taken at the moment of opening; the static
    // wallpaper picture is only the last resort. Glass tiles never sample the wallpaper: they stay translucent
    // so what is really behind the shade shines through them.
    // Backdrop picture, already blurred on the CPU by ShadeBackdrop (so the blur never depends on RenderEffect).
    val rawBackdrop by ShadeBackdrop.backdrop.collectAsState()
    // Nothing older than the opening is drawn: no kept picture of the previous screen, no wallpaper splash (see ShadeBackdrop.fresh).
    val backdropFresh by ShadeBackdrop.fresh.collectAsState()
    // The kept (already blurred) picture is drawn from the very FIRST frame of the swipe, so the blur starts with the pull instead of
    // after the screenshot lands (up to 450 ms later). When the fresh picture arrives it melts into this one (both blurred).
    @Suppress("UNUSED_VARIABLE") val unusedFresh = backdropFresh
    val blurredBackdrop = rawBackdrop
    val windowBlur by ShadeBackdrop.windowBlur.collectAsState()
    LaunchedEffect(ccPrefs.blurIntensity) { ShadeBackdrop.setBlurStrength(ccPrefs.blurIntensity) }
    // Real status-bar height: the shade draws its own status row at the top of its panel (see below).
    val statusBarDp = remember(ctx) {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val px = if (id != 0) ctx.resources.getDimensionPixelSize(id) else 0
        (if (px > 0) px / ctx.resources.displayMetrics.density else 26f).coerceIn(20f, 56f)
    }
    // Control Center glass (Liquid or Frosted, whichever Hiosly uses) samples the REAL screen behind the shade,
    // taken the instant the pull starts; the wallpaper is only the last resort. Never null-source: that is what
    // used to make the tiles flat and see-through.
    val rawScreenGlass by ShadeBackdrop.glassSource.collectAsState()
    val screenGlass = if (backdropFresh) rawScreenGlass else null
    // The wallpaper fallback gets the same deep-frosted body, so tile interiors are blurred in every case.
    val frostedWallpaper: GlassSource? = null
    // Tile glass (frosted inside + reflection) comes from the ONE picture of the real screen taken before opening, never from the
    // wallpaper, and it is not swapped while the panel is open. No picture yet = plain see-through tiles.
    val glassSource: GlassSource? = screenGlass

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        // The original 360dp reference is based on portrait width. In landscape, using maxWidth
        // makes every fixed control several times too large; scale from the short screen edge.
        val unit = if (landscape) {
            minOf(maxWidth.value / 568f, maxHeight.value / 360f)
        } else {
            // Every preset fits in CcPresets.DESIGN_HEIGHT reference dp: shrink on short screens.
            minOf(maxWidth.value / 360f, maxHeight.value / CcPresets.DESIGN_HEIGHT)
        }
        val panelMaxStage = if (landscape) 2f else 1f
        val pageWidthPx = with(LocalDensity.current) { (if (landscape) maxWidth else (360f * unit).dp).toPx() }.coerceAtLeast(1f)
        CompositionLocalProvider(
            LocalUnit provides unit,
            LocalPalette provides tonePalette,
            LocalPanelRadius provides ccPrefs.panelCornerRadius,
            LocalShadeLight provides light,
            // Control Center follows the same global Hoisly glass mode as the launcher and lock screen.
            // Reference look = frosted blur with ONE thin rim: no refracting lens bevel (it showed up as layered rings).
            LocalCcFrost provides true,
            LocalGlassSource provides glassSource,
            LocalGlassStyle provides GlassStyle(
                tintAlpha = launcherSettings.glassTint,
                // The shade draws its own single rim (glassShine); the renderer's edge would be a second line.
                edge = activeGlassMode != GlassMode.Frosted,
                mode = activeGlassMode,
                refraction = if (activeGlassMode != GlassMode.Frosted) 0.5f else launcherSettings.glassRefraction,
                // Light frosted veil (not near-black) so tiles never flash black before the first screenshot lands.
                fallback = Color(0x59FFFFFF),
            ),
            LocalTileSizes provides tileSizes,
            LocalSwipeZones provides swipeZones,
            LocalTileZoom provides tileZoom,
            LocalFocusPresets provides focusPresets,
            LocalConnectivityExpand provides connExpand,
        ) {
            val pxPerU = with(LocalDensity.current) { 1.u.toPx() }
            // Darkness of the backdrop, set by the user (0 = clear .. 85% = dark). The glass on top
            // stays see-through at every value: only the dim behind it changes.
            val scrimAlpha = if (ccPrefs.backgroundMode == 0) 0f else ccPrefs.backgroundDim

            // One backdrop for both sides (Control Center and notifications), so they look the same:
            // the live blur of what is behind, plus (without window blur) the blurred wallpaper and a light dim.
            Box(Modifier.fillMaxSize()) {
                // The blur is drawn by Hoisly itself: a live picture of whatever app is behind the shade, blurred with a
                // CPU blur (ShadeBackdrop.backdrop). It never depends on RenderEffect, Android's window blur, the "disable window blur" developer option,
                // battery saver or a vendor ROM. 0% = fully clear (the real app shows through); 100% = very strong frost.
                val backdropImage: androidx.compose.ui.graphics.ImageBitmap? = blurredBackdrop
                // Until the blurred picture is ready, a dark stand-in covers the app so its text never collides with the
                // tiles. It starts after 0.08 so the screenshot taken before opening stays clean.
                val wantsBlur = ccPrefs.backgroundMode != 0 && ccPrefs.blurIntensity > 0f
                val reveal = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(backdropImage == null) {
                    // A picture that is already there (kept from the last time / prefetched) is in place from the first
                    // frame; only one that lands late fades in. Its alpha follows the opening clock either way.
                    if (backdropImage == null) reveal.snapTo(0f)
                    else if (controller.entrance.value < 0.25f) reveal.snapTo(1f)
                    else reveal.animateTo(1f, tween(140))
                }
                // The backdrop is a picture of the screen from BEFORE the shade opened (the app keeps moving underneath).
                // Fading it with the close spring left that old picture ghosting over the live app, "colliding" with it.
                // So the moment a close starts (wantsOpen false) it leaves on its own short clock; a finger drag keeps
                // following the expansion because wantsOpen stays true while dragging.
                val backdropLife = remember { androidx.compose.animation.core.Animatable(1f) }
                LaunchedEffect(controller) {
                    snapshotFlow { controller.wantsOpenState.value }.collectLatest { wants ->
                        if (wants) backdropLife.snapTo(1f)
                        else backdropLife.animateTo(0f, tween(BACKDROP_CLOSE_MS, easing = androidx.compose.animation.core.LinearEasing))
                    }
                }
                val standIn by remember { derivedStateOf { reveal.value < 1f } }
                val standInImage by ShadeBackdrop.standIn.collectAsState()
                // Stand-in until the real picture lands: the blurred wallpaper (same colours as the final backdrop), so there is no
                // dark / black flash before it changes. Without a wallpaper copy only a faint neutral veil is used.
                if (SHOW_WALLPAPER_STAND_IN && wantsBlur && standIn) {
                    val sImg = standInImage
                    val gate: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
                        val expansion = controller.expansion.value.coerceIn(0f, 2f)
                        alpha = (if (landscape) frac(expansion, 1.0f, 1.3f) else maxOf(frac(expansion, 0f, 0.012f), frac(controller.entrance.value, 0f, 0.02f))) *
                            (if (sImg != null) 1f - reveal.value else 0.30f) * backdropLife.value
                    }
                    if (sImg != null) {
                        Image(sImg, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer(block = gate))
                    } else {
                        Box(Modifier.fillMaxSize().graphicsLayer(block = gate).background(if (light) Color(0xFFC4CAD3) else Color(0xFF8A909B)))
                    }
                }
                // Mode 0 ("Jernih") stays clear; Glass and Solid both blur everything around the tiles.
                if (ccPrefs.backgroundMode != 0 && ccPrefs.blurIntensity > 0f && backdropImage != null) {
                    // New pictures arrive several times a second. The old picture stays fully opaque underneath and the new
                    // one fades in on top, so the blur never lets go (a plain cross-fade would flash the sharp screen).
                    var base by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                    var incoming by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                    val incomingAlpha = remember { androidx.compose.animation.core.Animatable(1f) }
                    LaunchedEffect(backdropImage) {
                        if (base == null) {
                            base = backdropImage
                            return@LaunchedEffect
                        }
                        if (backdropImage == base) return@LaunchedEffect
                        if (controller.wantsOpenState.value && controller.entrance.value < 0.999f) {
                            // Still opening: the late picture melts into the one already there (both are blurred), no jump.
                            incoming = backdropImage
                            incomingAlpha.snapTo(0f)
                            incomingAlpha.animateTo(1f, tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                            base = backdropImage
                            incoming = null
                        } else {
                            // Swap at once: fading the new picture over the old one showed the PREVIOUS app through the new one.
                            incoming = null
                            base = backdropImage
                        }
                    }
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val expansion = controller.expansion.value.coerceIn(0f, 2f)
                            val backdropProgress = if (landscape) frac(expansion, 1.0f, 1.2f) else maxOf(frac(expansion, 0f, 0.012f), frac(controller.entrance.value, 0f, 0.02f))
                            alpha = backdropProgress * reveal.value * backdropLife.value
                            compositingStrategy = CompositingStrategy.Offscreen
                        },
                    ) {
                        (base ?: backdropImage)?.let { img ->
                            Image(img, null, contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium, modifier = Modifier.fillMaxSize())
                        }
                        incoming?.let { img ->
                            Image(
                                img, null, contentScale = ContentScale.Crop,
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = incomingAlpha.value },
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val expansion = controller.expansion.value.coerceIn(0f, 2f)
                            val scrimProgress = if (landscape) frac(expansion, 1.0f, 1.2f) else maxOf(frac(expansion, 0f, 0.012f), frac(controller.entrance.value, 0f, 0.02f))
                            // The dim only appears together with the backdrop picture, never alone over the bare app (that read as a black flash).
                            alpha = scrimProgress * scrimAlpha * backdropLife.value * (if (wantsBlur) reveal.value else 1f)
                        }
                        .background(Color(0xFF0B0B0C)),
                )

                // While we take over from the phone's own shade, hide it under a quick dark cover (no double panel).
                val coverAlpha by androidx.compose.animation.core.animateFloatAsState(
                    if (controller.systemCover.value) 0.9f else 0f,
                    androidx.compose.animation.core.tween(if (controller.systemCover.value) 60 else 160),
                    label = "systemCover",
                )
                // The cover that hides the phone's own shade is the blurred wallpaper (same look as the backdrop), not black.
                if (coverAlpha > 0.001f) {
                    val cover = standInImage ?: rawBackdrop
                    if (cover != null) Image(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha })
                    else Box(Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha }.background(if (light) Color(0xFFC4CAD3) else Color(0xFF6E747E)))
                }

                // Page 0 is the notification shade; a rightward swipe from Control Center reveals it.
                val zoomBlur by androidx.compose.animation.core.animateDpAsState(if (tileZoom.request != null) 16.dp else 0.dp, tween(220), label = "zoomBlur")
                HorizontalPager(
                    state = sidePager,
                    modifier = Modifier.fillMaxSize().then(if (zoomBlur > 0.5.dp) Modifier.blur(zoomBlur) else Modifier),
                    userScrollEnabled = true,
                    key = { it },
                ) { side ->
                    if (side == 0) {
                        NotificationPage(
                            host, onClose = { shadeScope.launch { sidePager.animateScrollToPage(1) } },
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                val o = controller.expansion.value.coerceIn(0f, 2f)
                                val progress = if (landscape) frac(o, 1f, 2f) else frac(o, 0f, 1f)
                                alpha = if (landscape) progress else frac(progress, 0.05f, 0.6f)
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            },
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .panelDrag(controller, panelMaxStage)
                                .tapToClose(controller)
                                .graphicsLayer {
                                    val rawExpansion = controller.expansion.value
                                    val o = rawExpansion.coerceIn(0f, 2f)
                                    val springOvershoot = ((rawExpansion - 1f).coerceIn(0f, 0.10f)) * 0.16f
                                    val landscapeStage = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    // Portrait: the entrance clock (started with the pull) keeps the panel moving from frame one.
                                    val progress = if (landscapeStage) frac(o, 1f, 2f) else maxOf(frac(o, 0f, 1f), controller.entrance.value)
                                    // Ease-out on the motion only: the finger still drives `progress` 1:1,
                                    // but the panel glides in and settles softly instead of stopping dead.
                                    val eased = if (ccPrefs.animationStyle == 0) {
                                        // iOS-like spring settle: quick start, soft finish.
                                        1f - (1f - progress) * (1f - progress) * (1f - progress)
                                    } else {
                                        // HyperOS-like smooth ease-in-out.
                                        progress * progress * (3f - 2f * progress)
                                    }
                                    alpha = (if (landscapeStage) progress else frac(progress, 0f, 0.18f)) * ccPrefs.panelOpacity
                                    // Reference video: no vertical slide, the controls themselves grow (see ccStagger);
                                    // the panel only breathes a little (94% -> 100%).
                                    translationY = (if (landscapeStage) -(1f - eased) * 56f * pxPerU else -(1f - eased) * 10f * pxPerU) + ccPrefs.offsetY * pxPerU
                                    translationX = ccPrefs.offsetX * pxPerU
                                    val base = if (landscapeStage) 0.90f + 0.10f * eased else 0.94f + 0.06f * eased
                                    scaleX = base * ccPrefs.scale
                                    scaleY = (base + springOvershoot) * ccPrefs.scale
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                    // No offscreen buffer for the whole panel: alpha is applied per draw call,
                                    // far cheaper with dozens of glass tiles.
                                    compositingStrategy = CompositingStrategy.ModulateAlpha
                                }
                                // Tall status bars (camera cut-outs) push the tiles down so the status row never overlaps them.
                                .padding(top = if (landscape) 0.dp else (statusBarDp - 26f).coerceAtLeast(0f).dp),
                        ) {
                            Box(
                                // Landscape: the main page uses the whole width itself; the other pages are a centred column.
                                (if (landscape) Modifier.fillMaxSize()
                                else Modifier.align(Alignment.TopCenter).width(360.u).fillMaxHeight())
                                    // Both orientations use horizontal paging: left advances, right returns.
                                    .pageSwipe(
                                        swipeZones, { page }, { 2 },
                                        onPage = goToPage,
                                        onDrag = { dx ->
                                            settleJob?.cancel()
                                            pagePos = (page - dx / pageWidthPx).coerceIn(0f, 2f)
                                        },
                                        onSettle = { goToPage(page) },
                                        // Settings owns vertical scrolling; use its page rail for navigation.
                                        enabled = page != 2,
                                    ),
                            ) {
                                // Clip both outgoing and incoming page layers to the panel viewport.
                                // This prevents page transitions from drawing outside the panel and looking cropped/overlapped.
                                Box(Modifier.fillMaxSize().clipToBounds().then(if (overlayBlur > 0.dp) Modifier.blur(overlayBlur) else Modifier)) {
                                  // Only the pages touched by the motion are composed: the one on screen and,
                                  // while dragging or settling, its neighbour. Each follows pagePos with a
                                  // slide, a slight shrink and a fade, so the swipe shows an effect under the finger.
                                  val lo by remember { derivedStateOf { kotlin.math.floor(pagePos).toInt().coerceIn(0, 2) } }
                                  val hi by remember { derivedStateOf { kotlin.math.ceil(pagePos).toInt().coerceIn(0, 2) } }
                                  for (pg in lo..hi) key(pg) {
                                    Box(
                                        Modifier.fillMaxSize().graphicsLayer {
                                            val d = pg - pagePos
                                            val a = kotlin.math.abs(d).coerceIn(0f, 1f)
                                            // The page leaving drifts slower than the one arriving (parallax).
                                            translationX = d * size.width * (if (d < 0f) 0.55f else 1f)
                                            val sc = 1f - 0.08f * a
                                            scaleX = sc; scaleY = sc
                                            alpha = 1f - 0.75f * a
                                            compositingStrategy = CompositingStrategy.ModulateAlpha
                                        }.clipToBounds(),
                                    ) {
                                        when (pg) {
                                            0 -> MainPage(states, placed, media, tiles, host, ccPrefs.layout, entrance = { controller.entrance.value }) { frac(controller.expansion.value, 1f, 2f) }
                                            1 -> ConnectivityPageList(states, tiles, host)
                                            else -> ControlCenterSettingsPage(ccPrefs, ctx)
                                        }
                                    }
                                  }
                                }
                                if (!landscape) PageRail(page, false) { goToPage(it) }
                            }
                            // Landscape: the page rail sits on the right edge of the screen, outside the centred column.
                            if (landscape) PageRail(page, true) { goToPage(it) }
                        }
                    }
                }
                // The status bar moves WITH the Control Center: this row is part of the shade, so it rides down with
                // the panel while it is pulled, and sits at the top of the Control Center once open. The fixed bar
                // at the screen top steps aside (StatusBarStore.controlCenterShown) instead of staying over it.
                if (!landscape && sidePager.currentPage == 1) {
                    IosStatusRow(
                        Modifier.align(Alignment.TopCenter).width((360f - 56f).u).height(statusBarDp.dp)
                            .graphicsLayer {
                                val o = maxOf(controller.expansion.value.coerceIn(0f, 1f), controller.entrance.value)
                                val eased = 1f - (1f - o) * (1f - o) * (1f - o)
                                alpha = frac(o, 0f, 0.2f)
                                translationY = -(1f - eased) * 56f * pxPerU + ccPrefs.offsetY * pxPerU
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            },
                    )
                }
                // Long-press on any tile: it zooms into its own glass panel (above the pages, below nothing).
                TileZoomOverlay(tileZoom)
                LaunchedEffect(closed) { if (closed) tileZoom.close() }
                // The <> of the Focus pill: the list of saved presets (looks), above the pages.
                FocusPresetOverlay(
                    focusPresets, states["dnd"],
                    onDnd = { tiles.byId("dnd")?.let { tiles.click(it, host) } },
                    host = host,
                )
                LaunchedEffect(closed) { if (closed) focusPresets.close() }
                // Long-press on the connectivity block: the big Airplane / Wi-Fi / Quick Share / Mobile Data / Bluetooth view.
                ConnectivityExpandedOverlay(connExpand, states, tiles, host)
                LaunchedEffect(closed) { if (closed) connExpand.close() }
            }
        }
    }
}

/** Notification side of the shade, matching the iOS rightward-swipe interaction. */
@Composable
private fun NotificationPage(host: ShadeService, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val notifications by NotifListener.items.collectAsState()
    var openMenuKey by remember { mutableStateOf<String?>(null) }
    Column(modifier.padding(start = 18.u, end = 18.u, top = 36.u, bottom = 24.u)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 14.u).pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(onVerticalDrag = { change, drag ->
                    total += drag
                    if (total < -64.dp.toPx()) { change.consume(); onClose(); total = 0f }
                }, onDragEnd = { total = 0f }, onDragCancel = { total = 0f })
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Notifications", color = P.text, fontSize = 24.us, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear all",
                color = P.text.copy(alpha = if (notifications.isEmpty()) 0.35f else 0.85f),
                fontSize = 13.us,
                modifier = Modifier.clickable(enabled = notifications.isNotEmpty()) {
                    NotifListener.instance?.dismissAll()
                    openMenuKey = null
                },
            )
        }
        if (notifications.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No notifications", color = P.textSecondary, fontSize = 15.us)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.u),
            ) {
                items(notifications, key = { it.key }) { item ->
                    NotificationCard(
                        item = item,
                        onOpen = { host.sendPendingIntent(it.contentIntent) },
                        onDismiss = { NotifListener.instance?.dismiss(it) },
                        onAction = { n, index ->
                            val action = n.actions.getOrNull(index)
                            if (action?.remoteInputs?.isNotEmpty() == true) host.openReply(n.key, index)
                            else host.sendPendingIntent(action?.actionIntent)
                        },
                        onSnooze = { NotifListener.instance?.snooze(it, 60L * 60L * 1000L) },
                        onSettings = {
                            host.launch(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, it.pkg),
                            )
                        },
                        menuOpen = openMenuKey == item.key,
                        onMenuOpenChange = { openMenuKey = if (it) item.key else null },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Live panel settings. Values persist immediately. Landscape: two columns, so nothing needs scrolling. */
@Composable
private fun ControlCenterSettingsPage(value: ControlCenterPreferences, context: android.content.Context) {
    var advanced by remember { mutableStateOf(false) }
    val label = Color.White.copy(alpha = 0.90f)
    val muted = Color.White.copy(alpha = 0.62f)
    val update: ((ControlCenterPreferences) -> ControlCenterPreferences) -> Unit = { ControlCenterPreferences.update(context, it) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 38.u, end = 38.u, top = 48.u, bottom = 30.u),
        verticalArrangement = Arrangement.spacedBy(9.u),
    ) {
        Text("Tampilan Control Center", color = Color.White, fontSize = 21.us, fontWeight = FontWeight.SemiBold)
        Text("Atur tampilan dengan mudah. Perubahan tersimpan otomatis.", color = muted, fontSize = 11.us)

        Text("Gaya latar", color = label, fontSize = 13.us)
        Row(horizontalArrangement = Arrangement.spacedBy(8.u)) {
            listOf("Jernih" to 0, "Glass" to 1, "Solid" to 2).forEach { (name, index) ->
                GlassChip(name, value.backgroundMode == index, 12f, { update { it.copy(backgroundMode = index) } }, Modifier.swipeExempt())
            }
        }
        Text("Blur · ${(value.blurIntensity * 100).toInt()}%", color = label, fontSize = 13.us)
        GlassSlider(value.blurIntensity, { v -> update { it.copy(blurIntensity = v) } }, 0f..1f, Modifier.swipeExempt())
        Text("Transparansi panel · ${((1f - value.panelOpacity) * 100).toInt()}%", color = label, fontSize = 13.us)
        GlassSlider(value.panelOpacity, { v -> update { it.copy(panelOpacity = v) } }, 0.45f..1f, Modifier.swipeExempt())
        Text("Gelapkan latar · ${(value.backgroundDim * 100).toInt()}%", color = label, fontSize = 13.us)
        GlassSlider(value.backgroundDim, { v -> update { it.copy(backgroundDim = v) } }, 0f..ControlCenterPreferences.MAX_DIM, Modifier.swipeExempt())

        Text("Warna indikator", color = label, fontSize = 13.us)
        Row(horizontalArrangement = Arrangement.spacedBy(8.u)) {
            listOf("Auto", "Biru", "Hijau", "Oranye").forEachIndexed { index, name ->
                GlassChip(name, value.indicatorColor == index, 11f, { update { it.copy(indicatorColor = index) } }, Modifier.swipeExempt())
            }
        }

        Text(
            if (advanced) "Tutup pengaturan lanjutan  −" else "Pengaturan lanjutan  +",
            color = Color.White, fontSize = 13.us, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(14.u))
                .background(Color.White.copy(alpha = 0.12f))
                .clickable { advanced = !advanced }
                .padding(horizontal = 13.u, vertical = 10.u),
        )
        if (advanced) {
            Text("Ukuran dan posisi", color = label, fontSize = 13.us, fontWeight = FontWeight.SemiBold)
            Text("Ukuran panel · ${(value.scale * 100).toInt()}%", color = label, fontSize = 12.us)
            GlassSlider(value.scale, { v -> update { it.copy(scale = v) } }, 0.75f..1.2f, Modifier.swipeExempt())
            Text("Geser horizontal · ${value.offsetX.toInt()} dp", color = label, fontSize = 12.us)
            GlassSlider(value.offsetX, { v -> update { it.copy(offsetX = v) } }, -48f..48f, Modifier.swipeExempt())
            Text("Geser vertikal · ${value.offsetY.toInt()} dp", color = label, fontSize = 12.us)
            GlassSlider(value.offsetY, { v -> update { it.copy(offsetY = v) } }, -48f..48f, Modifier.swipeExempt())
            Text("Bulat sudut · ${value.panelCornerRadius.toInt()} dp", color = label, fontSize = 12.us)
            GlassSlider(value.panelCornerRadius, { v -> update { it.copy(panelCornerRadius = v) } }, 16f..48f, Modifier.swipeExempt())
            Text("Panjang strip pembuka · ${value.handleLength.toInt()} dp", color = label, fontSize = 12.us)
            GlassSlider(value.handleLength, { v -> update { it.copy(handleLength = v) } }, ControlCenterPreferences.MIN_HANDLE_LENGTH..ControlCenterPreferences.MAX_HANDLE_LENGTH, Modifier.swipeExempt())
            Text("Reset pengaturan", color = Color.White, fontSize = 12.us,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f))
                    .clickable { ControlCenterPreferences.reset(context) }.padding(horizontal = 14.u, vertical = 8.u))
        }
    }
}

// region pages

@Composable
private fun MainPage(
    states: Map<String, TileUi>,
    placed: PlacedTiles,
    media: List<MediaItem>,
    tiles: TileRepository,
    host: ShadeService,
    layout: CcLayout,
    entrance: (() -> Float)? = null,
    progress: () -> Float,
) {
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (!landscape) {
        IosMainPage(states, placed, media, tiles, host, layout, entrance = entrance)
        return
    }
    // Landscape: same tiles / icons / colours, packed over the whole screen width (see CcLandscape).
    LandscapeMain(states, placed, media, tiles, host, layout, progress)
}

@Composable
private fun TileRow(row: List<Tile>, states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, y: Float) {
    // Four 62dp circles spread across the 291dp content width.
    val step = (CONTENT_W - 62f) / 3f
    row.forEachIndexed { i, t ->
        val s = states[t.id] ?: return@forEachIndexed
        Box(Modifier.offset((LEFT + i * step).u, y.u)) {
            GlassCircleTile(s, 62.u, onClick = { tiles.click(t, host) }, onLongClick = { t.longClick(host) })
        }
    }
}

/** Up to fifteen round tiles in four columns. */
@Composable
private fun TileGrid(grid: List<Tile>, states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService, top: Float) {
    val ctx = LocalContext.current
    val size = 60f
    val step = (CONTENT_W - size) / 3f
    val count = grid.size.coerceAtMost(TileLayoutStore.MAX_GRID)
    for (i in 0 until count) {
        val x = LEFT + (i % 4) * step
        val y = top + (i / 4) * (size + 8f)
        Box(Modifier.offset(x.u, y.u)) {
            val t = grid[i]
            states[t.id]?.let { GlassCircleTile(it, size.u, onClick = { tiles.click(t, host) }, onLongClick = { t.longClick(host) }) }
        }
    }
}

@Composable
private fun MusicPage(media: List<MediaItem>, host: ShadeService) {
    Column(Modifier.offset(LEFT.u, 47.u).width(CONTENT_W.u)) {
        if (media.isEmpty()) {
            IosMediaCard(null, host, Modifier.fillMaxWidth().height(139.u))
        } else {
            media.take(3).forEach { m ->
                IosMediaCard(m, host, Modifier.fillMaxWidth().height(139.u))
                Spacer(Modifier.height(14.u))
            }
        }
    }
}

@Composable
private fun ConnectivityPage(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService) {
    val ids = listOf("wifi", "bt", "cell", "airplane", "hotspot", "nfc", "location", "datasaver")
    val step = (CONTENT_W - 62f) / 3f
    Box(Modifier.fillMaxSize()) {
        ids.forEachIndexed { i, id ->
            val s = states[id] ?: return@forEachIndexed
            val x = LEFT + (i % 4) * step
            val y = 47f + (i / 4) * 112f
            ConnectivityButton(
                s, 62.u, 29.u,
                onClick = { tiles.byId(id)?.let { tiles.click(it, host) } },
                onLongClick = { tiles.byId(id)?.longClick(host) },
                modifier = Modifier.offset(x.u, y.u),
            )
            Text(
                s.label, color = Color.White, fontSize = 12.us, lineHeight = 14.us, fontFamily = Op.Body,
                textAlign = TextAlign.Center, maxLines = 2,
                modifier = Modifier.offset((x - 7f).u, (y + 67f).u).width(76.u),
            )
        }
    }
}

/**
 * The page icons down the right edge, like the iOS 26 photo: favourites (main), music note (shortcuts added with +), connectivity, settings.
 * Touch anywhere on the rail and slide up/down: the page under the finger opens at once,
 * so there is no need to tap each icon. A plain tap still works.
 */
@Composable
private fun PageRail(page: Int, landscape: Boolean, onPage: (Int) -> Unit) {
    val icons = listOf(Icons.Rounded.Favorite, Icons.Rounded.CellTower, Icons.Rounded.Settings)
    // Icon centres and the rail's top edge, all in root coordinates.
    val centers = remember { FloatArray(icons.size) }
    val railTop = remember { FloatArray(1) }
    val currentPage by rememberUpdatedState(page)
    val currentOnPage by rememberUpdatedState(onPage)

    val rail = Modifier
        .swipeExempt()
        .onGloballyPositioned { railTop[0] = it.positionInRoot().y }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                fun pick(localY: Float) {
                    val y = localY + railTop[0]
                    var best = 0
                    var bestDist = Float.MAX_VALUE
                    for (i in centers.indices) {
                        val d = kotlin.math.abs(centers[i] - y)
                        if (d < bestDist) { bestDist = d; best = i }
                    }
                    if (best != currentPage) currentOnPage(best)
                }
                pick(down.position.y)
                down.consume()
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull() ?: break
                    pick(change.position.y)
                    change.consume()
                } while (event.changes.any { it.pressed })
            }
        }

    @Composable
    fun Item(i: Int, modifier: Modifier) {
        Box(
            modifier.size(28.u).clip(CircleShape).onGloballyPositioned { c ->
                centers[i] = c.positionInRoot().y + c.size.height / 2f
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icons[i], null, tint = if (page == i) Color.White else Color.White.copy(alpha = 0.42f), modifier = Modifier.size(if (i == 0) 17.u else 18.u))
        }
    }
    if (landscape) {
        // Landscape: the layout sits in the middle, the rail on the right edge of the screen.
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.CenterEnd).then(rail)) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    icons.indices.forEach { Item(it, Modifier) }
                }
            }
        }
    } else {
        // Portrait now includes the fourth Settings stop, so all appearance controls are reachable
        // directly from the Control Center rather than forcing a trip to the app Settings screen.
        Box(Modifier.offset(328.u, 196.u).size(32.u, 194.u).then(rail)) {
            icons.indices.forEach { Item(it, Modifier.offset(2.u, (10f + 56f * it).u)) }
        }
    }
}

// endregion

// region sliders

@Composable
internal fun rememberTick(): Long {
    val now by produceState(0L) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1500)
        }
    }
    return now
}

/** Brightness (sun, yellow) and media volume (speaker, blue): semi-transparent fills on liquid-glass pills. */
@Composable
internal fun Sliders(brightnessModifier: Modifier, volumeModifier: Modifier, preview: Boolean = false, heightU: Float = 138f) {
    val ctx = LocalContext.current
    // In the layout picker the sliders are only a picture: no polling loop, no writes to the system.
    val tick = if (preview) 0L else rememberTick()
    var bright by remember { mutableFloatStateOf(Brightness.read(ctx)) }
    var auto by remember { mutableStateOf(Brightness.isAuto(ctx)) }
    var vol by remember { mutableFloatStateOf(MediaVolume.read(ctx)) }
    var muted by remember { mutableStateOf(MediaVolume.isMuted(ctx)) }
    LaunchedEffect(tick) {
        bright = Brightness.read(ctx); auto = Brightness.isAuto(ctx)
        vol = MediaVolume.read(ctx); muted = MediaVolume.isMuted(ctx)
    }
    val pill = RoundedCornerShape(50)
    val zoomHost = LocalTileZoom.current
    var bBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var vBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // trackColor is no longer passed: the Canvas no longer draws a solid background, so the
    // liquid-glass surface shows through the full pill. Only the fill overlay is drawn.

    VerticalSlider(
        value = bright,
        onValueChange = { bright = it; if (!preview) Brightness.write(ctx, it) },
        icon = Icons.Rounded.WbSunny,
        iconTint = G.yellow,
        onIconClick = { auto = !auto; Brightness.setAuto(ctx, auto) },
        modifier = brightnessModifier.onGloballyPositioned { bBounds = it.boundsInRoot() }.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button).glassShine(pill),
        onLongPress = if (preview || zoomHost == null) null else ({ zoomHost.openBrightness(bBounds) }),
        fillColor = Color.White.copy(alpha = 0.55f), idleTint = Color.White.copy(alpha = 0.75f),
        heightU = heightU, iconDp = 28f,
    )
    VerticalSlider(
        value = if (muted) 0f else vol,
        onValueChange = { vol = it; muted = false; if (!preview) MediaVolume.write(ctx, it) },
        icon = if (muted || vol == 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        iconTint = G.cyan,
        onIconClick = { MediaVolume.toggleMute(ctx); muted = MediaVolume.isMuted(ctx) },
        steps = MediaVolume.steps(ctx),
        modifier = volumeModifier.onGloballyPositioned { vBounds = it.boundsInRoot() }.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button).glassShine(pill),
        onLongPress = if (preview || zoomHost == null) null else ({ zoomHost.openVolume(vBounds) }),
        fillColor = Color.White.copy(alpha = 0.55f), idleTint = Color.White.copy(alpha = 0.75f),
        heightU = heightU, iconDp = 30f,
    )
}

// endregion

// region gestures

/** Closes the shade on a tap that no child handled. */
private fun Modifier.tapToClose(controller: ShadeController) = pointerInput(controller) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val up = waitForUpOrCancellation()
        if (up != null && (up.position - down.position).getDistance() < 20f) controller.close()
    }
}

/** Vertical drags on empty space: pull down opens, push up closes. Single stage. */
private fun Modifier.panelDrag(controller: ShadeController, maxStage: Float) = pointerInput(controller, maxStage) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        // A pull that starts while closed is capped at stage one. Only a fresh gesture
        // beginning from the status-bar-only stage can expand to the Control Center.
        val allowedStage = if (maxStage > 1f && controller.expansion.value >= 0.99f) 2f else 1f
        var started = false
        val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            controller.dragBy(over, maxStage = allowedStage)
            started = true
        }
        if (slopChange != null || started) {
            verticalDrag(slopChange?.id ?: down.id) { change ->
                tracker.addPosition(change.uptimeMillis, change.position)
                controller.dragBy(change.position.y - change.previousPosition.y, maxStage = allowedStage)
                change.consume()
            }
            controller.settle(tracker.calculateVelocity().y, maxStage = allowedStage)
        }
    }
}

// endregion


// region iOS layout

internal fun shadeActions(tiles: TileRepository, host: ShadeService, ctx: android.content.Context) = PresetActions(
    onTile = { id -> tiles.byId(id)?.let { tiles.click(it, host) } },
    onLongTile = { id -> tiles.byId(id)?.longClick(host) },
    onAdd = { host.launch(Intent(ctx, TileEditActivity::class.java)) },
    onPower = { host.globalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG) },
    onInternet = { host.launch(settingsIntent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) },
)

/**
 * The chosen preset (see [CcPresets]) drawn by [PresetCanvas], the same code the layout picker uses
 * for its miniatures. The + and power buttons are part of it, so they exist and work in every layout.
 */
@Composable
private fun IosMainPage(
    states: Map<String, TileUi>, placed: PlacedTiles, media: List<MediaItem>, tiles: TileRepository,
    host: ShadeService, layout: CcLayout, page: Int = 0, entrance: (() -> Float)? = null,
) {
    val ctx = LocalContext.current
    val preset = remember(layout) { CcPresets.get(layout) }
    val actions = remember(tiles, host, ctx) { shadeActions(tiles, host, ctx) }
    // The Edit tiles lists decide which tiles fill the layout's slots, so editor and shade are always in step.
    val assignment = remember(placed) { TileLayout(placed.highlight.map { it.id }, placed.grid.map { it.id }) }
    PresetCanvas(preset, states, media.firstOrNull(), host, actions, liveSliders = true, assignment = assignment, page = page, entrance = entrance)
}

// endregion


