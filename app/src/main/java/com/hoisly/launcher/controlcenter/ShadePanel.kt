package com.hoisly.launcher.controlcenter

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.shape.IosShape
import androidx.compose.foundation.border
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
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
import com.hoisly.launcher.ui.theme.Text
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
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.composed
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
import io.github.itshedimisawi.vitro.glassBackdrop
import com.hoisly.launcher.ui.glass.glassStyle
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.settings.LauncherSettings
import android.os.Build

/** The blurred wallpaper that used to cover the app until the first picture landed: it flashed as a different background, so it is off. */
private const val SHOW_WALLPAPER_STAND_IN = false

/** Kecepatan geser halaman Control Center (1 = normal). Sengaja tidak bisa diatur. */
private const val CC_PAGE_SPEED = 1f

/** How long the blurred backdrop takes to disappear once a close has started. */
private const val BACKDROP_CLOSE_MS = 70

private fun frac(v: Float, start: Float, end: Float) = ((v - start) / (end - start)).coerceIn(0f, 1f)

/**
 * HOISLY-CC-GLITCH-FIX: the blurred backdrop, its dim and the tiles used to start on DIFFERENT clocks (backdrop at full strength after
 * 1 % of the pull, tiles only after the panel fade and the row stagger), which showed a few blank blurred frames before the first
 * tile. Now backdrop and dim ramp on one smooth curve driven by the same finger / entrance clock as the tiles.
 */
/** Seberapa kecil aplikasi di belakang saat CC penuh (0.10 = jadi 90%). */
private const val BEHIND_SHRINK = 0.10f

private fun backdropRamp(expansion: Float, @Suppress("UNUSED_PARAMETER") entrance: Float): Float {
    return frac(expansion, 0f, 1f)
}

/** Pages, top to bottom: 0 main, 1 connectivity, 2 music, 3 settings. */
private const val CC_LAST_PAGE = 2
private const val CC_SETTINGS_PAGE = -1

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
    // Control Center follows the global Hoisly glass mode (Liquid when the device can draw it, otherwise Frosted) and the global blur.
    val activeGlassMode = resolveGlassMode(launcherSettings.glassStyle().mode, android.os.Build.VERSION.SDK_INT, runCatching { com.hoisly.launcher.ui.glass.isLiquidGlassReady() }.getOrDefault(false))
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
    val overlayOpen = LocationPill.open || focusPresets.open || connExpand.open || tileZoom.request != null
    val overlayBlur by androidx.compose.animation.core.animateDpAsState(
        if (overlayOpen) 26.dp else 0.dp, androidx.compose.animation.core.tween(240), label = "overlayBlur",
    )
    var page by remember { mutableIntStateOf(0) }
    // Continuous page position (1.0 = page 1): follows the finger while dragging, then springs to the page.
    var pagePos by remember { mutableFloatStateOf(0f) }
    // Finger velocity (px/s, + = down) of the last page swipe: handed to the spring so a fling keeps its speed.
    var flingVy by remember { mutableFloatStateOf(0f) }
    val pageHeightHolder = remember { floatArrayOf(1f) }
    // Mantul antar halaman (lihat AnimasiMantul.kt).
    val pageLag = remember { MantulState() }
    val pagePosNow = remember { { pagePos } }
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val swipeZones = remember { SwipeZones() }
    val settingsScroll = rememberScrollState()
    val shadeScope = rememberCoroutineScope()
    val goToPage: (Int) -> Unit = { target ->
        page = target
        settleJob?.cancel()
        val vPages = -flingVy / (pageHeightHolder[0] * 0.9f)   // px/s -> pages/s (up = forward)
        flingVy = 0f
        settleJob = shadeScope.launch {
            val k = CC_PAGE_SPEED // paten: tidak ikut kecepatan animasi aplikasi
            pageLag.goTo(target, vPages.coerceIn(-6f, 6f))
            var last = 0L
            var moving = true
            while (moving) withFrameNanos { now ->
                val dt = if (last == 0L) 1f / 60f else minOf((now - last) / 1e9f, 0.033f)
                last = now
                moving = pageLag.step(dt * k)
                pagePos = pageLag.position
            }
        }
    }
    LaunchedEffect(config.orientation) {
        if (page > CC_LAST_PAGE) { page = 0; pagePos = 0f }
    }
    val closed by remember(controller) { derivedStateOf { controller.expansion.value == 0f } }
    LaunchedEffect(closed) {
        if (closed) {
            // HOISLY-CC-OPENS-ON-PAGE-2-FIX: a page spring that was still running when the shade closed kept writing pagePos AFTER this
            // reset (page = 0, pagePos = 1): the Control Center then opened on the connectivity page with the heart icon lit.
            settleJob?.cancel()
            settleJob = null
            flingVy = 0f
            page = 0
            pagePos = 0f
            pageLag.snap(0f)
        } else if (page == 0 && settleJob?.isActive != true && kotlin.math.abs(pagePos) > 0.01f) {
            // Opening starts: no finger is on a page yet, so the position can only be a leftover. Always start on the main page.
            pagePos = 0f
            pageLag.snap(0f)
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
    // HOISLY-CC-STALE-BACKDROP-FIX: a kept picture that may still show the PREVIOUS app (app A -> B, then pulling the shade) is not
    // drawn; the backdrop fades in with the fresh picture instead of showing the old app first and being replaced.
    val keptTrusted by ShadeBackdrop.keptTrusted.collectAsState()
    // Gambar yang sudah tampil ditahan selama CC terbuka, supaya kaca tidak kehilangan latar di tengah swipe.
    var heldBackdrop by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val trustedBackdrop = if (backdropFresh || keptTrusted) rawBackdrop else null
    val shadeClosed by remember(controller) { derivedStateOf { controller.expansion.value < 0.01f } }
    if (trustedBackdrop != null) heldBackdrop = trustedBackdrop else if (shadeClosed) heldBackdrop = null
    // Satu latar tetap dari wallpaper: tidak ada screenshot, tidak ada blur live, jadi tidak berkedip.
    val wallpaper by androidx.compose.runtime.produceState(CcWallpaperCache.entry, wallpaperVersion, controller.wantsOpenState.value) {
        value = CcWallpaperCache.load(ctx, wallpaperVersion)
    }
    val windowBlur by ShadeBackdrop.windowBlur.collectAsState()
    // Latar dibiarkan tajam; hanya isi kaca yang diburamkan.
    val blurredBackdrop = if (windowBlur || CcOneShot.pending) null else CcOneShot.image ?: wallpaper?.blurred
    // Kaca timbul Vitro: khusus CC, tidak mengikuti/mengubah mode kaca Hoisly. Butuh Android 13+.
    // Vitro hanya bisa membiaskan gambar milik Hoisly sendiri; dengan blur bawaan latarnya kosong (tile jadi hitam).
    val vitroOn = false // Control Center memakai Liquid Glass Hoisly
    remember { VitroTune.load(ctx) }
    androidx.compose.runtime.SideEffect { com.hoisly.launcher.ui.shape.CapsuleBulge.floatValue = ccPrefs.capsuleBulge }
    LaunchedEffect(ccPrefs.blurIntensity, VitroTune.blur.value) {
        ShadeBackdrop.setBlurStrength(if (vitroOn) VitroTune.backdropStrength(ccPrefs.blurIntensity) else ccPrefs.blurIntensity)
    }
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
    // Saklar mati: kaca tombol juga mengambil warna dari wallpaper, bukan dari layar di belakang.
    val blurScreen = remember(controller.wantsOpenState.value) { CcProjection.zeroDelay(ctx) }
    val wallpaperGlass by androidx.compose.runtime.produceState<GlassSource?>(null, wallpaper?.source, blurScreen) {
        val source = wallpaper?.source
        value = if (blurScreen || source == null) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { prepareLiquid(source, ctx.resources.displayMetrics.density) }
            source
        }
    }
    val glassSource: GlassSource? = when {
        windowBlur || CcOneShot.pending -> null
        !blurScreen -> wallpaperGlass
        else -> CcOneShot.glass
    }

    // Selama screenshot diambil, panel tidak digambar supaya tidak ikut terfoto.
    // Screenshot butuh waktu: setelah jadi, CC menyusul posisi jari secara halus (tidak meloncat).
    val catchUp = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(CcOneShot.pending) {
        if (CcOneShot.pending) catchUp.snapTo(0f) else catchUp.animateTo(1f, tween(90))
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = if (CcOneShot.pending) 0f else catchUp.value }) {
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
        val pageHeightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
        pageHeightHolder[0] = pageHeightPx
        pageLag.travelPx = pageHeightPx * 0.9f
        // Yang direkam hanya latar (gambar blur + redup), bukan tile.
        val vitroBackdrop = io.github.itshedimisawi.vitro.rememberGlassBackdrop()
        val liquidBackdrop = rememberLiquidBackdrop(glassSource, activeGlassMode == GlassMode.Liquid && android.os.Build.VERSION.SDK_INT >= 33)
        // Isi kaca di-blur sendiri dari gambar tajam, mengikuti slider "Blur Liquid Glass".
        val blurDensity = LocalDensity.current.density
        val ccGlassSource = glassSource
        CompositionLocalProvider(
            LocalCcLiquid provides false,
            LocalCcLiquidBackdrop provides liquidBackdrop,
            LocalCcVitro provides vitroBackdrop.takeIf { vitroOn && liquidBackdrop == null },
            LocalCcNative provides true,
            LocalCcLook provides CcLook(shift = ccPrefs.glassBrightness - 0.5f, opacity = ccPrefs.panelOpacity),
            LocalUnit provides unit,
            LocalPalette provides tonePalette,
            LocalPanelRadius provides ccPrefs.panelCornerRadius,
            LocalShadeLight provides light,
            // The glass is smoked, so labels stay white on any wallpaper.
            com.hoisly.launcher.ui.theme.LocalLightBackdrop provides false,
            // Control Center follows the same global Hoisly glass mode as the launcher and lock screen.
            // Reference look = frosted blur with ONE thin rim: no refracting lens bevel (it showed up as layered rings).
            LocalCcFrost provides true,
            LocalGlassSource provides ccGlassSource,
            // Same style object as the launcher / lock screen: mode, opacity, edge, refraction and, above all, the global blur strength.
            LocalGlassStyle provides launcherSettings.glassStyle().copy(
                // Control Center mengikuti pilihan global: Frosted atau Cair.
                mode = activeGlassMode,
                refraction = 1f,
                edge = false, // tanpa pendar lembut; tepi digambar tajam oleh edgeShine
                // Tiles never mix in the sharp picture, so icons and labels behind them cannot show through.
                blurStrength = 1f,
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
            val scrimAlpha = when {
                ccPrefs.backgroundMode == 0 -> 0f
                vitroOn -> maxOf(ccPrefs.backgroundDim, VitroTune.MIN_SCRIM)
                else -> ccPrefs.backgroundDim
            }

            // One backdrop for both sides (Control Center and notifications), so they look the same:
            // the live blur of what is behind, plus (without window blur) the blurred wallpaper and a light dim.
            Box(Modifier.fillMaxSize()) {
                val standInImage by ShadeBackdrop.standIn.collectAsState()
                Box(Modifier.fillMaxSize().glassBackdrop(vitroBackdrop)) {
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
                    reveal.snapTo(if (backdropImage == null) 0f else 1f)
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
                // HOISLY-CC-SHRINK: aplikasi di belakang mengecil mengikuti tarikan, lalu membesar lagi saat ditutup.
                val behind = if (CcOneShot.pending) null else CcOneShot.sharp
                val shrink: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
                    val e = controller.expansion.value.coerceIn(0f, 1f)
                    val s = 1f - BEHIND_SHRINK * e * (2f - e)
                    scaleX = s
                    scaleY = s
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(36.dp * frac(e, 0f, 0.2f))
                    clip = true
                }
                if (behind != null) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            alpha = frac(controller.expansion.value, 0f, 0.05f) * backdropLife.value
                        }.background(Color(0xFF0B0B0C)),
                    ) {
                        Image(behind, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize().graphicsLayer(block = shrink))
                    }
                }

                // Stand-in until the real picture lands: the blurred wallpaper (same colours as the final backdrop), so there is no
                // dark / black flash before it changes. Without a wallpaper copy only a faint neutral veil is used.
                if (SHOW_WALLPAPER_STAND_IN && wantsBlur && standIn && !windowBlur) {
                    val sImg = standInImage
                    val gate: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
                        val expansion = controller.expansion.value.coerceIn(0f, 2f)
                        alpha = (if (landscape) frac(expansion, 1.0f, 1.3f) else backdropRamp(expansion, controller.entrance.value)) *
                            (if (sImg != null) 1f - reveal.value else 0.30f) * backdropLife.value
                    }
                    if (sImg != null) {
                        Image(sImg, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer(block = gate))
                    } else {
                        Box(Modifier.fillMaxSize().graphicsLayer(block = gate).background(if (light) Color(0xFFC4CAD3) else Color(0xFF8A909B)))
                    }
                }
                // Mode 0 ("Jernih") stays clear; Glass and Solid both blur everything around the tiles.
                if (backdropImage != null) {
                    // Satu gambar per buka: tidak ada gambar lama di bawahnya dan tidak ada pergantian.
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            val expansion = controller.expansion.value.coerceIn(0f, 2f)
                            val backdropProgress = if (landscape) frac(expansion, 1.0f, 1.2f) else backdropRamp(expansion, controller.entrance.value)
                            // Latar wallpaper baru menutup di paruh akhir, supaya aplikasi yang mengecil sempat terlihat.
                            val wallpaperOverApp = behind != null && CcOneShot.image == null
                            alpha = (if (wallpaperOverApp) frac(backdropProgress, 0.5f, 1f) else backdropProgress) * reveal.value * backdropLife.value
                            if (behind != null && CcOneShot.image != null) shrink()
                            compositingStrategy = CompositingStrategy.Offscreen
                        },
                    ) {
                        Image(backdropImage, null, contentScale = ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium, modifier = Modifier.fillMaxSize())
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val expansion = controller.expansion.value.coerceIn(0f, 2f)
                            val scrimProgress = if (landscape) frac(expansion, 1.0f, 1.2f) else backdropRamp(expansion, controller.entrance.value)
                            // The dim only appears together with the backdrop picture, never alone over the bare app (that read as a black flash).
                            alpha = scrimProgress * scrimAlpha * backdropLife.value * (if (wantsBlur && !windowBlur) reveal.value else 1f)
                        }
                        .background(Color(0xFF0B0B0C)),
                )
                }

                // While we take over from the phone's own shade, hide it under a quick dark cover (no double panel).
                val coverAlpha by androidx.compose.animation.core.animateFloatAsState(
                    if (controller.systemCover.value) 0.9f else 0f,
                    androidx.compose.animation.core.tween(if (controller.systemCover.value) 50 else 120),
                    label = "systemCover",
                )
                // The cover that hides the phone's own shade is the blurred wallpaper (same look as the backdrop), not black.
                if (coverAlpha > 0.001f) {
                    val cover = blurredBackdrop
                    if (cover != null) Image(cover, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha })
                    else Box(Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha }.background(if (windowBlur) Color(0x66000000) else if (light) Color(0xFFC4CAD3) else Color(0xFF6E747E)))
                }

                // Control Center only: the notification page that used to sit to the side is gone. The Notification Center holds every notification.
                // Halaman tombol disembunyikan selama popup terbuka supaya tidak bertabrakan dengan isinya.
                val zoomFade by androidx.compose.animation.core.animateFloatAsState(if (tileZoom.request != null) 0f else 1f, tween(180), label = "zoomFade")
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = zoomFade }) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .panelDrag(
                                    controller, panelMaxStage,
                                    canPull = { controller.wantsOpen && controller.expansion.value >= panelMaxStage - 0.1f },
                                    onPull = { px ->
                                        settleJob?.cancel()
                                        val max = pageHeightPx * 0.08f
                                        pageLag.tarik(page, max * kotlin.math.tanh(px / (max * 2.5f)))
                                    },
                                    onPullEnd = { goToPage(page) },
                                )
                                .tapToClose(controller)
                                .graphicsLayer {
                                    val rawExpansion = controller.expansion.value
                                    val o = rawExpansion.coerceIn(0f, 2f)
                                    val springOvershoot = ((rawExpansion - 1f).coerceIn(0f, 0.10f)) * 0.16f
                                    val landscapeStage = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    // Portrait: the entrance clock (started with the pull) keeps the panel moving from frame one.
                                    val progress = if (landscapeStage) frac(o, 1f, 2f) else controller.openProgress(frac(o, 0f, 1f))
                                    // Ease-out on the motion only: the finger still drives `progress` 1:1,
                                    // but the panel glides in and settles softly instead of stopping dead.
                                    val eased = if (ccPrefs.animationStyle == 0) {
                                        // iOS-like spring settle: quick start, soft finish.
                                        1f - (1f - progress) * (1f - progress) * (1f - progress)
                                    } else {
                                        // HyperOS-like smooth ease-in-out.
                                        progress * progress * (3f - 2f * progress)
                                    }
                                    alpha = (if (landscapeStage) progress else frac(progress, 0f, 0.8f)) * ccPrefs.panelOpacity
                                    // Reference video: no vertical slide, the controls themselves grow (see ccStagger);
                                    // the panel only breathes a little (94% -> 100%).
                                    translationY = (if (landscapeStage) -(1f - eased) * 56f * pxPerU else -(1f - eased) * 36f * pxPerU - 7f * pxPerU) + (if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 0f else ccPrefs.offsetY) * pxPerU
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
                                    // Both orientations page VERTICALLY: swipe up advances, swipe down returns. A swipe that starts in
                                    // the bottom strip, or one that cannot move on (last page), still closes the Control Center.
                                    .pageSwipe(
                                        swipeZones, { page }, { CC_LAST_PAGE },
                                        onPage = goToPage,
                                        onDrag = { dy ->
                                            settleJob?.cancel()
                                            // A little rubber band past the ends is allowed: the spring pulls it back.
                                            pagePos = (page - dy / (pageHeightPx * 0.9f)).coerceIn(-0.15f, CC_LAST_PAGE + 0.15f)
                                            pageLag.snap(pagePos)
                                        },
                                        onSettle = { goToPage(page) },
                                        onFling = { flingVy = it },
                                        // Halaman pengaturan punya scroll sendiri: pindah halaman hanya kalau sudah di paling atas
                                        // lalu digeser ke bawah.
                                        canStart = { dy -> page != CC_SETTINGS_PAGE || (dy > 0f && settingsScroll.value == 0) },
                                    ),
                            ) {
                                // Clip both outgoing and incoming page layers to the panel viewport.
                                // This prevents page transitions from drawing outside the panel and looking cropped/overlapped.
                                Box(Modifier.fillMaxSize().clipToBounds().graphicsLayer { alpha = 1f - 0.65f * (overlayBlur / 26.dp).coerceIn(0f, 1f) }) {
                                  // Only the pages touched by the motion are composed: the one on screen and,
                                  // while dragging or settling, its neighbour. Each follows pagePos with a
                                  // slide, a slight shrink and a fade, so the swipe shows an effect under the finger.
                                  // Rows lag behind the position, so a page stays composed until its last row has left.
                                  val lo by remember { derivedStateOf { pageLag.frame; kotlin.math.floor(pageLag.minPos(pagePos)).toInt().coerceIn(0, CC_LAST_PAGE) } }
                                  val hi by remember { derivedStateOf { pageLag.frame; kotlin.math.ceil(pageLag.maxPos(pagePos)).toInt().coerceIn(0, CC_LAST_PAGE) } }
                                  // Halaman tetangga disiapkan setelah animasi buka selesai, jadi tidak dibangun di tengah swipe.
                                  var warm by remember { androidx.compose.runtime.mutableStateOf(false) }
                                  androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(450); warm = true }
                                  val extra = if (warm) 1 else 0
                                  for (pg in (lo - extra).coerceAtLeast(0)..(hi + extra).coerceAtMost(CC_LAST_PAGE)) key(pg) {
                                   androidx.compose.runtime.CompositionLocalProvider(
                                       LocalPageLag provides pageLag, LocalPagePos provides pagePosNow, LocalCcPage provides pg,
                                   ) {
                                    Box(
                                        Modifier.fillMaxSize()
                                            // Halaman cadangan diparkir di luar layar: tidak digambar di layar dan tidak menerima sentuhan.
                                            .offset { androidx.compose.ui.unit.IntOffset(0, if (pg < lo || pg > hi) 20_000 else 0) }
                                            .graphicsLayer {
                                            // The main page moves tile by tile (ccPageLag); the other pages move as one block.
                                            if (pg == 0) {
                                                // HOISLY-CC-GLITCH-FIX: the "grow out of a blur" entrance is ONE blur on the whole page (it used to be
                                                // one RenderEffect per tile, dozens of offscreen layers in the first frames = dropped frames / flicker).
                                                if (controller.wantsOpenState.value) {
                                                    ccEntranceBlur(minOf(controller.expansion.value.coerceIn(0f, 1f), controller.entrance.value), density)
                                                }
                                                // Landscape tiles have no per-tile page motion, so there the whole
                                                // main page slides and fades like the other pages.
                                                if (!landscape) return@graphicsLayer
                                            }
                                            // Halaman lain mantul sebagai satu blok.
                                            val ad = kotlin.math.abs(pg - pagePos)
                                            mantul(pageLag, pg, 0f, 1f - 0.05f * kotlin.math.min(1f, ad))
                                            alpha = ccPageAlpha(ad)
                                            compositingStrategy = CompositingStrategy.ModulateAlpha
                                        }.clipToBounds(),
                                    ) {
                                        when (pg) {
                                            0 -> MainPage(states, placed, media, tiles, host, ccPrefs.layout, entrance = {
                                                // Jam animasi sendiri; saat menutup tombol diam supaya tidak ikut goyang.
                                                controller.tileClock()
                                            }) { frac(controller.expansion.value, 1f, 2f) }
                                            1 -> MusicPageLarge(media, host)
                                            else -> ConnectivityPageList(states, tiles, host)
                                        }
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
                // The status bar moves WITH the Control Center: this row is part of the shade, so it rides down with
                // the panel while it is pulled, and sits at the top of the Control Center once open. The fixed bar
                // at the screen top steps aside (StatusBarStore.controlCenterShown) instead of staying over it.
                if (!landscape) {
                    if (!CcCustom.editing) {
                        CcTopButton(Icons.Rounded.Add, "Atur Control Center",
                            Modifier.align(Alignment.TopStart).offset(x = 25.u, y = 19.u), controller) {
                            CcAddMenu.open()
                        }
                        CcTopButton(Icons.Rounded.PowerSettingsNew, "Power",
                            Modifier.align(Alignment.TopEnd).offset(x = (-25).u, y = 19.u), controller) {
                            host.globalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
                        }
                    }
                    IosStatusRow(
                        Modifier.align(Alignment.TopCenter).offset(y = 27.u).width((360f - 56f).u).height(statusBarDp.dp)
                            .graphicsLayer {
                                val o = controller.openProgress(controller.expansion.value.coerceIn(0f, 1f))
                                val eased = 1f - (1f - o) * (1f - o) * (1f - o)
                                alpha = if (CcCustom.editing) 0f else frac(o, 0f, 0.2f)
                                // Geser sama dengan panel tombol.
                                translationY = -(1f - eased) * 36f * pxPerU - 7f * pxPerU * (1f - eased) + (if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 0f else ccPrefs.offsetY) * pxPerU
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                            // Mantul yang sama dengan tombol-tombol.
                            .ccStagger({ controller.tileClock() }, 27f),
                    )
                    // Location pill: above the status row, under the island; main page only, hidden while editing.
                    if (page == 0 && !CcCustom.editing) {
                        LocationPillChip(
                            shown = { controller.expansion.value > 0.01f },
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = 27.u + (statusBarDp / 2f).dp - 42.u)
                                .graphicsLayer {
                                    val o = controller.openProgress(controller.expansion.value.coerceIn(0f, 1f))
                                    alpha = frac(o, 0.5f, 1f)
                                    translationY = (if (config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) 0f else ccPrefs.offsetY) * pxPerU
                                }
                                .ccStagger({ controller.tileClock() }, 0f),
                        )
                    }
                }
                if (!closed) CcLightSensor()
                // Semua popup mewarisi material tombol CC (kaca atau frosted), tanpa override.
                FocusPresetOverlay(
                    focusPresets, states["dnd"],
                    onDnd = { tiles.byId("dnd")?.let { tiles.click(it, host) } },
                    host = host,
                )
                LaunchedEffect(closed) { if (closed) focusPresets.close() }
                ConnectivityExpandedOverlay(connExpand, states, tiles, host)
                LaunchedEffect(closed) { if (closed) connExpand.close() }
                CcAddShortcutOverlay(tiles)
                LaunchedEffect(closed) { if (closed) CcAddMenu.close() }
                LocationPrivacyOverlay(host)
                // Zoom tahan-lama paling atas, supaya juga muncul di atas popup koneksi.
                TileZoomOverlay(tileZoom)
                LaunchedEffect(closed) { if (closed) { tileZoom.close(); CcCustom.editing = false } }
                LaunchedEffect(closed) { if (closed) LocationPill.open = false }
            }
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
    // Same order as the pages: main, connectivity, music, settings (iOS 26 photo: heart, antenna, note).
    val icons = listOf(Icons.Rounded.Favorite, Icons.Rounded.MusicNote, Icons.Rounded.CellTower)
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
internal fun Sliders(brightnessModifier: Modifier, volumeModifier: Modifier, preview: Boolean = false, heightU: Float = 138f, showBrightness: Boolean = true, showVolume: Boolean = true) {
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
    val pill = IosShape(50) // stadium, sama dengan kapsul Focus
    val zoomHost = LocalTileZoom.current
    var bBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var vBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    // trackColor is no longer passed: the Canvas no longer draws a solid background, so the
    // liquid-glass surface shows through the full pill. Only the fill overlay is drawn.

    if (showBrightness) VerticalSlider(
        value = bright,
        onValueChange = { bright = it; if (!preview) Brightness.write(ctx, it) },
        icon = IosIcons.SunDots,
        iconTint = G.yellow,
        onIconClick = { auto = !auto; Brightness.setAuto(ctx, auto) },
        modifier = brightnessModifier.onGloballyPositioned { bBounds = it.boundsInRoot() }.graphicsLayer { shape = pill; clip = true; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button).glassShine(pill),
        onLongPress = if (preview || zoomHost == null) null else ({ zoomHost.openBrightness(bBounds) }),
        fillColor = Color.White.copy(alpha = 0.97f), idleTint = Color.White,
        heightU = heightU, iconDp = 26f,
    )
    if (showVolume) VerticalSlider(
        value = if (muted) 0f else vol,
        onValueChange = { vol = it; muted = false; if (!preview) MediaVolume.write(ctx, it) },
        icon = if (muted || vol == 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        iconTint = G.cyan,
        onIconClick = { MediaVolume.toggleMute(ctx); muted = MediaVolume.isMuted(ctx) },
        steps = MediaVolume.steps(ctx),
        modifier = volumeModifier.onGloballyPositioned { vBounds = it.boundsInRoot() }.graphicsLayer { shape = pill; clip = true; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.glass(pill, G.fill, com.hoisly.launcher.ui.glass.GlassProfile.Button).glassShine(pill),
        onLongPress = if (preview || zoomHost == null) null else ({ zoomHost.openVolume(vBounds) }),
        fillColor = Color.White.copy(alpha = 0.97f), idleTint = Color.White,
        heightU = heightU, iconDp = 27f,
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

/** Vertical drags on empty space: pull down opens, push up closes, pull down while open stretches. */
private fun Modifier.panelDrag(
    controller: ShadeController,
    maxStage: Float,
    canPull: () -> Boolean,
    onPull: (Float) -> Unit,
    onPullEnd: () -> Unit,
) = composed {
    val pullAllowed = rememberUpdatedState(canPull)
    val pull = rememberUpdatedState(onPull)
    val pullEnd = rememberUpdatedState(onPullEnd)
    pointerInput(controller, maxStage) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            // A pull that starts while closed is capped at stage one. Only a fresh gesture
            // beginning from the status-bar-only stage can expand to the Control Center.
            val allowedStage = if (maxStage > 1f && controller.expansion.value >= 0.99f) 2f else 1f
            var pulling = false
            var total = 0f
            var dragged = false
            fun move(dy: Float) {
                if (pulling) {
                    total += dy
                    if (total > 0f) pull.value(total) else {
                        // Jari berbalik ke atas melewati titik awal: lanjut sebagai tarikan tutup.
                        pulling = false
                        pullEnd.value()
                        dragged = true
                        controller.dragBy(total, maxStage = allowedStage)
                    }
                } else {
                    dragged = true
                    controller.dragBy(dy, maxStage = allowedStage)
                }
            }
            val slopChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                pulling = over > 0f && pullAllowed.value()
                move(over)
            }
            if (slopChange != null) {
                verticalDrag(slopChange.id) { change ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    move(change.position.y - change.previousPosition.y)
                    change.consume()
                }
                if (pulling) pullEnd.value()
                if (dragged) controller.settle(tracker.calculateVelocity().y, maxStage = allowedStage)
            }
        }
    }
}

// endregion


// region iOS layout

internal fun shadeActions(tiles: TileRepository, host: ShadeService, ctx: android.content.Context) = PresetActions(
    onTile = { id -> tiles.byId(id)?.let { tiles.click(it, host) } },
    onLongTile = { id -> tiles.byId(id)?.longClick(host) },
    onAdd = { CcAddMenu.open() },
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



/** Salinan gambar latar kaca dengan saturasi [amount]; 1 = asli. */
private fun saturated(image: androidx.compose.ui.graphics.ImageBitmap, amount: Float): androidx.compose.ui.graphics.ImageBitmap {
    if (kotlin.math.abs(amount - 1f) < 0.01f) return image
    val raw = image.asAndroidBitmap()
    // Bitmap HARDWARE tidak bisa digambar di Canvas biasa.
    val source = if (android.os.Build.VERSION.SDK_INT >= 26 && raw.config == android.graphics.Bitmap.Config.HARDWARE) {
        raw.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
    } else raw
    val out = android.graphics.Bitmap.createBitmap(source.width, source.height, android.graphics.Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(amount) })
    }
    android.graphics.Canvas(out).drawBitmap(source, 0f, 0f, paint)
    return out.asImageBitmap()
}

/** Tombol bulat kaca di pojok atas (+ dan power). */
@Composable
private fun CcTopButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier,
    controller: ShadeController, onClick: () -> Unit,
) {
    Box(
        modifier.size(31.u)
            .graphicsLayer {
                // Tombol + "berubah" jadi gelembung: aslinya disembunyikan selama gelembung tampil.
                val hidden = icon == Icons.Rounded.Add && CcAddMenu.bubbleVisible
                alpha = if (hidden) 0f else controller.openProgress(controller.expansion.value.coerceIn(0f, 1f))
            }
            .liquidPress().clip(androidx.compose.foundation.shape.CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { androidx.compose.material3.Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.u)) }
}
