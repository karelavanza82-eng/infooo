package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.ui.graphics.TransformOrigin

import com.hoisly.launcher.ui.widgets.LOCK_SHORTCUT_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColorPanel
import com.hoisly.launcher.ui.widgets.ncColorId
import com.hoisly.launcher.ui.widgets.lockInk
import com.hoisly.launcher.ui.widgets.LocalNcColors
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hoisly.launcher.R
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifListener
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.glass.GlassMode
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.CompositingStrategy
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlin.math.roundToInt
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.GlassStyle
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.effectiveGlassMode
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.resolveGlassMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/*
 * Notification Center (HOISLY 2.2.1)
 *
 * On Home, a downward swipe that starts inside a small zone near the top of the screen pulls down a COPY of the
 * Hoisly lock screen (same clock, widgets, music, stacked notifications, shortcuts, flashlight / camera, glass
 * look). The difference with the real lock screen: there is no PIN and no unlock, the device is already unlocked.
 * Swipe up (or Back) puts it away again.
 *
 * Glass follows the global setting exactly like the lock screen (Frosted -> frosted, Liquid Glass -> liquid).
 * The zone (distance from the top and height) is adjustable in Settings > Lock Screen > Notification Center.
 */

// ------------------------------------------------------------------------------------------ state

/** Lets the pull sheet (Home host or the all-apps overlay) tell Home to play its spring-in. */
object NotificationCenterBridge {
    /** Emitted when the sheet starts to close: Home plays the Home half of the unlock motion (no page jump). */
    val homeSpring: MutableSharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 1)
    /** Screenshot of the app in front, taken when the finger lands; only the all-apps overlay uses it. */
    val frozen = mutableStateOf<ImageBitmap?>(null)
    /** The all-apps overlay's sheet, so Home can bend itself live when that sheet is pulled over it. */
    val overlayState = mutableStateOf<NotificationCenterState?>(null)
    @Volatile var homeResumed = false
}

/**
 * How far the sheet is pulled: 0 = away, 1 = fully open. Animated by springs, driven by the finger while dragging.
 * [tuning] is the pull feel (sensitivity) and can change at any time; [onCloseStart] fires once when a sheet that
 * was (mostly) open starts to close.
 */
@Stable
class NotificationCenterState(
    private val scope: CoroutineScope,
    /** Called once when a sheet that was fully open has finished closing (the sheet is completely gone). */
    private val onCloseStart: () -> Unit = {},
) {
    var fraction by mutableFloatStateOf(0f)
        private set
    /** Edit mode (double tap on the home bar): the close swipe is off meanwhile. */
    var editing by mutableStateOf(false)
    /**
     * Opacity of the wallpaper "backdrop" that stays behind the sheet while it is put away (so Home's apps do not
     * show up the moment the sheet moves up). 1 while closing, then fades out once the sheet is completely away.
     */
    var backdropAlpha by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null
    private var backdropJob: Job? = null
    /** The sheet reached fully open since it was last completely away (only then closing shows the backdrop / spring). */
    private var wasFullyOpen = false
    /** Furthest the sheet got since it was last completely away. Any real pull (15% of the screen or more) counts as "opened" for the spring. */
    private var peak = 0f

    @Volatile var tuning: NcTuning = NcTuning()
    /** Whether the Home spring-in should play when closing (a setting). */
    @Volatile var springOnClose: Boolean = true
    /** Whether the wallpaper backdrop is used while closing (a setting; the all-apps overlay only uses it over Home). */
    @Volatile var backdropEnabled: Boolean = true

    /** True from the first pixel of the pull until the sheet is completely away again. */
    val visible: Boolean get() = fraction > 0f
    /** True while the sheet OR its closing backdrop is on screen. */
    val active: Boolean get() = fraction > 0f || backdropAlpha > 0f

    private fun showBackdrop() {
        backdropJob?.cancel()
        backdropAlpha = 1f
    }

    private fun clearBackdrop() {
        backdropJob?.cancel()
        backdropAlpha = 0f
    }

    private fun fadeBackdrop() {
        backdropJob?.cancel()
        if (backdropAlpha <= 0f) return
        backdropJob = scope.launch {
            animate(
                initialValue = backdropAlpha,
                targetValue = 0f,
                animationSpec = tween(durationMillis = BACKDROP_FADE_MS),
            ) { value, _ -> backdropAlpha = value.coerceIn(0f, 1f) }
            backdropAlpha = 0f
        }
    }

    /** The sheet is completely away. [wasOpen] = it had been fully open before (a real close, not an aborted pull). */
    private fun finishClose(wasOpen: Boolean) {
        val pulledFar = peak >= 0.15f
        peak = 0f
        wasFullyOpen = false
        if (wasOpen && backdropEnabled) {
            // Wallpaper stays up until now, then fades away while Home's icons spring in.
            fadeBackdrop()
        } else {
            clearBackdrop()
        }
        // The spring does not depend on how the sheet was opened or whether a finger is still down: any real pull springs.
        if ((wasOpen || pulledFar) && springOnClose) onCloseStart()
    }

    /**
     * Finger-driven position (0..1). Reaching 0 by the finger is a normal close.
     * [sticky] = false skips the "fully open" dead zone. The close swipe uses that: it only starts after a deliberate
     * move, so the dead zone there would only make the sheet jump ~3% the moment it is left.
     */
    fun dragTo(value: Float, sticky: Boolean = true) {
        job?.cancel()
        val wasOpen = wasFullyOpen
        // "Sticky" fully-open: once the sheet is completely open, finger tremor of a few pixels (a finger resting on
        // the screen) must not make it jitter. Only a deliberate move beyond [OPEN_STICK] lets it leave the top.
        if (sticky && wasOpen && fraction >= 0.995f && value >= 1f - OPEN_STICK) {
            fraction = 1f
            if (backdropAlpha > 0f) clearBackdrop()
            return
        }
        fraction = value.coerceIn(0f, 1f)
        if (fraction > peak) peak = fraction
        if (fraction >= 0.995f) { wasFullyOpen = true; clearBackdrop() }
        else if (wasOpen && fraction > 0f && backdropEnabled) showBackdrop()
        if (fraction <= 0f) finishClose(wasOpen)
    }

    /** Away at once with no animation and no spring (screen off, another app came to the front, ...). */
    fun dismiss() {
        job?.cancel()
        fraction = 0f
        wasFullyOpen = false
        peak = 0f
        clearBackdrop()
    }

    /** [velocity] is in fractions per second (positive = opening). */
    fun settle(open: Boolean, velocity: Float = 0f) {
        job?.cancel()
        val closingFromOpen = !open && wasFullyOpen
        if (closingFromOpen && backdropEnabled) showBackdrop()
        val stiffness = tuning.stiffness
        job = scope.launch {
            animate(
                initialValue = fraction,
                targetValue = if (open) 1f else 0f,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness),
            ) { value, _ ->
                fraction = value.coerceIn(0f, 1f)
                if (fraction > peak) peak = fraction
                if (fraction >= 0.995f) { wasFullyOpen = true; if (backdropAlpha > 0f) clearBackdrop() }
            }
            fraction = if (open) 1f else 0f
            if (open) { wasFullyOpen = true; clearBackdrop() } else finishClose(closingFromOpen)
        }
    }

    fun close() = settle(open = false)

    private companion object {
        const val BACKDROP_FADE_MS = 300
        /** Fraction of the screen the finger must travel from "fully open" before the sheet starts to leave. */
        const val OPEN_STICK = 0.03f
    }
}

internal fun shouldStayOpen(fraction: Float, velocityY: Float, threshold: Float, flingPxPerSec: Float): Boolean = when {
    velocityY > flingPxPerSec -> true
    velocityY < -flingPxPerSec -> false
    else -> fraction > threshold
}

// ------------------------------------------------------------------------------------------ edge refraction

private const val NC_CORNER_DP = 48
internal const val NC_LENS_AGSL = """
uniform shader content;
uniform float2 res;
uniform float edge;
uniform float radius;
uniform float band;
uniform float amount;

half4 main(float2 p) {
    float halfW = res.x * 0.5;
    float2 q = float2(abs(p.x - halfW) - (halfW - radius), p.y - (edge - radius));
    float d = edge - p.y;
    float2 n = float2(0.0, 1.0);
    if (q.x > 0.0 && q.y > 0.0) {
        d = radius - length(q);
        n = normalize(q) * float2(p.x < halfW ? -1.0 : 1.0, 1.0);
    }
    if (d < 0.0 || d > band) return content.eval(p);
    float x = 1.0 - d / band;
    float2 o = -n * amount * x * x * x;
    half4 r = content.eval(p + o * 1.04);
    half4 g = content.eval(p + o);
    half4 b = content.eval(p + o * 0.96);
    float glow = 0.04 * x * x;
    return half4(r.r + glow, g.g + glow, b.b + glow, g.a);
}
"""

/** Bends Home itself in a thick band above the sheet's bottom edge while the sheet is on its way (API 33+). */
internal fun Modifier.ncEdgeLens(state: NotificationCenterState): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    return composed {
        val shader = remember { android.graphics.RuntimeShader(NC_LENS_AGSL) }
        graphicsLayer {
            val f = maxOf(state.fraction, NotificationCenterBridge.overlayState.value?.fraction ?: 0f)
            renderEffect = if (f <= 0f || f >= 0.995f) null else {
                shader.setFloatUniform("res", size.width, size.height)
                shader.setFloatUniform("edge", f * size.height)
                shader.setFloatUniform("radius", NC_CORNER_DP.dp.toPx())
                shader.setFloatUniform("band", 68.dp.toPx())
                shader.setFloatUniform("amount", 28.dp.toPx())
                android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
            }
        }
    }
}

/** Lensa yang sama untuk lock screen: membelokkan wallpaper di tepi bawah lembar yang sedang diusap ke atas (API 33+). */
internal fun Modifier.lockEdgeLens(lift: Float, corner: Float): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    return composed {
        val shader = remember { android.graphics.RuntimeShader(NC_LENS_AGSL) }
        graphicsLayer {
            renderEffect = if (lift <= 1f || lift >= size.height) null else {
                shader.setFloatUniform("res", size.width, size.height)
                shader.setFloatUniform("edge", size.height - lift)
                shader.setFloatUniform("radius", corner.coerceAtLeast(1f))
                shader.setFloatUniform("band", 68.dp.toPx())
                shader.setFloatUniform("amount", 28.dp.toPx())
                android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
            }
        }
    }
}

// ------------------------------------------------------------------------------------------ gestures

/**
 * Watches (never blocks) every touch on Home. A touch that starts inside the zone and moves DOWN claims the
 * gesture and pulls the sheet. Horizontal or upward movement is left alone, so the pager, icon drags, long
 * presses and the normal "swipe down = Search" outside the zone keep working exactly as before.
 */
internal fun Modifier.notificationCenterPull(
    state: NotificationCenterState,
    zoneTopDp: () -> Float,
    zoneHeightDp: () -> Float,
    allowed: () -> Boolean,
): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!allowed() || state.visible) return@awaitEachGesture
        val top = zoneTopDp().dp.toPx()
        val bottom = top + zoneHeightDp().dp.toPx()
        if (down.position.y < top || down.position.y > bottom) return@awaitEachGesture
        val screenHeight = size.height.toFloat().coerceAtLeast(1f)
        val tune = state.tuning
        val slop = viewConfiguration.touchSlop * tune.startSlopFactor
        val fling = tune.flingThresholdDp.dp.toPx()
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var claimed = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!claimed && (event.changes.size > 1 || change.isConsumed)) break
            if (claimed && !allowed()) { state.settle(open = false); break }
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) {
                if (claimed) {
                    val v = tracker.calculateVelocity().y
                    state.settle(
                        open = shouldStayOpen(state.fraction, v, tune.openThreshold, fling),
                        velocity = v * tune.pullGain / screenHeight,
                    )
                }
                break
            }
            val travel = change.position - down.position
            if (!claimed && (abs(travel.x) > slop || abs(travel.y) > slop)) {
                // Forgiving: a slightly diagonal pull still counts. Only upward or clearly sideways movement gives up.
                if (travel.y > slop * 0.5f && travel.y > abs(travel.x) * 0.6f) claimed = true
                else if (travel.y < 0f || abs(travel.x) > abs(travel.y) * 2f) break
            }
            if (claimed) {
                change.consume()
                state.dragTo(travel.y * tune.pullGain / screenHeight)
            }
        }
    }
}

/**
 * Swipe up anywhere on the open sheet puts it away. A SMALL swipe is enough (the sheet follows the finger faster than
 * 1:1 while closing, and a short flick closes it). Watches on the Initial pass so a child (notification list, buttons)
 * cannot swallow the swipe; taps are left alone. Works the same whether the sheet was pulled with the finger held or
 * after the finger was lifted.
 */
private fun Modifier.notificationCenterClose(state: NotificationCenterState, feed: NcFeedGuard): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (state.editing) return@awaitEachGesture
        // A touch on the notification list while the list can still scroll up is the LIST's gesture (scrolling the
        // notifications). Closing only takes over where the list has nothing left to scroll (or outside the list).
        if (feed.listOwnsTouch(down.position)) return@awaitEachGesture
        // Same rule as the lock screen: with notifications, a swipe above the bottom zone spreads / scrolls them;
        // closing starts in the bottom zone (flashlight / camera / home bar).
        // Closing has its OWN small area: the capsule / bottom controls row (circled by the user). A swipe anywhere else on the
        // fully open sheet never closes it (that area is for revealing the notifications). A half-closed sheet can be grabbed anywhere.
        if (state.fraction >= 0.995f && down.position.y < size.height - NC_CLOSE_ZONE_DP.dp.toPx()) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        val slop = viewConfiguration.touchSlop
        val screenHeight = size.height.toFloat().coerceAtLeast(1f)
        var claimed = false
        var startFraction = 1f
        var startY = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!claimed && event.changes.size > 1) break
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) {
                if (claimed) {
                    val tune = state.tuning
                    val v = tracker.calculateVelocity().y
                    val fling = minOf(tune.flingThresholdDp, CLOSE_FLING_DP).dp.toPx()
                    state.settle(
                        open = shouldStayOpen(state.fraction, v, tune.closeKeepOpenAbove, fling),
                        velocity = v * tune.pullGain / screenHeight,
                    )
                }
                break
            }
            val travel = change.position - down.position
            if (!claimed) {
                if (abs(travel.x) > slop * 2f && abs(travel.x) > abs(travel.y) * 1.5f) break // sideways: not for us
                val up = -travel.y > maxOf(slop * 1.5f, 24.dp.toPx()) && -travel.y > abs(travel.x) * 0.8f
                // Downward only while the sheet is not fully open (a finger taking a half-closed sheet back down).
                val downwards = travel.y > slop && travel.y > abs(travel.x) * 0.6f && state.fraction < 0.995f
                if (up || downwards) {
                    claimed = true
                    startFraction = state.fraction
                    startY = change.position.y
                }
            }
            if (claimed) {
                change.consume()
                val gain = state.tuning.pullGain * CLOSE_GAIN_BOOST
                state.dragTo(startFraction + (change.position.y - startY) * gain / screenHeight, sticky = false)
            }
        }
    }
}

/**
 * Tells the close swipe where the notification list is and whether it can still scroll up. Filled in by
 * [NotificationCenterSheet] (container) and [NotificationCenterContent] (list); only read inside the gesture.
 */
@Stable
internal class NcFeedGuard {
    var container: LayoutCoordinates? = null
    var feed: LayoutCoordinates? = null
    var deck: DeckScroll? = null
    var canSpread = false

    /** [position] is in the container's (stable, never translated) coordinates. */
    fun listOwnsTouch(position: Offset): Boolean {
        val state = deck ?: return false
        if (!state.canScrollForward) return false
        val c = container ?: return false
        val f = feed ?: return false
        if (!c.isAttached || !f.isAttached) return false
        return c.localBoundingBoxOf(f, clipBounds = false).contains(position)
    }
}

private const val NC_BOTTOM_ZONE_DP = 190
/** Height (dp, from the bottom edge) of the area where a swipe up closes the Notification Center: capsule + flashlight / camera row. */
private const val NC_CLOSE_ZONE_DP = 110

/** While closing, the sheet moves this much faster than the finger so a short swipe is enough. */
private const val CLOSE_GAIN_BOOST = 1.0f
/** A flick faster than this (dp/s) closes the sheet no matter how short. */
private const val CLOSE_FLING_DP = 160f

// ------------------------------------------------------------------------------------------ host

/**
 * Always composed on Home while the feature is on (cheap: it only prepares the wallpaper / glass inputs); the
 * sheet itself is composed only while it is pulled down.
 */
@Composable
fun NotificationCenterHost(
    state: NotificationCenterState,
    enabled: Boolean,
    /** False in the all-apps overlay: it is not an Activity, so it has no back dispatcher (the window handles Back). */
    handleBack: Boolean = true,
    /** True in the all-apps overlay: keeps the bottom controls off the system gesture bar. */
    overlayMode: Boolean = false,
) {
    if (!enabled) {
        LaunchedEffect(Unit) { state.dismiss() }
        return
    }
    val context = LocalContext.current
    remember { NotificationCenterPreferences.init(context) }
    val ncStored by NotificationCenterPreferences.state.collectAsState()
    val ncLockPrefs by LockScreenPreferences.state.collectAsState()
    val ncPrefs = remember(ncStored, ncLockPrefs) { ncStored.mirror(ncLockPrefs) }
    // The pull feel (sensitivity) is read live by the gesture code through the state object.
    SideEffect {
        state.tuning = ncPrefs.tuning()
        state.springOnClose = ncPrefs.homeSpring
        // In the all-apps overlay the service decides per open (only over Home); on Home itself it is just the setting.
        if (!overlayMode) state.backdropEnabled = ncPrefs.closeBackdrop
    }
    val launcherSettings by LauncherSettings.get(context).state.collectAsState()
    val activeGlassMode = resolveGlassMode(launcherSettings.effectiveGlassMode, Build.VERSION.SDK_INT, isLiquidGlassReady())
    // Own wallpaper of the Notification Center (set in its settings), else the same picture as Home / Lock Screen.
    val userWallpaper by rememberNotificationCenterWallpaper(ncPrefs.wallpaperVersion)
    // While a song PLAYS the sheet's wallpaper is the song's own artwork (moving, like an album video); when it is paused or
    // nothing plays it goes straight back to the wallpaper the user picked for the Notification Center.
    val hostMedia by MediaRepo.items.collectAsState()
    val playingItem = hostMedia.firstOrNull { it.playing }
    val playingArt = playingItem?.art
    // The player republishes itself (with a NEW artwork object) on every play / pause. The converted wallpaper is therefore
    // remembered per TRACK, not per object: the same picture comes back every time, so its blur is found in the cache and
    // nothing is rebuilt (that rebuild was what made all the glass blink).
    // The song artwork no longer replaces the Notification Center wallpaper: it always keeps the wallpaper the user picked.
    val musicWallpaper: ImageBitmap? = null
    val musicOn = false
    val targetWallpaper: ImageBitmap? = if (musicOn) musicWallpaper else userWallpaper
    val backdrop = remember { LockBackdropState() }
    // The picture and its blurred copy change TOGETHER, in one step, once the blur is ready: the glass never samples a sharp
    // picture (or the old picture's blur) for a moment, which is what showed as blinking on every object.
    var wallpaper by remember { mutableStateOf(targetWallpaper) }
    LaunchedEffect(targetWallpaper, launcherSettings.blurEffect, activeGlassMode) {
        val source = targetWallpaper
        val blurred = if (source == null || !launcherSettings.blurEffect) {
            null
        } else {
            val liquid = activeGlassMode == GlassMode.Liquid
            GlassBodyCache.peek(source, liquid) ?: withContext(Dispatchers.Default) { GlassBodyCache.compute(source, liquid) }
        }
        backdrop.blurred = blurred
        wallpaper = source
    }
    // Depth effect: the subject of the picture the sheet really shows (its own wallpaper, else Home's) is cut out automatically,
    // once per picture, just like the Lock Screen does. Nothing runs while the switch is off.
    val ownWallpaper = ncPrefs.wallpaperVersion > 0L
    LaunchedEffect(ncPrefs.clockDepth, userWallpaper, musicOn) {
        // The depth cut-out belongs to the user's wallpaper: never cut the song artwork.
        if (musicOn) return@LaunchedEffect
        val wp = userWallpaper ?: return@LaunchedEffect
        if (!ncPrefs.clockDepth) return@LaunchedEffect
        val soft = withContext(Dispatchers.Default) {
            val b = wp.asAndroidBitmap()
            if (b.config == Bitmap.Config.ARGB_8888 && !b.isRecycled) b else b.copy(Bitmap.Config.ARGB_8888, false)
        }
        val key = withContext(Dispatchers.Default) { runCatching { LockSubjectLayer.fingerprint(soft) }.getOrDefault("") }
        if (NotificationCenterSubject.isCurrent(context, key)) return@LaunchedEffect
        if (LockSubjectLayer.samePicture(NotificationCenterSubject.failedKey, key)) return@LaunchedEffect
        // Not while Home is still starting up (keeps the first seconds smooth); the cut-out is cached on disk afterwards.
        delay(2_500L)
        // Home and the all-apps overlay both host the sheet: only one of them may cut at a time.
        if (!NotificationCenterSubject.busy.compareAndSet(false, true)) return@LaunchedEffect
        try {
            val ok = LockSubjectCutout.generate(context, soft) { bmp, k -> NotificationCenterSubject.save(context, bmp, k) }
            NotificationCenterSubject.failure.value = if (ok) "" else LockSubjectCutout.lastError
            if (!ok) {
                // The switch stays as the user set it; only the cut-out of the other picture is dropped.
                NotificationCenterSubject.failedKey = key
                NotificationCenterSubject.remove(context)
            }
        } finally {
            NotificationCenterSubject.busy.set(false)
        }
    }
    val glassSource = remember(wallpaper, backdrop.blurred, activeGlassMode, launcherSettings.blurEffect) {
        val sharp = wallpaper
        if (sharp == null) null else {
            val sampled = if (launcherSettings.blurEffect) backdrop.blurred ?: sharp else sharp
            val body = runCatching {
                if (sampled.width == sharp.width && sampled.height == sharp.height) sampled
                else Bitmap.createScaledBitmap(sampled.asAndroidBitmap(), sharp.width, sharp.height, true).asImageBitmap()
            }.getOrNull()
            if (body == null) null else GlassSource(
                image = sampled,
                downscale = ((sharp.width * LOCK_WALLPAPER_DOWNSCALE) / sampled.width).coerceAtLeast(1),
                sharp = sharp,
                sharpDownscale = LOCK_WALLPAPER_DOWNSCALE,
                body = body,
            )
        }
    }
    val glassStyle = GlassStyle(
        tintAlpha = launcherSettings.glassTint,
        edge = launcherSettings.glassEdge,
        mode = activeGlassMode,
        refraction = launcherSettings.glassRefraction,
        fallback = Color.White.copy(alpha = 0.14f),
        blurStrength = launcherSettings.glassBlurStrength,
    )

    val visible by remember(state) { derivedStateOf { state.visible } }
    val backdropOn by remember(state) { derivedStateOf { state.backdropAlpha > 0f } }

    // An app opened from a notification / shortcut (or the screen turned off): the sheet is simply gone.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) state.dismiss() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (handleBack) BackHandler(enabled = visible) { if (state.editing) state.editing = false else state.close() }

    // Wallpaper that stays behind the sheet while it is put away; Home's icons only appear (spring) once it is gone.
    if (backdropOn) NotificationCenterBackdrop(state, wallpaper)
    if (visible) {
        val torch = rememberTorch(context)
        NotificationCenterSheet(
            state = state,
            wallpaper = wallpaper,
            musicMotion = musicOn,
            glassSource = glassSource,
            glassStyle = glassStyle,
            seeThrough = ncPrefs.seeThroughPull,
            closeKeepsWallpaper = ncPrefs.closeKeepsWallpaper,
            overlayMode = overlayMode,
            torchOn = torch.on,
            onTorch = torch.toggle,
            onCamera = { openCamera(context); state.dismiss() },
            onOpenApp = { packages -> openShortcutApp(context, packages) },
            onClose = { state.close() },
        )
    }
}

/** Full-screen wallpaper of the Notification Center, drawn BEHIND the sheet while it closes (see [NotificationCenterState.backdropAlpha]). */
@Composable
private fun NotificationCenterBackdrop(state: NotificationCenterState, wallpaper: ImageBitmap?) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.backdropAlpha }) {
        if (wallpaper != null) {
            Image(
                wallpaper, null, Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
            )
        } else {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f),
                ),
            ),
        )
    }
}

/** Faint outline of the swipe zone, only while the user is adjusting it in Settings. Never takes touches. */
@Composable
fun NotificationCenterGuide(topDp: Float, heightDp: Float) {
    Box(
        Modifier.fillMaxWidth().padding(top = topDp.dp).height(heightDp.dp).padding(horizontal = 10.dp)
            .background(Color.Red.copy(alpha = 0.08f), iosCorner(18.dp))
            .border(1.5.dp, Color.Red.copy(alpha = 0.7f), iosCorner(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text("Area geser Notification Center", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}

// ------------------------------------------------------------------------------------------ sheet

private const val NC_REF_WIDTH_DP = 390f
private const val NC_DIM_AHEAD = 0.30f
private const val NC_REF_HEIGHT_DP = 844f
private const val NC_MIN_SCALE = 0.72f
private const val NC_MAX_SCALE = 1.35f
/** Same free space at the top as the lock screen keeps for the Dynamic Island overlay. */
private const val NC_TOP_SAFE_DP = 54f

/** The part of the screen the sheet has reached: from the top down to [bottomPx], bottom corners rounded by [radiusPx]. */
private fun revealedAreaShape(bottomPx: Float, radiusPx: Float): androidx.compose.ui.graphics.Shape = object : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: Density,
    ): androidx.compose.ui.graphics.Outline {
        val b = bottomPx.coerceIn(0f, size.height)
        val r = radiusPx.coerceIn(0f, minOf(size.width, b) / 2f)
        return androidx.compose.ui.graphics.Outline.Rounded(
            androidx.compose.ui.geometry.RoundRect(
                left = 0f, top = 0f, right = size.width, bottom = b,
                topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
            ),
        )
    }
}

@Composable
private fun NotificationCenterSheet(
    state: NotificationCenterState,
    wallpaper: ImageBitmap?,
    musicMotion: Boolean,
    glassSource: GlassSource?,
    glassStyle: GlassStyle,
    seeThrough: Boolean,
    closeKeepsWallpaper: Boolean,
    overlayMode: Boolean,
    torchOn: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onOpenApp: (List<String>) -> Boolean,
    onClose: () -> Unit,
) {
    val base = LocalDensity.current
    // See-through while pulling: nothing of the lock wallpaper is drawn (Home shows through the whole sheet, only the
    // content - notifications, widgets, controls - slides down). The wallpaper fades in only once the sheet has
    // arrived at the bottom, and fades out fast as soon as the finger takes it back up.
    val arrived by remember(state) { derivedStateOf { state.fraction >= 0.995f } }
    // Once the sheet has fully arrived its wallpaper STAYS while it is put away again (it slides up with the sheet,
    // like a curtain) instead of going see-through the moment the finger moves up. A new pull starts see-through again,
    // because the sheet leaves the composition when it is gone.
    val latched = remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { state.fraction >= 0.995f }.first { it }
        latched.value = true
    }
    // When the closing backdrop is on (over Home), the Notification Center wallpaper is already drawn BEHIND the sheet, so
    // the sheet drops its own wallpaper the moment it starts to close: only the content slides up, over that backdrop.
    // (Over other apps there is no backdrop, so the sheet keeps its wallpaper as a curtain, as before.)
    val backdropBehind = state.backdropEnabled
    val wallpaperOn = if (closeKeepsWallpaper && !backdropBehind) latched.value else arrived
    val revealTarget = if (!seeThrough || wallpaperOn) 1f else 0f
    val reveal = animateFloatAsState(
        targetValue = revealTarget,
        animationSpec = when {
            revealTarget > 0.5f -> tween(durationMillis = 280)
            // Identical picture right behind: switch it off at once, no edge of the sheet's wallpaper left to see.
            backdropBehind -> snap()
            else -> tween(durationMillis = 110)
        },
        label = "ncWallpaperReveal",
    )
    // The glass elements (flashlight / camera discs, notification stack, widgets) are REAL glass from the first pixel of
    // the pull, following the glass settings of Hoisly (Frosted / Liquid, tint, edge, refraction). They used to fall back
    // to a flat translucent tint while the sheet was see-through, which looked like plain transparency.
    val feedGuard = remember { NcFeedGuard() }
    DisposableEffect(state) { onDispose { state.editing = false } }
    // The close swipe is attached OUTSIDE the translated layer on purpose. Inside it, pointer positions are measured in the
    // sheet's own (moving) space: the sheet moves -> the finger seems to move -> the sheet moves again... With the 1.8x close
    // gain that loop overshoots (jump, wobble, snap back open). Out here positions are screen-stable, like the Home pull.
    // Takes every touch while visible, so nothing on Home underneath reacts.
    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { feedGuard.container = it }
            .notificationCenterClose(state, feedGuard),
    ) {
        val shot = NotificationCenterBridge.frozen.value
        if (overlayMode && shot != null && Build.VERSION.SDK_INT >= 33 && !arrived) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    shape = revealedAreaShape(state.fraction * size.height, NC_CORNER_DP.dp.toPx())
                    clip = true
                },
            ) {
                Image(shot, null, Modifier.fillMaxSize().ncEdgeLens(state), contentScale = ContentScale.FillBounds)
            }
        }
        // The area the sheet has already passed is COVERED by the wallpaper from the very first pixel of the pull: Home (icons,
        // widgets) must never show through it. The picture stays fixed on the screen and is only clipped by the sheet's
        // moving bottom edge, so the glass plate and the glass elements sample exactly what is shown. It is drawn UNDER the
        // plate, otherwise it would hide the plate's concave rim.
        if (wallpaper != null) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = reveal.value
                    val f = state.fraction
                    val radius = ((1f - f) * 6f).coerceIn(0f, 1f) * NC_CORNER_DP.dp.toPx()
                    shape = revealedAreaShape(f * size.height, radius)
                    clip = true
                },
            ) {
                val drift = androidx.compose.animation.core.rememberInfiniteTransition(label = "ncMusicMotion")
                val driftT by drift.animateFloat(
                    initialValue = 0f, targetValue = 1f,
                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(14_000, easing = androidx.compose.animation.core.LinearEasing),
                        androidx.compose.animation.core.RepeatMode.Reverse,
                    ),
                    label = "ncMusicDrift",
                )
                Image(
                    wallpaper, null,
                    Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f),
                        ),
                    ),
                )
            }
        }
        // Area the sheet has not reached yet: slightly dimmed. The passed area stays clear.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val f = state.fraction
                if (f <= 0f || f >= 0.995f) return@drawBehind
                val r = ((1f - f) * 6f).coerceIn(0f, 1f) * NC_CORNER_DP.dp.toPx()
                val passed = androidx.compose.ui.graphics.Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            0f, 0f, size.width, f * size.height,
                            bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                            bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                        ),
                    )
                }
                clipPath(passed, androidx.compose.ui.graphics.ClipOp.Difference) {
                    drawRect(Color.Black.copy(alpha = NC_DIM_AHEAD))
                    // Thin soft shadow along the curved bottom edge and its rounded corners, so the sheet has depth
                    // and reads as see-through glass instead of a flat cut. Only the outside half of each stroke is
                    // visible (the inside is clipped away), so the glass itself is never darkened.
                    val edgeFade = (f * 4f).coerceIn(0f, 1f)
                    val offsetY = 0.8.dp.toPx()
                    translate(0f, offsetY) {
                        listOf(
                            0.8.dp to 0.09f,
                            2.0.dp to 0.055f,
                            3.5.dp to 0.03f,
                            6.0.dp to 0.014f,
                        ).forEach { (reach, a) ->
                            drawPath(
                                passed,
                                Color.Black.copy(alpha = a * edgeFade),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = reach.toPx() * 2f,
                                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                                ),
                            )
                        }
                    }
                }
            },
        )
        // No solid background: the sheet itself is transparent, Home stays visible through it while pulling.
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val f = state.fraction
                    // The sheet hangs from the top edge and slides down; its bottom corners round while it is not fully open.
                    translationY = -(1f - f) * size.height
                    val radius = ((1f - f) * 6f).coerceIn(0f, 1f) * NC_CORNER_DP.dp.toPx()
                    shape = liftedSheetShape(radius)
                    clip = true
                },
        ) {
            val landscape = maxWidth > maxHeight
            // Landscape uses the same reference sizes turned on their side.
            val scale = if (landscape) {
                minOf(maxWidth.value / NC_REF_HEIGHT_DP, maxHeight.value / NC_REF_WIDTH_DP).coerceIn(NC_MIN_SCALE, NC_MAX_SCALE)
            } else {
                minOf(maxWidth.value / NC_REF_WIDTH_DP, maxHeight.value / NC_REF_HEIGHT_DP).coerceIn(NC_MIN_SCALE, NC_MAX_SCALE)
            }
            val scaled = Density(base.density * scale, fontScale = 1f) // font HP tidak mengubah susunan
            CompositionLocalProvider(
                LocalDensity provides scaled,
                LocalGlassSource provides if (wallpaperOn) glassSource else null,
                // HOISLY-CLOCK-STICKY-GLASS: the clock digits keep their Hoisly glass even before the wallpaper has "arrived".
                LocalClockGlassSource provides glassSource,
                LocalGlassStyle provides if (wallpaperOn) glassStyle else glassStyle.copy(fallback = Color.Black.copy(alpha = .28f)),
            ) {
                CompositionLocalProvider(LocalNcColors provides true) {
                    NotificationCenterContent(state, wallpaper, musicMotion, reveal, overlayMode, landscape, torchOn, onTorch, onCamera, onOpenApp, onClose, feedGuard)
                }
            }
        }
    }
}

/** A copy of the lock screen's content (see LockScreenRoot), minus PIN, unlock, AOD and the unlock animation. */
@Composable
private fun NotificationCenterContent(
    state: NotificationCenterState,
    wallpaper: ImageBitmap?,
    musicOn: Boolean,
    reveal: State<Float>,
    overlayMode: Boolean,
    landscape: Boolean,
    torchOn: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onOpenApp: (List<String>) -> Boolean,
    onClose: () -> Unit,
    feedGuard: NcFeedGuard,
) {
    val context = LocalContext.current
    val statusBarPx = remember {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        if (id > 0) context.resources.getDimensionPixelSize(id) else 0
    }
    val statusBarTop = with(LocalDensity.current) { statusBarPx.toDp() }
    val islandClearance = (NC_TOP_SAFE_DP.dp - statusBarTop).coerceAtLeast(0.dp)
    // The Notification Center has its own look settings (separate from the Lock Screen): lay them over the lock prefs.
    val lockPrefs by LockScreenPreferences.state.collectAsState()
    val ncStoredLook by NotificationCenterPreferences.state.collectAsState()
    val ncLook = remember(lockPrefs, ncStoredLook) { ncStoredLook.mirror(lockPrefs) }
    // The Notification Center's OWN look (clock style / font / colour / weight / stretch / depth, date, widgets, ...) laid over the
    // lock prefs. It used to read the lock screen's values directly, so none of the Notification Center settings had any effect.
    val prefs = remember(lockPrefs, ncLook) { ncLook.applyTo(lockPrefs) }
    val mediaList by MediaRepo.items.collectAsState()
    // Every app notification is gathered here (and on the lock screen). Music notifications never reach this list:
    // NotifListener turns them into players. Time Sensitive first, the rest keep their order.
    val allNotifications by NotifListener.items.collectAsState()
    val notifications = remember(allNotifications) {
        allNotifications.sortedBy { ncSectionOf(it).ordinal } // Time Sensitive first, then grouped by category
    }
    var clockBounds by remember { mutableStateOf(Rect.Zero) }
    // ---- edit mode, the same overlay and tiles as the Lock Screen
    val editMode = state.editing
    var panel by remember { mutableStateOf<String?>(null) }
    // The widget slot opens its picture gallery first; "Warna" there switches to the colour panel.
    var widgetColorsOpen by remember { mutableStateOf(false) }
    LaunchedEffect(panel) { widgetColorsOpen = false }
    var depthTileOpen by remember { mutableStateOf(false) }
    var dateBounds by remember { mutableStateOf(Rect.Zero) }
    var widgetsBounds by remember { mutableStateOf(Rect.Zero) }
    var shortcutsBounds by remember { mutableStateOf(Rect.Zero) }
    var liveStretch by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var liveWeight by remember { mutableStateOf<Float?>(null) }
    var resizeStartSize by remember { mutableStateOf(0f to 0f) }
    val clockInfo = remember { NcClockInfo() }
    val depthError by NotificationCenterSubject.failure.collectAsState()
    LaunchedEffect(ncLook.clockStretchX, ncLook.clockStretchY) { liveStretch = null }
    LaunchedEffect(ncLook.clockWeight) { liveWeight = null }
    LaunchedEffect(editMode) { if (!editMode) { panel = null; depthTileOpen = false } }
    // Depth effect: the Notification Center's own PNG (picked by hand), see NotificationCenterSubject.
    val subjectLayer by rememberNotificationCenterSubject(ownWallpaper = ncLook.wallpaperVersion > 0L)
    val battery = rememberBattery(context)
    // Hoisly 2 has no notifications (and Hoisly 3 is a lock-screen-only look): the Notification Center always keeps the Hoisly 1 look.
    val preset = LockPreset.from(prefs.preset).let { if (it == LockPreset.HOISLY_2 || it == LockPreset.HOISLY_3) LockPreset.IOS_GLASS else it }
    val weather = rememberLockWeather()
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var expanded by remember { mutableStateOf(false) }
    // Hoisted so the close swipe can tell whether the notification list still has something to scroll.
    val feedDeck = remember { DeckScroll() }
    SideEffect { feedGuard.deck = feedDeck }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val spreadT = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(expanded) {
        spreadT.animateTo(if (expanded) 1f else 0f, spring(dampingRatio = 1f, stiffness = 210f, visibilityThreshold = 0.0005f))
    }
    // The old side-sliding notification feed is gone: notifications use the same stacked deck as the lock screen.
    val feedValue: () -> Float = { 0f }
    var dragP by remember { mutableFloatStateOf(-1f) }
    val spreadValue: () -> Float = { if (dragP >= 0f) dragP else spreadT.value }
    val spreadRangePx = with(LocalDensity.current) { 300.dp.toPx() }
    val canSpread = !landscape && !editMode && prefs.showNotifications && notifications.isNotEmpty()
    SideEffect { feedGuard.canSpread = canSpread }
    fun spreadDrag(deltaY: Float) {
        if (!canSpread) return
        val from = if (dragP >= 0f) dragP else spreadT.value
        dragP = (from - deltaY / spreadRangePx).coerceIn(0f, 1f)
    }
    fun spreadRelease(velocityY: Float) {
        if (dragP < 0f) return
        val p = dragP
        val open = if (abs(velocityY) > 700f) velocityY < 0f else p > 0.45f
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
    val topInsetPx = statusBarTop
    val feedGrowPx = with(LocalDensity.current) { (feedTopPx - topInsetPx.toPx() - 4.dp.toPx()).coerceAtLeast(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            // Hours and minutes only: wake once a minute, on the minute (a per-second tick recomposed the whole sheet for nothing).
            val now = LocalDateTime.now()
            currentTime = now
            delay((60_000L - (now.second * 1_000L + now.nano / 1_000_000L)).coerceIn(500L, 60_000L))
        }
    }
    LaunchedEffect(notifications.size) { if (notifications.isEmpty()) expanded = false }
    LaunchedEffect(Unit) { WidgetColors.load(context) }

    val clock = remember(currentTime.hour, currentTime.minute, prefs.is24Hour) { clockParts(currentTime.hour, currentTime.minute, is24Hour = true) }
    val smithDate = rememberSmithDate()
    val dateText = remember(currentTime.toLocalDate(), prefs.datePattern, smithDate, currentTime.hour, currentTime.minute) {
        if (smithDate.enabled) smithDateText(smithDate, System.currentTimeMillis()) else {
            val locale = Locale.getDefault()
            SimpleDateFormat(prefs.datePattern, locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
        }
    }
    val presetDate = remember(currentTime.toLocalDate()) { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date()) }
    val dayName = remember(currentTime.toLocalDate()) {
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    val media = mediaList.firstOrNull { it.playing } ?: mediaList.firstOrNull()
    // While a song plays the Notification Center stays plain: no player card, no notifications, no device-info widget and no
    // Spotify / TikTok shortcuts (only the date and the clock). The Lock Screen is not affected.
    val playingNow = mediaList.any { it.playing }
    // The depth-effect PNG only shows while the sheet is completely open (it must not follow the pull).
    val subjectAlpha by remember(state) { derivedStateOf { if (state.fraction >= 0.995f) 1f else 0f } }

    // The clock copies the exact spot / size of the lock screen's clock only while the Notification Center clock is set up the same
    // way. Once it is customised here (size, thickness, font, position), it uses its own numbers.
    val sameClockAsLock = ncLook.clockStretchX == lockPrefs.clockStretchX && ncLook.clockStretchY == lockPrefs.clockStretchY &&
        ncLook.clockOffsetY == lockPrefs.clockOffsetY && ncLook.clockWeight == lockPrefs.clockWeight &&
        ncLook.clockFont == lockPrefs.clockFont && ncLook.clockStyle == lockPrefs.clockStyle
    val lockClock = remember(state.fraction >= 0.995f, sameClockAsLock) { if (sameClockAsLock) LockClockGeometry.load(context) else null }
    var clockFix by remember { mutableFloatStateOf(0f) }
    val fixDensity = LocalDensity.current
    // Warna pilihan sendiri menang; yang bawaan (putih) jadi hitam, sama seperti Lock Screen.
    val ncClockColor = lockInk(LOCK_CLOCK_COLOR_ID) ?: lockClockTint(prefs.clockTint)
        .let { if (com.hoisly.launcher.ui.icon.LockInk.dark && it == Color.White) Color.Black else it }
    val ncClockSolid = if (ncClockColor == Color.Black) Color.Black else Color.Unspecified
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(canSpread) {
            if (!canSpread) return@pointerInput
            var spreading = false
            var lastDelta = 0f
            detectVerticalDragGestures(
                onDragStart = { start -> spreading = start.y < size.height - NC_BOTTOM_ZONE_DP.dp.toPx(); lastDelta = 0f },
                onDragEnd = { if (spreading) spreadRelease(lastDelta * 60f) },
                onDragCancel = { if (spreading) spreadRelease(0f) },
                onVerticalDrag = { _, delta -> if (spreading) { lastDelta = delta; spreadDrag(delta) } },
            )
        },
    ) {
        val screenHeight = maxHeight
        val ncMaxWidth = maxWidth
        // The wallpaper and its dark gradient are drawn by NotificationCenterSheet, under the glass plate (see there).
        // The header (lock icon, date, clock / preset) and the lower part (feed + controls) are written once and placed
        // either one above the other (portrait) or side by side (landscape).
        val clockModifier = Modifier.onGloballyPositioned { c ->
            if (state.fraction >= 0.995f) {
                val r = c.boundsInRoot()
                if (r != clockBounds) clockBounds = r
                // Move the header until the clock sits exactly where the Lock Screen has it.
                if (!landscape && lockClock != null && spreadValue() < 0.001f && abs(lockClock.top - r.top) > 1f) clockFix += lockClock.top - r.top
            }
        }
        // While the notifications spread, the date and the clock slide up and fade. This is applied to those parts only, never to the
        // whole header: the depth subject is drawn by the (still) box around the clock, so the digits slide up BEHIND the subject
        // instead of leaving the depth, exactly like on the lock screen.
        val spreadFx: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
            val sv = maxOf(spreadValue(), feedValue())
            // Sama dengan jam: tidak naik duluan, memudar bersamaan di ujung geseran.
            alpha = ((1f - sv) / 0.15f).coerceIn(0f, 1f)
        }
        val clockFx: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
            val sv = maxOf(spreadValue(), feedValue()).coerceIn(0f, 1f)
            // Hanya tinggi yang menyusut (jarak pinggir tetap), saat kartu teratas mendekati angka.
            val h = clockInfo.size.second
            val minH = minOf(h, clockInfo.size.first * 0.35f)
            val near = !landscape && h > 0f && feedTopPx > 0f && feedDeck.topY > 0f && clockBounds.height > 0f
            val room = if (near) feedTopPx + feedDeck.topY - (feedGrowPx * sv).toInt() - clockBounds.top - 8.dp.toPx() else h
            val squeeze = if (near) room.coerceIn(minH, h) / h else 1f
            val fade = if (near && room < minH) 1f - (minH - room) / (minH * 0.5f) else 1f
            alpha = fade.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0.5f, 0f)
            scaleY = squeeze
        }
        val header: @Composable () -> Unit = {
          Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            val ncCompact = prefs.clockCompact && prefs.showDate && prefs.clockStyle != "minimal"
            Spacer(Modifier.height(if (!landscape && prefs.clockGapDp >= 0f) prefs.clockGapDp.dp else ((if (landscape) 0.dp else statusBarTop) + (if (landscape) 4.dp else 5.dp) + islandClearance + prefs.clockOffsetY.dp + with(fixDensity) { clockFix.toDp() }).coerceAtLeast(0.dp)))
            if (preset == LockPreset.IOS_GLASS || prefs.clockStyle != "preset") {
                if (prefs.showDate) {
                    Box(Modifier.graphicsLayer(spreadFx).onGloballyPositioned { dateBounds = it.boundsInRoot() }) {
                        LockDate(
                            if (ncCompact) "$dateText  ${clock.text}" else dateText, fontRes = R.font.ios_bold_tann,
                            colorId = LOCK_DATE_COLOR_ID,
                            lockColor = !(smithDate.enabled && smithDate.color != 0L),
                            defaultColor = if (smithDate.enabled) (if (smithDate.color != 0L) smithColor(smithDate.color) else Color.White).copy(alpha = smithDate.alpha) else Color.White.copy(alpha = 0.74f),
                            fontWeight = if (smithDate.enabled) (if (smithDate.bold) FontWeight.Bold else FontWeight.Normal) else null,
                            fontSize = if (smithDate.enabled) smithDate.size.sp else 20.sp,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                if (ncCompact) {
                    // Jam sudah sejajar dengan date.
                } else if (prefs.clockStyle == "minimal") {
                    GlassClock(
                        clock.text,
                        prefs.clockBrightness,
                        Modifier.fillMaxWidth().height(if (landscape) 96.dp else 124.dp).padding(vertical = 8.dp).graphicsLayer(clockFx).then(clockModifier),
                        fontRes = ncFontRes(prefs.clockFont, R.font.hoisly_lock_clock),
                        tint = ncClockColor,
                        weight = prefs.clockWeight,
                        silver = lockPrefs.clockLook == "silver",
                        solid = ncClockSolid,
                    )
                } else {
                    // Same size, thickness and colour as the lock screen (edit mode there changes both).
                    val ncFontId = ncFontRes(prefs.clockFont, R.font.hoisly_lock_clock)
                    val ncWeight = liveWeight ?: prefs.clockWeight
                    val ncStretch = liveStretch ?: (prefs.clockStretchX to prefs.clockStretchY)
                    val ncInk = rememberClockInk(clock.text, ncFontId, ncWeight)
                    val ncDensity = LocalDensity.current
                    val realScreen = rememberRealScreenPx()
                    val ncBaseW = if (landscape) with(ncDensity) { ncMaxWidth.toPx() } * 0.9f
                    else realScreen.first * maxOf(DEFAULT_CLOCK_WIDTH_FRACTION, 0.96f)
                    val ncBaseH = if (landscape) with(ncDensity) { 150.dp.toPx() }
                    else realScreen.second * DEFAULT_CLOCK_HEIGHT_FRACTION * 1.12f
                    val ncSize = lockClock?.takeIf { !landscape && liveStretch == null && liveWeight == null }
                        ?.let { it.width to minOf(it.height, realScreen.second * MAX_CLOCK_SCREEN_HEIGHT) }
                        ?: if (isVariableClockFont(ncFontId) && !landscape) SfVar.boxSize(realScreen.first, realScreen.second * MAX_CLOCK_SCREEN_HEIGHT, ncStretch.second)
                        else LockClockLayout.size(
                            ncBaseW, ncBaseH, ncInk.first, ncInk.second,
                            ncStretch.first, ncStretch.second,
                            realScreen.first, realScreen.second * MAX_CLOCK_SCREEN_HEIGHT,
                        )
                    SideEffect {
                        clockInfo.fit = LockClockLayout.fit(ncBaseW, ncBaseH, ncInk.first, ncInk.second)
                        clockInfo.size = ncSize
                        clockInfo.variable = isVariableClockFont(ncFontId) && !landscape
                        clockInfo.max = realScreen.first to realScreen.second * MAX_CLOCK_SCREEN_HEIGHT
                    }
                    // The subject box itself never moves or fades; only the clock inside it does. It stays visible while the notifications
                    // spread (no "&& spread < 0.01" any more), so the clock keeps passing behind the subject the whole way.
                    Box(Modifier.subjectInFront(if (ncLook.clockDepth && !musicOn) subjectLayer else null, liftPx = { 0f }, visible = { subjectAlpha > 0f })) {
                    Box(Modifier.fillMaxWidth().height(with(ncDensity) { maxOf(ncBaseH, ncSize.second).toDp() }).graphicsLayer(clockFx), contentAlignment = Alignment.TopCenter) {
                        GlassClock(
                            clock.text, prefs.clockBrightness,
                            Modifier.size(with(ncDensity) { ncSize.first.toDp() }, with(ncDensity) { ncSize.second.toDp() })
                                .then(clockModifier),
                            fontRes = ncFontId,
                            tint = ncClockColor,
                            weight = ncWeight,
                            stretch = true,
                            // Saat ditarik: render ringan biar tidak patah-patah (sama seperti lockscreen).
                            lite = liveStretch != null || liveWeight != null,
                            silver = prefs.clockLook == "silver",
                            solid = ncClockSolid,
                            klck = true,
                        )
                    }
                    }
                }
                Spacer(Modifier.height(if (landscape) 4.dp else 8.dp))
            } else {
                Column(Modifier.fillMaxWidth().graphicsLayer(spreadFx), horizontalAlignment = Alignment.CenterHorizontally) {
                    PresetHeader(preset, presetDate, onClose, prefs)
                    Spacer(Modifier.height(6.dp))
                    PresetBody(
                        preset,
                        PresetData(clock, battery.first, battery.second, weather, dayName, remember { deviceTypeName(context) }),
                        prefs,
                    )
                }
            }
          }
        }
        val lower: @Composable (Modifier) -> Unit = { feedModifier ->
            Box(feedModifier) {
                LockFeed(
                    // No music card in the notification feed, playing or not.
                    media = null,
                    notifications = if (prefs.showNotifications) notifications else emptyList(),
                    // Plain until the user swipes up: the stack only appears once the finger starts spreading it.
                    plainUntilSpread = true,
                    sectionLabelOf = {
                        when (ncSectionOf(it)) {
                            NcSection.TIME -> "Time Sensitive"
                            NcSection.MESSAGES -> "Messages"
                            NcSection.MAIL -> "Mail"
                            else -> null
                        }
                    },
                    dividerBetween = { prev, cur ->
                        val sec = ncSectionOf(cur)
                        val prevSec = prev?.let { ncSectionOf(it) }
                        when {
                            sec == prevSec -> null
                            sec == NcSection.TIME -> FeedHeader("Time Sensitive") { ncSectionOf(it) == NcSection.TIME }
                            prevSec == NcSection.TIME -> FeedHeader("Notification Center") { ncSectionOf(it) != NcSection.TIME }
                            else -> FeedHeader(
                                when (sec) {
                                    NcSection.MESSAGES -> "Messages"
                                    NcSection.MAIL -> "Mail"
                                    NcSection.SOCIAL -> "Social"
                                    NcSection.PROMO -> "Promotions"
                                    NcSection.UPDATES -> "Updates"
                                    else -> "Other"
                                },
                            ) { ncSectionOf(it) == sec }
                        }
                    },
                    expanded = expanded,
                    notificationStyle = prefs.notificationStyle,
                    onExpandedChange = { expanded = it },
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp)
                        .graphicsLayer { alpha = (1f - feedValue() * 1.6f).coerceIn(0f, 1f) * (spreadValue() / 0.08f).coerceIn(0f, 1f) }
                        .onGloballyPositioned { c ->
                            feedGuard.feed = c
                            if (state.fraction >= 0.995f && spreadValue() < 0.001f) {
                                val y = c.boundsInRoot().top
                                if (y != feedTopPx) feedTopPx = y
                            }
                        }
                        .layout { measurable, constraints ->
                            val extra = if (landscape) 0 else (feedGrowPx * spreadValue()).toInt()
                            val h = constraints.maxHeight + extra
                            val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(placeable.width, constraints.maxHeight) { placeable.place(0, -extra) }
                        },
                    deck = feedDeck,
                    spreadProvider = if (canSpread) spreadValue else null,
                    onSpreadDrag = { spreadDrag(it) },
                    onSpreadRelease = { spreadRelease(it) },
                    large = true,
                    topReserve = 46,
                )

                if (prefs.showNotifications && notifications.isNotEmpty()) Row(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp).height(40.dp)
                        .graphicsLayer {
                            alpha = ((spreadValue() - 0.5f) / 0.35f).coerceIn(0f, 1f)
                            // Judul menempel di atas kartu pertama, jadi tidak ada celah kosong.
                            translationY = -feedGrowPx * spreadValue() + 6.dp.toPx() + (feedDeck.topY - 52.dp.toPx()).coerceAtLeast(0f)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Notification Center", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Box(
                        Modifier.size(36.dp).wallpaperGlass(CircleShape, tint = LockCapsuleTint, border = LockCapsuleBorder)
                            .clickable(enabled = spreadValue() > 0.9f) { NotifListener.instance?.dismissAll() },
                        contentAlignment = Alignment.Center,
                    ) { Text("✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (preset == LockPreset.IOS_GLASS) {
                LockBottomControls(
                    notificationCount = notifications.size,
                    torchOn = torchOn,
                    batteryLevel = battery.first,
                    charging = battery.second,
                    onTorch = onTorch,
                    onCamera = onCamera,
                    onNotifications = { if (notifications.isNotEmpty()) expanded = !expanded },
                    onOpenApp = { packages -> if (onOpenApp(packages)) onClose() },
                    shortcutApp1 = prefs.shortcutApp1,
                    shortcutApp2 = prefs.shortcutApp2,
                    showBattery = prefs.showWidgets && !playingNow,
                    showShortcuts = !playingNow,
                    widgetKind = prefs.lockWidgetKind,
                    editing = editMode,
                    onHomeBarDoubleTap = { if (state.fraction >= 0.995f) state.editing = true },
                    onWidgetsBounds = { widgetsBounds = it },
                    onShortcutsBounds = { shortcutsBounds = it },
                )
            } else {
                PresetBottomControls(
                    preset = preset,
                    notificationCount = notifications.size,
                    owner = prefs.ownerName.ifBlank { remember { deviceTypeName(context) } },
                    torchOn = torchOn,
                    onTorch = onTorch,
                    onCamera = onCamera,
                    onNotifications = { if (notifications.isNotEmpty()) expanded = !expanded },
                )
            }
        }
        // Over another app the window may get no system-bar insets: keep the controls off the gesture bar.
        val overlayBottom = if (overlayMode) 14.dp else 0.dp
        if (landscape) {
            Row(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(bottom = overlayBottom),
            ) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState(), flingBehavior = rememberIosFling()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { header() }
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(islandClearance + 6.dp))
                    lower(Modifier.weight(1f))
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Horizontal + androidx.compose.foundation.layout.WindowInsetsSides.Bottom,
                    ),
                ).padding(bottom = overlayBottom),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                header()
                lower(Modifier.weight(1f))
            }
        }
        if (editMode) {
            fun changeWallpaper(pickNew: Boolean) {
                WallpaperPickActivity.start(context, WallpaperPickActivity.TARGET_NC, pickNew)
                if (pickNew) { state.editing = false; onClose() }
            }
            LockEditOverlay(
                dateBounds = dateBounds,
                clockBounds = clockBounds,
                widgetsBounds = widgetsBounds,
                shortcutsBounds = shortcutsBounds,
                topInset = maxOf(statusBarTop, NC_TOP_SAFE_DP.dp) + 4.dp,
                onClockTap = { depthTileOpen = false; panel = LOCK_CLOCK_COLOR_ID },
                onClockHold = { panel = null; NotificationCenterSubject.failure.value = ""; depthTileOpen = true },
                onDateTap = { depthTileOpen = false; panel = LOCK_DATE_COLOR_ID },
                onWidgetsTap = { depthTileOpen = false; panel = LOCK_WIDGET_COLOR_ID },
                onShortcutsTap = { depthTileOpen = false; panel = LOCK_SHORTCUT_COLOR_ID },
                depthTile = if (depthTileOpen) ({
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        val density = LocalDensity.current
                        LockDepthTile(
                            enabled = ncLook.clockDepth,
                            busy = ncLook.clockDepth && subjectLayer == null,
                            failed = depthError.isNotEmpty(), error = depthError,
                            onToggle = {
                                NotificationCenterSubject.failure.value = ""
                                NotificationCenterSubject.failedKey = ""
                                NotificationCenterPreferences.update(context) { it.copy(clockDepth = !it.clockDepth) }
                            },
                            modifier = Modifier.padding(top = with(density) { clockBounds.bottom.toDp() } + 14.dp),
                        )
                    }
                }) else null,
                onResizeStart = { resizeStartSize = clockInfo.size },
                onResize = { dx, dy ->
                    liveStretch = if (clockInfo.variable) {
                        1f to SfVar.stretchFor(clockInfo.max.first, clockInfo.max.second, resizeStartSize.second + dy)
                    } else LockClockLayout.stretchAfterDrag(
                        clockInfo.fit.first, clockInfo.fit.second, resizeStartSize.first, resizeStartSize.second,
                        dx, dy, clockInfo.max.first, clockInfo.max.second,
                    )
                },
                onResizeEnd = {
                    val st = liveStretch
                    if (st != null) LockScreenPreferences.update(context) { it.copy(clockStretchX = st.first, clockStretchY = st.second) }
                },
                onDone = { state.editing = false },
                onWallpaper = { changeWallpaper(it) },
            )
            val target = panel
            if (target == LOCK_CLOCK_COLOR_ID) {
                // Same "Font & Color" sheet as the lock screen (it edits the Notification Center's own colour + look).
                val ncClockColorId = ncColorId(LOCK_CLOCK_COLOR_ID)
                LockClockFontColorPanel(
                    font = "original",
                    onFont = { f -> LockScreenPreferences.update(context) { it.copy(clockFont = f) } },
                    weight = liveWeight ?: ncLook.clockWeight,
                    onWeightChange = { liveWeight = it },
                    onWeightDone = {
                        val w = liveWeight
                        if (w != null) LockScreenPreferences.update(context) { it.copy(clockWeight = w) }
                    },
                    look = ncLook.clockLook,
                    onLook = { l -> LockScreenPreferences.update(context) { it.copy(clockLook = l) } },
                    gap = 0f,
                    onGapChange = {},
                    onGapDone = {},
                    onReset = {
                        liveStretch = null
                        liveWeight = null
                        WidgetColors.set(ncClockColorId, true, null)
                        WidgetColors.save(context, ncClockColorId)
                        LockScreenPreferences.update(context) { it.copy(clockWeight = 0f, clockStretchX = 1f, clockStretchY = 1f) }
                    },
                    onClose = { WidgetColors.save(context, ncClockColorId); panel = null },
                    colorId = ncClockColorId,
                    showGap = false,
                )
            } else if (target != null) {
                WidgetColorPanel(
                    forId = ncColorId(target),
                    onClose = { panel = null },
                    inline = true,
                    extra = when (target) {
                        LOCK_CLOCK_COLOR_ID -> ({ ink ->
                            LockClockPanelExtras(
                                ink = ink,
                                look = ncLook.clockLook,
                                onLook = { l -> LockScreenPreferences.update(context) { it.copy(clockLook = l) } },
                                weight = liveWeight ?: ncLook.clockWeight,
                                onWeightChange = { liveWeight = it },
                                onWeightDone = {
                                    val w = liveWeight
                                    if (w != null) LockScreenPreferences.update(context) { it.copy(clockWeight = w) }
                                },
                                onReset = {
                                    liveStretch = null
                                    liveWeight = null
                                    val id = ncColorId(LOCK_CLOCK_COLOR_ID)
                                    WidgetColors.set(id, true, null)
                                    WidgetColors.save(context, id)
                                    LockScreenPreferences.update(context) { it.copy(clockWeight = 0f, clockStretchX = 1f, clockStretchY = 1f) }
                                },
                            )
                        })
                        else -> null
                    },
                )
            }
        }
    }
}

/** Numbers of the drawn clock that the resize handle needs. */
private class NcClockInfo {
    var variable = false
    var fit = 0f to 0f
    var size = 0f to 0f
    var max = 0f to 0f
}

private fun ncFontRes(id: String, fallback: Int): Int = when (id) {
    "custom" -> if (fallback == R.font.hoisly_lock_date) fallback else CustomClockFont.res
    "sf" -> R.font.lock_sf_ui
    "rothe" -> R.font.lock_rothefight
    "disclaimer" -> R.font.lock_disclaimer
    "hy" -> R.font.lock_hywenhei
    "antonio" -> if (fallback == R.font.hoisly_lock_date) R.font.lock_sf_ui else R.font.lock_antonio
    "bebas" -> if (fallback == R.font.hoisly_lock_date) R.font.lock_sf_ui else R.font.lock_bebas
    else -> fallback
}

// ------------------------------------------------------------------------------------------ actions

private class TorchControl(val on: Boolean, val toggle: () -> Unit)

/** Flashlight state + toggle for the sheet's flashlight button. Stays as it is when the sheet is put away. */
@Composable
private fun rememberTorch(context: Context): TorchControl {
    var on by remember { mutableStateOf(false) }
    val manager = remember { context.getSystemService(CameraManager::class.java) }
    val torchId = remember {
        runCatching {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    DisposableEffect(manager) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == torchId || torchId == null) on = enabled
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == torchId) on = false
            }
        }
        runCatching { manager.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { manager.unregisterTorchCallback(callback) } }
    }
    return TorchControl(on) {
        val id = torchId
        if (id == null) android.widget.Toast.makeText(context, "HP ini tidak punya senter", android.widget.Toast.LENGTH_SHORT).show()
        else runCatching { manager.setTorchMode(id, !on) }
            .onFailure { android.widget.Toast.makeText(context, "Senter sedang dipakai", android.widget.Toast.LENGTH_SHORT).show() }
    }
}

private fun openCamera(context: Context) {
    val attempts = listOf(
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(MediaStore.ACTION_IMAGE_CAPTURE),
    )
    val started = attempts.any { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    if (!started) android.widget.Toast.makeText(context, "Aplikasi kamera tidak ditemukan", android.widget.Toast.LENGTH_SHORT).show()
}

/** The device is already unlocked, so a shortcut just opens the first installed app of [packages]. */
private fun openShortcutApp(context: Context, packages: List<String>): Boolean {
    if (packages.isEmpty()) return false
    val intent = packages.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it) }
    if (intent == null) {
        android.widget.Toast.makeText(context, "Aplikasi belum terpasang", android.widget.Toast.LENGTH_SHORT).show()
        return false
    }
    val pkg = intent.component?.packageName ?: return false
    return WallpaperPickActivity.openApp(context, pkg)
}


/** The song artwork already converted to a wallpaper, kept per track. */
private class MusicWallpaperCache { var key: String? = null; var bitmap: ImageBitmap? = null }

/** Centre-crops the song artwork to the screen's proportions at the size the glass shader expects (screen / [LOCK_WALLPAPER_DOWNSCALE]). */
private fun artToScreenWallpaper(context: Context, art: ImageBitmap): ImageBitmap {
    val dm = context.resources.displayMetrics
    val sw = minOf(dm.widthPixels, dm.heightPixels)
    val sh = maxOf(dm.widthPixels, dm.heightPixels)
    val tw = (sw / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
    val th = (sh / LOCK_WALLPAPER_DOWNSCALE).coerceAtLeast(1)
    val src = art.asAndroidBitmap()
    val target = sw.toFloat() / sh
    val aspect = src.width.toFloat() / src.height
    val cw: Int
    val ch: Int
    if (aspect > target) { ch = src.height; cw = (ch * target).toInt().coerceIn(1, src.width) }
    else { cw = src.width; ch = (cw / target).toInt().coerceIn(1, src.height) }
    val cropped = Bitmap.createBitmap(src, (src.width - cw) / 2, (src.height - ch) / 2, cw, ch)
    val scaled = Bitmap.createScaledBitmap(cropped, tw, th, true)
    val out = if (scaled.config == Bitmap.Config.ARGB_8888) scaled else scaled.copy(Bitmap.Config.ARGB_8888, false)
    return out.asImageBitmap()
}
