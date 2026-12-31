package com.hoisly.launcher.ui.home

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import com.akira.island.core.SwallowFx
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.LauncherViewModel
import com.hoisly.launcher.ui.theme.Motion
import kotlin.math.roundToInt


/**
 * Opening: the card grows out of the icon. Closing: it shrinks back after the app was left.
 * Cancelled: the opening was aborted (home swipe / back before the app started): the card retraces its path to the icon.
 */
enum class AppTransitionPhase { Opening, Closing, Cancelled }

/** An app opening out of its icon, or closing back into it. [bounds] is in window pixels. */
@Immutable
data class AppTransition(
    val id: Long,
    val phase: AppTransitionPhase,
    val bounds: Rect,
    val icon: ImageBitmap?,
    val color: Color,
    /** Closing only: degrees (clockwise) the closing surface starts turned by, e.g. 90 for an app that was in landscape. */
    val turnDeg: Float = 0f,
    /** The last picture of the real app (kept in memory): opening grows it out of the icon, closing shrinks it back. */
    val snapshot: ImageBitmap? = null,
    /** Nama aplikasi, ditulis di layar animasi Flagship. */
    val label: String = "",
    /** Tempat animasi tutup mendarat bila beda dari asal (ikon folder); `null` = kembali ke [bounds]. */
    val returnTo: Rect? = null,
)

/** The icon's main (most frequent) colour, normally its background: TikTok = black, not the cyan of the note. */
fun iconSurfaceColor(icon: ImageBitmap?): Color {
    if (icon == null) return Color.Black
    synchronized(surfaceColors) { surfaceColors[icon] }?.let { return it }
    return computeSurfaceColor(icon).also { synchronized(surfaceColors) { surfaceColors[icon] = it } }
}

private val surfaceColors = java.util.WeakHashMap<ImageBitmap, Color>()

private fun computeSurfaceColor(icon: ImageBitmap?): Color {
    val source = icon?.asAndroidBitmap() ?: return Color.Black
    return runCatching {
        val readable = if (source.config == android.graphics.Bitmap.Config.HARDWARE) {
            source.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        } else source
        val n = 48
        val small = android.graphics.Bitmap.createScaledBitmap(readable, n, n, false)
        val pixels = IntArray(n * n)
        small.getPixels(pixels, 0, n, 0, 0, n, n)
        Color(dominantArgb(pixels))
    }.getOrDefault(Color.Black)
}

/** Average of the largest colour group among the opaque pixels. */
internal fun dominantArgb(pixels: IntArray): Int {
    val groups = pixels.filter { (it ushr 24) > 200 }
        .groupBy { ((it shr 21) and 7 shl 6) or ((it shr 13) and 7 shl 3) or ((it shr 5) and 7) }
    val main = groups.values.maxByOrNull { it.size } ?: return 0xFF000000.toInt()
    fun average(shift: Int) = main.sumOf { (it shr shift) and 255 } / main.size
    return (255 shl 24) or (average(16) shl 16) or (average(8) shl 8) or average(0)
}

/**
 * Window-pixel bounds of the icon whose app is currently opening/closing through the surface, or `null`.
 * The tapped [HomeIcon] hides itself while its own icon is painted by the surface, so only one copy of the
 * icon exists at any frame (no double icon, no ghost left at the origin).
 */
val LocalLaunchSourceBounds = compositionLocalOf<State<Rect?>> { NoLaunchSource }
private val NoLaunchSource: State<Rect?> = mutableStateOf(null)

/**
 * HOISLY SIGNATURE — the single app open/close animation.
 *
 * Mirrors the reference recording: the tapped icon leaves its own spot on a curved path (quadratic Bezier,
 * vertical first, horizontal later), dips slightly, then swells into a softly tilted rounded card that
 * settles into the full screen. Position, size, corner radius and tilt are all driven by the one progress
 * value, so it is a single continuous motion that can be played backwards for closing.
 */
object SignatureMotion {
    /** Duration at the default speed setting (80 % = 1x). The speed setting only stretches or shrinks this, never the shape. */
    const val OPEN_MS = 600
    const val CLOSE_MS = 600
    /** Closing into the Dynamic Island: a little shorter, it travels in a straight line and accelerates into the island. */
    const val CLOSE_ISLAND_MS = 720
    /**
     * How long before the surface arrives (ms) the island is told to widen, so the widening is nearly at its widest
     * when the card lands in it (the widening itself takes about 440 ms and eases out).
     */
    const val ISLAND_PULSE_LEAD_MS = 360
    const val DEFAULT_SPEED_PERCENT = 80
    /** The setting is an animation SCALE: 80 % = 1x, 40 % = 0.5x (2x slower), 10 % = 0.125x (8x slower), 100 % = 1.25x. */
    const val SCALE_AT_1X_PERCENT = 50
    private const val MIN_SPEED_PERCENT = 5

    /** Slider 50 % (1x) sekarang secepat posisi 80 % yang lama; 0 % dan 100 % tetap. */
    fun effectivePercent(p: Int): Int = if (p <= 50) p * 80 / 50 else 80 + (p - 50) * 20 / 50

    fun speedScale(percent: Int): Float = effectivePercent(percent).coerceIn(MIN_SPEED_PERCENT, 100) / SCALE_AT_1X_PERCENT.toFloat()

    /** [baseMs] divided by the scale: 50% -> baseMs, 10% -> 5x longer (slow motion), 100% -> 0.5x. */
    fun durationMs(baseMs: Int, speedPercent: Int): Int =
        (baseMs / speedScale(speedPercent)).roundToInt().coerceAtLeast(1)
    /** Largest tilt of the card, in degrees, reached around the middle of the motion. */
    const val MAX_TILT_DEG = 5.5f
    /** How much the icon shrinks right after the tap before it swells (fraction of its size). */
    const val DIP = 0.14f
    /** Size lags position (exponent > 1), so the icon travels a little before the card swells. */
    const val SIZE_LAG = 1.3f

    /** Created once. Keeps moving until the very last frame (no long dead tail), so nothing "skips" at the end. */
    val openEasing: Easing = CubicBezierEasing(0.40f, 0f, 0.20f, 1f)
    val closeEasing: Easing = CubicBezierEasing(0.40f, 0f, 0.20f, 1f)
    /** Starts gently, speeds up as it is pulled in, lands softly: the "sucked in" feel. */
    val islandCloseEasing: Easing = CubicBezierEasing(0.50f, 0f, 0.18f, 1f)
}

@Composable
fun AppTransitionOverlay(vm: LauncherViewModel, progress: Animatable<Float, AnimationVector1D>) {
    val current by vm.appTransition.collectAsStateWithLifecycle()
    val transition = current
    val outgoing by vm.appTransitionOut.collectAsStateWithLifecycle()
    // Surface of an app cancelled by tapping another icon: shrinks away while the new one grows.
    val outProgress = remember { Animatable(0f) }
    // The shrink of a cancelled surface runs in its own scope. Inside the effect below it was
    // cancelled whenever the transition changed again (a new tap, or the app closing), so
    // endOutgoing never ran and a half-grown coloured surface stayed on screen.
    val outScope = rememberCoroutineScope()
    val outJob = remember { arrayOfNulls<Job>(1) }
    // Speed of the running open, so a cancel turns around smoothly instead of stopping dead.
    val openVelocity = remember { floatArrayOf(0f) }
    // The canvas is not necessarily at window (0,0); icon bounds are window pixels.
    var canvasOrigin by remember { mutableStateOf(Offset.Zero) }
    // Styles are fixed when a transition appears, so its first frame already draws the right look.
    val openStyle = remember(transition?.id) { vm.settings.state.value.openAnimationStyle }
    // App musik yang sedang memutar lagu selalu masuk ke Dynamic Island saat ditutup.
    val context = androidx.compose.ui.platform.LocalContext.current
    val closeStyle = remember(transition?.id) {
        if (transition?.phase == AppTransitionPhase.Closing && isPlayingMedia(context, vm.launchedPackage)) 1
        else vm.settings.state.value.closeAnimationStyle
    }

    LaunchedEffect(transition?.id, transition?.phase) {
        val t = transition ?: return@LaunchedEffect
        val speed = vm.settings.state.value.animationSpeedPercent
        val style = vm.settings.state.value.openAnimationStyle
        val cStyle = if (t.phase == AppTransitionPhase.Closing && isPlayingMedia(context, vm.launchedPackage)) 1
            else vm.settings.state.value.closeAnimationStyle
        val duration = AppMotion.openMs(style, speed)
        when (t.phase) {
            AppTransitionPhase.Opening -> {
                val out = vm.appTransitionOut.value
                if (out != null) {
                    // Hand the half-grown surface of the cancelled app over to the outgoing layer.
                    outJob[0]?.cancel()
                    outProgress.snapTo(progress.value)
                    outJob[0] = outScope.launch {
                        outProgress.animateTo(0f, tween(SignatureMotion.durationMs(170, speed)))
                        vm.endOutgoing(out.id)
                    }
                }
                progress.snapTo(0f)
                openVelocity[0] = 0f
                if (style == 1) {
                    progress.runLikeHtml(1f, duration) { openVelocity[0] = it }
                } else {
                    progress.runEased(1f, duration, AppMotion.openEase(style)) { openVelocity[0] = it }
                }
                openVelocity[0] = 0f
                // The card now covers the screen completely: only now may the app window appear.
                vm.appSurfaceNearFull.value = t.id
            }
            AppTransitionPhase.Cancelled -> {
                // Same drawing as opening, progress runs back to 0: the window shrinks along its own path into the icon.
                val scale = SignatureMotion.speedScale(speed)
                progress.animateTo(
                    0f,
                    spring(dampingRatio = 1f, stiffness = 220f * scale * scale, visibilityThreshold = 0.001f),
                    initialVelocity = openVelocity[0],
                )
                vm.endAppTransition(t.id)
            }
            AppTransitionPhase.Closing -> {
                val ms = AppMotion.closeMs(cStyle, speed)
                // The first frames after returning Home are heavy; start only once they are drawn.
                repeat(2) { withFrameNanos { } }
                when {
                    cStyle == 0 -> progress.runEased(0f, ms, SignatureMotion.closeEasing)
                    AppMotion.isIslandClose(cStyle) -> {
                        val pulseAt = ms - SignatureMotion.ISLAND_PULSE_LEAD_MS.toLong()
                        coroutineScope {
                            launch { delay(pulseAt.coerceAtLeast(0L)); SwallowFx.pulse() }
                            progress.animateTo(0f, tween(ms, easing = SignatureMotion.islandCloseEasing))
                        }
                    }
                    // Flagship Glide: the exact reverse of its opening path, with its own fitted easing.
                    else -> progress.runLikeHtml(0f, ms)
                }
                vm.endAppTransition(t.id)
            }
        }
    }

    val out = outgoing
    val live by vm.liveSurface.collectAsStateWithLifecycle()
    if (transition == null && out == null) return
    // Live open: the accessibility overlay draws the card above the already starting app; Home draws nothing.
    if (live && transition?.phase == AppTransitionPhase.Opening) return
    // Draw-only canvas without pointer handlers: touches reach the launcher underneath at all times.
    // graphicsLayer: animasi punya lapisan sendiri, jadi Home tidak digambar ulang tiap frame.
    Canvas(Modifier.fillMaxSize().onGloballyPositioned { canvasOrigin = it.positionInWindow() }.graphicsLayer { }) {
        if (out != null) drawHoislySignature(out.bounds, out.icon, out.color, outProgress.value, canvasOrigin, 0f, out.snapshot)
        if (transition != null) {
            if (transition.phase == AppTransitionPhase.Closing) {
                val island = if (AppMotion.isIslandClose(closeStyle)) {
                    SwallowFx.target(size, density).translate(-canvasOrigin.x, -canvasOrigin.y)
                } else Rect.Zero
                drawAppClose(closeStyle, transition.bounds, transition.icon, transition.color, progress.value, canvasOrigin, transition.turnDeg, transition.snapshot, island, transition.label)
            } else drawAppOpen(openStyle, transition.bounds, transition.icon, transition.color, progress.value, canvasOrigin, transition.snapshot, transition.label)
        }
    }
}

private fun isPlayingMedia(context: android.content.Context, pkg: String?): Boolean = pkg != null && runCatching {
    val manager = context.getSystemService(android.media.session.MediaSessionManager::class.java)
    manager.getActiveSessions(com.hoisly.launcher.island.IslandAccess.component(context))
        .any { it.packageName == pkg && it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING }
}.getOrDefault(false)

/**
 * Jalankan progress linear seperti requestAnimationFrame di HTML: satu frame paling banyak memajukan 33 ms,
 * jadi frame berat di awal tidak melompati fase ikon memulur.
 */
private suspend fun Animatable<Float, AnimationVector1D>.runLikeHtml(
    target: Float,
    durationMs: Int,
    onVelocity: (Float) -> Unit = {},
) {
    val direction = if (target >= value) 1f else -1f
    var last = withFrameNanos { it }
    while (value != target) {
        val now = withFrameNanos { it }
        val dt = ((now - last) / 1_000_000f).coerceIn(0f, 33f)
        last = now
        val next = value + direction * dt / durationMs.coerceAtLeast(1)
        snapTo(if (direction > 0f) minOf(next, target) else maxOf(next, target))
        onVelocity(direction * 1000f / durationMs.coerceAtLeast(1))
    }
}

/** Like a tween, but one slow frame advances at most [MAX_FRAME_MS], so a hitch never makes the card jump. */
private suspend fun Animatable<Float, AnimationVector1D>.runEased(
    target: Float,
    durationMs: Int,
    easing: Easing,
    onVelocity: (Float) -> Unit = {},
) {
    val start = value
    val total = durationMs.coerceAtLeast(1).toFloat()
    var elapsed = 0f
    var last = withFrameNanos { it }
    while (elapsed < total) {
        val now = withFrameNanos { it }
        val dt = ((now - last) / 1_000_000f).coerceIn(0f, MAX_FRAME_MS)
        last = now
        elapsed = minOf(elapsed + dt, total)
        val next = start + (target - start) * easing.transform(elapsed / total)
        if (dt > 0f) onVelocity((next - value) * 1000f / dt)
        snapTo(next)
    }
}

private const val MAX_FRAME_MS = 33f

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Draws HOISLY SIGNATURE at [progress] (0 = exactly on the icon, 1 = full screen).
 * [bounds] is in window pixels, [origin] is the window position of this draw area.
 */
fun DrawScope.drawHoislySignature(
    bounds: Rect,
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    origin: Offset = Offset.Zero,
    turnDeg: Float = 0f,
    /** The real app's last picture. When present the card IS the app (no coloured card), opening and closing. */
    snapshot: ImageBitmap? = null,
) {
    val pr = progress.coerceIn(0f, 1.03f)   // keeps the spring's tiny overshoot
    val pc = pr.coerceIn(0f, 1f)
    val screenW = size.width
    val screenH = size.height
    val w0 = bounds.width
    val h0 = bounds.height
    if (w0 <= 0f || h0 <= 0f) return
    val c0x = bounds.center.x - origin.x
    val c0y = bounds.center.y - origin.y
    val c1x = screenW / 2f
    val c1y = screenH / 2f

    // Curved path: quadratic Bezier whose control point keeps x at the icon and pulls y 80% of the way,
    // so the card rises (or falls) first and slides sideways later.
    val dx = c1x - c0x
    val dy = c1y - c0y
    val inv = 1f - pc
    val cx = c0x + dx * pc * pc
    val cy = c0y + dy * (2f * inv * pc * 0.8f + pc * pc)

    // Size: slow start (icon dwells, dips), then swells; height leads width a little.
    val sizeT = Math.pow(pr.toDouble(), SignatureMotion.SIZE_LAG.toDouble()).toFloat()
    val heightT = if (sizeT <= 1f) Math.pow(sizeT.toDouble(), 0.88).toFloat() else sizeT
    val dip = 1f - SignatureMotion.DIP * kotlin.math.sin(Math.PI * (pc / 0.32f).coerceIn(0f, 1f)).toFloat()
    // Closing an app that was in landscape: at full screen the card is the landscape rectangle turned by [turnDeg]
    // and it swings back upright together with the shrink (one motion, no snap to portrait first).
    val turnT = smooth(pc)
    val turn = turnDeg * turnT
    val swap = kotlin.math.abs(turnDeg) / 90f * turnT
    val fullW = lerp(screenW, screenH, swap)
    val fullH = lerp(screenH, screenW, swap)
    var w = lerp(w0 * dip, fullW, sizeT)
    var h = lerp(h0 * dip, fullH, heightT)

    // Tilt: leans into the direction of travel, strongest for icons far from the centre, zero at both ends.
    val side = if (dx >= 0f) 1f else -1f
    val reach = (kotlin.math.abs(dx) / (screenW / 2f)).coerceIn(0f, 1f)
    val angle = side * SignatureMotion.MAX_TILT_DEG * (0.35f + 0.65f * reach) *
        kotlin.math.sin(Math.PI * pc).toFloat()
    // Grow a hair so a tilted card never exposes the home screen at the screen corners.
    val cover = 0.5f * (screenW + screenH) * kotlin.math.sin(Math.toRadians(kotlin.math.abs(angle).toDouble())).toFloat() * smooth(sizeT)
    w += cover * 2f
    h += cover * 2f

    val corner = lerp(w0 * 0.2237f * dip, Motion.APP_WINDOW_CORNER_DP * density, smooth(sizeT))
        .coerceAtMost(minOf(w, h) / 2f)
    val left = cx - w / 2f
    val top = cy - h / 2f

    rotate(angle + turn, Offset(cx, cy)) {
        // Card colour fades in over the first moments; at progress 0 only the real icon is visible.
        // With the real app picture the card is the app from the very first moment ("Instant"): no fade-in, no icon on top.
        val instant = snapshot != null
        val cardAlpha = if (instant) smooth(pc / 0.04f) else smooth(pc / 0.18f)
        if (cardAlpha > 0f) {
            if (snapshot != null) {
                // Real app picture on the card: a warm app opens straight into its content.
                drawBitmapRounded(snapshot, left, top, w, h, corner, cardAlpha)
            } else {
                // No picture yet (first open of an app, cold start): the card takes the icon's colour (slightly darkened),
                // so the animation is clearly visible instead of an almost black rectangle that looks like "no animation".
                val body = androidx.compose.ui.graphics.lerp(color, Color.Black, 0.3f)
                drawRoundRect(body.copy(alpha = cardAlpha), Offset(left, top), Size(w, h), CornerRadius(corner))
            }
        }
        // The real tapped icon rides on the card and dissolves as the card takes over.
        // Without a picture the icon stays on the card for the whole motion (also at full screen, while the app loads),
        // the way a cold start looks on iOS; the overlay fade at the end hands over to the real app.
        val iconAlpha = if (instant) 1f - smooth(pc / 0.04f) else 1f
        if (icon != null && iconAlpha > 0f) {
            val iconSide = minOf(minOf(w, h), w0 * dip * lerp(1f, 1.5f, smooth(sizeT)))
            val il = cx - iconSide / 2f
            val ti = cy - iconSide / 2f
            val clip = Path().apply { addRoundRect(RoundRect(Rect(il, ti, il + iconSide, ti + iconSide), CornerRadius(iconSide * 0.2237f))) }
            clipPath(clip) {
                drawImage(
                    icon,
                    dstOffset = androidx.compose.ui.unit.IntOffset(il.roundToInt(), ti.roundToInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(iconSide.roundToInt().coerceAtLeast(1), iconSide.roundToInt().coerceAtLeast(1)),
                    alpha = iconAlpha,
                )
            }
        }
    }
}

/**
 * The closing app sucked into the Dynamic Island. [progress] 1 = full screen, 0 = exactly the island [target].
 *
 * Like the reference recording: the REAL app ([snapshot], e.g. TikTok) keeps its picture while it shrinks, slides a
 * little to the right and turns a quarter turn (90 degrees) on its way up to the island, so it enters the pill
 * sideways. Only in the last part does the picture sink into the island's black, and only the very last moment fades
 * so the real island takes over without a pop. Without a picture (an app that blocks screenshots) the same motion is
 * played by the old coloured card with the app icon in the middle.
 *
 * An app that was in landscape ([turnDeg] != 0) is already turned by that much: it swings upright instead.
 */
fun DrawScope.drawIslandSuck(
    icon: ImageBitmap?,
    color: Color,
    progress: Float,
    target: Rect,
    turnDeg: Float = 0f,
    snapshot: ImageBitmap? = null,
) {
    val p = progress.coerceIn(0f, 1f)
    val t = 1f - p
    val screenW = size.width
    val screenH = size.height
    val landscape = kotlin.math.abs(turnDeg) > 45f

    // Sama seperti video referensi: layar mengecil UTUH (proporsi tetap), naik ke bawah island, lalu memudar.
    fun key(a: Float, b: Float, c: Float, d: Float) = when {
        t < 0.45f -> lerp(a, b, t / 0.45f)
        t < 0.72f -> lerp(b, c, (t - 0.45f) / 0.27f)
        else -> lerp(c, d, (t - 0.72f) / 0.28f)
    }
    val k = key(1f, 0.55f, 0.36f, 0.22f)
    val w = screenW * k
    val h = screenH * k
    val cx = lerp(screenW / 2f, target.center.x, smooth(t))
    val cy = key(screenH * 0.5f, screenH * 0.437f, target.center.y + screenH * 0.19f, target.center.y + screenH * 0.09f)
    val turn = if (landscape) turnDeg * (1f - smooth(t / 0.9f)) else 0f

    val corner = lerp(Motion.APP_WINDOW_CORNER_DP * density, w * 0.18f, smooth(t))
    val wash = 0.5f * smooth((t - 0.6f) / 0.4f)
    val alpha = 1f - smooth((t - 0.93f) / 0.07f)
    // Bagian bawah ditarik masuk ke island: hanya area potong yang memendek, gambarnya tidak digepengkan.
    val pull = 1f - 0.96f * smooth((t - 0.72f) / 0.28f)
    val left = cx - w / 2f
    val top = cy - h / 2f

    rotate(turn, Offset(cx, cy)) {
        val shape = Path().apply { addRoundRect(RoundRect(Rect(left, top, left + w, top + h * pull), CornerRadius(corner))) }
        clipPath(shape) {
            if (snapshot != null) {
                drawImage(
                    snapshot,
                    dstOffset = androidx.compose.ui.unit.IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                    alpha = alpha,
                    filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                )
                if (wash > 0f) drawRect(Color.Black.copy(alpha = wash * alpha), Offset(left, top), Size(w, h))
            } else {
                val body = androidx.compose.ui.graphics.lerp(color, Color.Black, smooth((t - 0.45f) / 0.45f))
                drawRect(body.copy(alpha = alpha), Offset(left, top), Size(w, h))
            }
        }
    }
    // No picture: the app icon shows for a moment in the middle, as before.
    if (snapshot == null) {
        val iconAlpha = smooth((t - 0.06f) / 0.22f) * (1f - smooth((t - 0.50f) / 0.30f))
        if (icon != null && iconAlpha > 0f) {
            val side = minOf(w, h) * 0.30f
            val il = cx - side / 2f
            val ti = cy - side / 2f
            val clip = Path().apply { addRoundRect(RoundRect(Rect(il, ti, il + side, ti + side), CornerRadius(side * 0.2237f))) }
            clipPath(clip) {
                drawImage(
                    icon,
                    dstOffset = androidx.compose.ui.unit.IntOffset(il.roundToInt(), ti.roundToInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(side.roundToInt().coerceAtLeast(1), side.roundToInt().coerceAtLeast(1)),
                    alpha = iconAlpha * alpha,
                )
            }
        }
    }
}

/** How far (fraction of the screen width) the closing app swings out to the right on its way to the island. */
private const val ISLAND_SWING = 0f
/** The quarter turn (clockwise) the closing app makes on its way into the island. */
private const val ISLAND_TURN_DEG = 0f
