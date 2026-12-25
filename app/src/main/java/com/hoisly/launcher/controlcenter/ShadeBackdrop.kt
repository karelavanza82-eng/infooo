package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.graphics.Rect
import android.view.accessibility.AccessibilityWindowInfo
import android.view.Display
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/** True while the shade sits over a bright backdrop: notification text turns dark, cards turn light. */
val LocalShadeLight = staticCompositionLocalOf { false }

/**
 * How bright the screen is behind the shade, so notification text can pick black or white by itself.
 *
 * Preferred source: a screenshot taken just before the shade opens (whatever app is in front).
 * Fallback: the wallpaper, when the service cannot take screenshots. Only a single number is
 * kept; nothing is stored or sent.
 */
object ShadeBackdrop {
    private val mutable = MutableStateFlow(0.15f)
    val luminance: StateFlow<Float> = mutable

    /**
     * Small copy of what was really on screen just before the shade opened (app, game, home...). Used as the
     * backdrop on devices without cross-window blur, instead of a static wallpaper picture.
     */
    private val mutableSnapshot = MutableStateFlow<ImageBitmap?>(null)
    val snapshot: StateFlow<ImageBitmap?> = mutableSnapshot

    /**
     * Glass source made from the same screenshot: the Control Center glass (Liquid or Frosted) refracts / blurs
     * what is REALLY behind the shade, so the glass follows the app instead of showing a static wallpaper slice.
     */
    private val mutableGlass = MutableStateFlow<com.hoisly.launcher.ui.glass.GlassSource?>(null)
    val glassSource: StateFlow<com.hoisly.launcher.ui.glass.GlassSource?> = mutableGlass

    /**
     * The shade backdrop, ALREADY blurred on the CPU from the same screenshot (strength follows the Control Center
     * blur slider). Drawing this picture is what blurs the area around the tiles, so it no longer depends on
     * RenderEffect / Modifier.blur, which could silently draw the screen sharp. Null until a picture exists.
     */
    private val mutableBackdrop = MutableStateFlow<ImageBitmap?>(null)

    /** Picture seen INSIDE the Hiosly 1 tiles, blurred on its own. Null in every other glass mode. */
    private val mutableTiles = MutableStateFlow<ImageBitmap?>(null)
    val tiles: StateFlow<ImageBitmap?> = mutableTiles
    @Volatile private var tileStrength: Float? = null
    /** True while Control Center pages are being swiped: no live capture then. */
    @Volatile var pageMoving = false
    val backdrop: StateFlow<ImageBitmap?> = mutableBackdrop

    /** Sharp 1/4-size copy of the last picture, kept so the blur can be redone when the slider moves. */
    @Volatile private var lastSmall: Bitmap? = null

    /** True while the system blurs the live app behind the shade every frame (real time); then the drawn picture is not needed. */
    val windowBlur = MutableStateFlow(false)

    /** Diagnostics shown in Control Center settings: whether the phone allows window blur, and what the last screenshot did. */
    val crossBlurAllowed = MutableStateFlow(false)
    val status = MutableStateFlow("belum ada screenshot")
    private fun report(msg: String) {
        status.value = msg
        android.util.Log.w("HoislyBackdrop", msg)
    }
    @Volatile private var blurStrength = 0.72f

    /** Blur radius, in pixels of the 1/4-size copy, that matches the slider (0..1) over 0..[BACKDROP_MAX_BLUR_DP] dp. */
    private fun blurRadiusPx(): Int {
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        return (BACKDROP_MAX_BLUR_DP * blurStrength * density / SNAPSHOT_DOWNSCALE).toInt().coerceIn(0, 60)
    }

    private fun blurred(small: Bitmap, radius: Int): ImageBitmap? = runCatching {
        val full = withWallpaper(small)
        (if (radius <= 0) full else WallpaperBlur.blurCopy(full, radius)).asImageBitmap()
    }.getOrNull()

    private fun blurTiles(small: Bitmap): ImageBitmap? {
        val s = tileStrength ?: return null
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        return blurred(small, (TILE_MAX_BLUR_DP * s * density / SNAPSHOT_DOWNSCALE).toInt().coerceIn(0, 60))
    }

    /** Also refreshes the tile picture, so both always come from the same screenshot. */
    private fun blurBackdrop(small: Bitmap): ImageBitmap? {
        mutableTiles.value = blurTiles(small)
        return blurred(small, blurRadiusPx())
    }

    /**
     * Over Home (and any window that draws nothing in places) the window screenshot is mostly see-through: the system draws
     * the wallpaper BEHIND the window, so it is not in the picture. Lay the screenshot over the wallpaper first, so those
     * holes show the wallpaper (blurred) instead of nothing, and the real, sharp Home no longer shows through.
     */
    @Volatile private var wallBase: Bitmap? = null
    private var wallBaseId = -1

    /**
     * HOISLY-WAKE-FIX: both wallpaper jobs below run from ShadeService's scope, which lives on the MAIN thread. Only the
     * file read was moved off it; the bitmap copies, scaling and CPU blurs after it ran on the main thread every time
     * the screen turned on (and again after every process restart), which froze Hoisly ("tidak menanggapi") and
     * starved the lock screen's first frame. Now the whole job runs on Default, one at a time (SCREEN_ON and
     * USER_PRESENT used to start two heavy jobs at once), and it can never throw into the caller.
     */
    private val provisionalLock = kotlinx.coroutines.sync.Mutex()

    suspend fun cacheWallpaperBase(ctx: Context) {
        provisionalLock.withLock {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                try { cacheWallpaperBaseImpl(ctx) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Throwable) { }
            }
        }
    }

    suspend fun prepareProvisional(ctx: Context) {
        provisionalLock.withLock {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                try { prepareProvisionalImpl(ctx) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Throwable) { }
            }
        }
    }

    private suspend fun cacheWallpaperBaseImpl(ctx: Context) {
        val id = runCatching { WallpaperBlur.wallpaperId(ctx) }.getOrDefault(-1)
        if (wallBase != null && id == wallBaseId) return
        val img = try { WallpaperBlur.loadPreview(ctx) } catch (_: Throwable) { null } ?: return
        val soft = runCatching { img.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        wallBase = soft
        wallBaseId = id
    }

    /**
     * The screenshot laid over the wallpaper, like [withWallpaper] does for the backdrop. Over Home / launchers the window
     * screenshot has see-through holes (the system draws the wallpaper behind the window): without this the glass tiles
     * sampled those holes as BLACK and coloured blobs that did not match the backdrop. Full size (glass maths expect screen px).
     */
    private fun glassBase(soft: Bitmap): Bitmap {
        val wall = wallBase ?: return soft
        return runCatching {
            val out = Bitmap.createBitmap(soft.width, soft.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            canvas.drawBitmap(wall, null, Rect(0, 0, out.width, out.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            canvas.drawBitmap(soft, 0f, 0f, null)
            out
        }.getOrDefault(soft)
    }

    private fun glassFrom(soft: Bitmap): com.hoisly.launcher.ui.glass.GlassSource? {
        val base = glassBase(soft)
        return try {
            com.hoisly.launcher.ui.glass.WallpaperBlur.fromScreenshot(base, WallpaperBlur.CC_BODY_RADIUS)
        } finally {
            if (base !== soft) base.recycle()
        }
    }

    private fun withWallpaper(small: Bitmap): Bitmap {
        val wall = wallBase ?: return small
        return runCatching {
            val out = Bitmap.createBitmap(small.width, small.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            canvas.drawBitmap(wall, null, Rect(0, 0, out.width, out.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            canvas.drawBitmap(small, 0f, 0f, null)
            out
        }.getOrDefault(small)
    }


    // ---- Instant stand-in (no more black / sharp gap) -------------------------------------------------------------
    /** Set by the service: true while Home (or nothing) is in front, so the wallpaper is what is really behind the shade. */
    @Volatile var provisionalAllowed: () -> Boolean = { true }
    @Volatile private var wallSmall: Bitmap? = null
    @Volatile private var wallGlass: com.hoisly.launcher.ui.glass.GlassSource? = null
    private var wallBackdropRadius = -1
    private var wallBackdrop: ImageBitmap? = null
    /** Median brightness of the wallpaper copy: lets the shade pick light/dark tone on the very first frame. */
    @Volatile private var wallLum = -1f
    @Volatile private var measuredOnce = false

    private fun medianLuminance(bmp: Bitmap): Float {
        val w = 24; val h = 40
        val px = IntArray(w * h)
        Bitmap.createScaledBitmap(bmp, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
        val l = FloatArray(px.size) {
            val p = px[it]
            (0.2126f * ((p shr 16) and 255) + 0.7152f * ((p shr 8) and 255) + 0.0722f * (p and 255)) / 255f
        }
        l.sort()
        return l[l.size / 2]
    }

    /** Prepared once per wallpaper (off the main thread): a small wallpaper copy + its glass source, ready to show at once. */
    private var provId = -2
    private val mutableStandIn = MutableStateFlow<ImageBitmap?>(null)
    /** Blurred wallpaper used as stand-in until the real screenshot lands: never a black / dark flat colour. */
    val standIn: StateFlow<ImageBitmap?> = mutableStandIn
    /** True when the wallpaper stand-in (and the wallpaper under screenshots) is ready, i.e. the first pull will already have its blur. */
    fun provisionalReady(): Boolean = wallSmall != null && wallBase != null

    private suspend fun prepareProvisionalImpl(ctx: Context) {
        val id = runCatching { WallpaperBlur.wallpaperId(ctx) }.getOrDefault(-1)
        if (wallSmall != null && id == provId) return
        // Remembered only AFTER the picture was really read: a read that fails right after the screen turned on must not make the
        // next call think "already done", which left the shade without its stand-in blur / glass until the process restarted.
        val img = try { WallpaperBlur.loadPreview(ctx) } catch (_: Throwable) { null } ?: return
        val soft = runCatching { img.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        provId = id
        val dm = android.content.res.Resources.getSystem().displayMetrics
        val sw = (dm.widthPixels / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
        val sh = (dm.heightPixels / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
        wallSmall = runCatching { Bitmap.createScaledBitmap(soft, sw, sh, true) }.getOrNull()
        wallLum = wallSmall?.let { runCatching { medianLuminance(it) }.getOrDefault(-1f) } ?: -1f
        // Blur it here, off the main thread, so showing it later costs nothing.
        wallBackdropRadius = blurRadiusPx()
        wallBackdrop = wallSmall?.let { blurred(it, wallBackdropRadius) }
        wallGlass = runCatching { WallpaperBlur.fromScreenshot(soft, WallpaperBlur.CC_BODY_RADIUS) }.getOrNull()
        mutableStandIn.value = wallBackdrop
        if (wallSmall !== soft) soft.recycle()
    }

    /**
     * The shade is about to show and no picture exists yet: put the blurred wallpaper in place immediately. Over Home it is
     * exactly what is behind, so nothing visibly changes when the real screenshot lands a moment later (it cross-fades in).
     */
    private fun showProvisional() {
        if (!provisionalAllowed()) return
        // Tone first: text/tile colours must be right on the first frame, not flip after the screenshot lands.
        // Once a real screenshot has been measured, keep that tone (the wallpaper alone reads darker than the home screen,
        // which flipped the tiles dark -> light a moment later: the black flash).
        if (!measuredOnce && wallLum >= 0f && mutableBackdrop.value == null) mutable.value = wallLum
        if (mutableBackdrop.value == null) {
            val small = wallSmall
            if (small != null) {
                val r = blurRadiusPx()
                val cached = if (wallBackdropRadius == r) wallBackdrop else null
                val img = cached ?: blurred(small, r)
                mutableTiles.value = blurTiles(small)
                if (img != null) { wallBackdrop = img; wallBackdropRadius = r; mutableBackdrop.value = img }
            }
        }
        // No wallpaper-derived glass here: its tone differed from the real screenshot's and drew the tiles dark first.
        // Tiles use the light frosted veil until the real glass source lands.
    }

    /** Blur slider moved: redo the blur of the current picture (off the main thread). */
    fun setBlurStrength(value: Float, tile: Float? = null) {
        val v = value.coerceIn(0f, 1f)
        if (kotlin.math.abs(v - blurStrength) < 0.005f && tile == tileStrength) return
        blurStrength = v
        tileStrength = tile
        val small = lastSmall ?: wallSmall?.takeIf { mutableBackdrop.value != null } ?: return
        val e = epoch
        worker.execute { blurBackdrop(small)?.let { if (e == epoch) mutableBackdrop.value = it } }
    }

    /**
     * The shade closed. The last picture (the app that is behind the shade, already blurred, with its glass source) is
     * KEPT, so the next opening has the real blurred backdrop and the tile glass on the very first frame: the tiles and
     * the background blur then appear together as ONE thing, instead of tiles first, a dark gap, and the blur much later.
     * It is dropped by [invalidate] as soon as another app comes to the front.
     */
    fun clear() {
        epoch++
        captureSeq++
        busy = false
        lastRequest = 0L
        lastTiny = null
        haveFull = false
        // Another app came to the front while the shade was open (a tile launched it): the kept picture is stale.
        if (staleOnClose) {
            staleOnClose = false
            lastSmall = null
            mutableSnapshot.value = null
            mutableGlass.value = null
            mutableBackdrop.value = null
            mutableTiles.value = null
            lastService?.let { schedulePrefetch(it, PREFETCH_DELAY_MS) }
        }
    }

    @Volatile private var staleOnClose = false
    @Volatile private var lastService: AccessibilityService? = null

    /** Another app / Home came to the front: the kept picture is of the old screen. Forget it. */
    fun invalidate() {
        clear()
        lastSmall = null
        mutableSnapshot.value = null
        mutableGlass.value = null
        mutableBackdrop.value = null
            mutableTiles.value = null
    }

    private var prefetchTask: Runnable? = null

    /**
     * Foreground changed while the shade is closed: forget the old picture and prepare the new one in the background
     * (after the screen has settled), so it is ready before the person ever pulls the shade down.
     */
    fun onForegroundChanged(service: AccessibilityService) {
        lastService = service
        fgChangedAt = SystemClock.uptimeMillis()
        keptTrusted.value = false
        if (liveActive) { staleOnClose = true; return }
        invalidate()
        schedulePrefetch(service, PREFETCH_DELAY_MS)
    }

    /** Home changed (page, icons, folder): refresh the kept picture shortly after it stopped moving. */
    fun requestRefresh() {
        val svc = lastService ?: return
        if (liveActive) return
        schedulePrefetch(svc, REFRESH_DELAY_MS)
    }

    /** Takes one whole-display picture while the shade is closed and keeps it (blurred) for the next opening. */
    fun schedulePrefetch(service: AccessibilityService, delayMs: Long) {
        lastService = service
        prefetchTask?.let { main.removeCallbacks(it) }
        val r = Runnable {
            prefetchTask = null
            if (liveActive || shadeExpansion() > 0.01f) return@Runnable
            val pm = service.getSystemService(android.os.PowerManager::class.java)
            if (pm?.isInteractive != true) return@Runnable
            // A small change (one icon moved) is below the "screen changed" threshold: force this picture through.
            lastTiny = null
            capture(service, retriesLeft = 6, preOpen = true)
        }
        prefetchTask = r
        main.postDelayed(r, delayMs)
    }

    private val worker by lazy { Executors.newSingleThreadExecutor() }
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false
    /** True while a backdrop request is running or waiting: the background app-snapshot loop must keep away from the shared screenshot slot. */
    val requestPending: Boolean get() = busy || pendingRetry != null
    /** Bumped when the shade closes: a picture that arrives late (after the close) is dropped, never shown stale. */
    @Volatile private var epoch = 0
    private var lastRequest = 0L

    /** True while the shade is on screen and the backdrop is being refreshed from the app behind it. */
    @Volatile var liveActive = false
        private set
    private var liveService: AccessibilityService? = null
    private val liveTick = object : Runnable {
        override fun run() {
            val svc = liveService ?: return
            if (!liveActive) return
            // Saat panel masih bergerak (swipe/animasi) jangan ambil gambar baru: itu sumber patah-patah.
            val e = shadeExpansion()
            val resting = e > 0.5f && kotlin.math.abs(e - Math.round(e)) < 0.02f
            if (resting && !pageMoving) capture(svc, retriesLeft = 0)
            main.postDelayed(this, LIVE_INTERVAL_MS)
        }
    }

    /**
     * Real-time backdrop. While the shade is on screen the app behind it is captured again and again
     * (Android 14+ can capture ONE window, so the shade itself never ends up in the picture), and the
     * panel cross-fades to every new picture. Opening TikTok, switching apps, scrolling: the backdrop follows.
     * Older Androids cannot exclude the shade from a screenshot, so there the picture taken just before
     * opening is used (with retries, see [sample]).
     */
    fun startLive(service: AccessibilityService) {
        // Live capture needs Android 14+ (one WINDOW can be captured, so the shade never ends up in the picture).
        if (!LIVE_ENABLED || Build.VERSION.SDK_INT < 34) return
        liveService = service
        lastService = service
        if (liveActive) return
        liveActive = true
        beginOpening()
        freshSinceOpen = false
        openStamp = SystemClock.uptimeMillis()
        prefetchTask?.let { main.removeCallbacks(it) }; prefetchTask = null
        showProvisional()
        main.removeCallbacks(liveTick)
        capture(service, retriesLeft = PRE_OPEN_RETRIES)
        main.postDelayed(liveTick, LIVE_INTERVAL_MS)
    }

    fun stopLive() {
        liveActive = false
        liveService = null
        main.removeCallbacks(liveTick)
        pendingRetry?.let { main.removeCallbacks(it) }
        pendingRetry = null
    }

    /** A different app came to the front: refresh at once instead of waiting for the next tick. */
    fun refreshNow(service: AccessibilityService) {
        if (!LIVE_ENABLED || Build.VERSION.SDK_INT < 34) return
        if (!liveActive) return
        // A different app is in front: forget the old picture's bookkeeping so the new one is always published at once
        // (a see-through Home shot must not be thrown away in favour of the previous app's picture).
        haveFull = false
        lastTiny = null
        lastRequest = 0L
        freshSinceOpen = false
        capture(service, retriesLeft = 10)
    }

    /**
     * Takes a screenshot (off the main thread) and publishes the picture + its median brightness. Call before the
     * shade is visible. A refused shot (Android allows one every ~333 ms, and the app-picture loop may just have
     * used the slot) is retried instead of silently leaving the wallpaper on screen.
     */
    fun sample(service: AccessibilityService) {
        if (shadeExpansion() < 0.08f) beginOpening()
        showProvisional()
        capture(service, retriesLeft = PRE_OPEN_RETRIES, preOpen = true)
    }

    /** True once a picture of the WHOLE display (taken before the shade covers it) is the backdrop. */
    @Volatile private var haveFull = false
    /** Set by the service: how far the shade is open (0..1+). A whole-display shot is only allowed while it is still closed. */
    @Volatile var shadeExpansion: () -> Float = { 0f }

    /** Only ONE retry can wait at a time. Before, every refused shot started its own retry chain and the chains collided. */
    @Volatile private var pendingRetry: Runnable? = null
    @Volatile private var busySince = 0L
    /** Id of the newest shot: an old shot that answers late must not mark the slot free while a newer one is running (that made shots collide). */
    @Volatile private var captureSeq = 0

    private fun scheduleRetry(service: AccessibilityService, retriesLeft: Int, preOpen: Boolean, delayMs: Long = RETRY_MS) {
        if (retriesLeft <= 0) return
        pendingRetry?.let { main.removeCallbacks(it) }
        val r = Runnable { pendingRetry = null; capture(service, retriesLeft - 1, preOpen) }
        pendingRetry = r
        main.postDelayed(r, delayMs)
    }

    private fun capture(service: AccessibilityService, retriesLeft: Int, preOpen: Boolean = false) {
        if (!SCREENSHOTS_ENABLED) return
        val now = SystemClock.uptimeMillis()
        // A shot that never called back must not block everything after it (that was a source of "late" backdrops).
        if (busy && now - busySince > BUSY_TIMEOUT_MS) busy = false
        // The newest request always wins: a pre-open request replaces a waiting live retry.
        if (preOpen) { pendingRetry?.let { main.removeCallbacks(it) }; pendingRetry = null }
        if (busy || now - lastRequest < MIN_INTERVAL_MS) {
            scheduleRetry(service, retriesLeft, preOpen)
            return
        }
        busy = true
        busySince = now
        lastRequest = now
        val myId = ++captureSeq
        lastShotStart = now
        val startedEpoch = epoch
        var usedWindow = false
        val callback = object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                if (startedEpoch != epoch) {
                    runCatching { result.hardwareBuffer.close() }
                } else {
                    val lum = runCatching { measure(result, usedWindow) }.onFailure { report("screenshot masuk tapi gagal diolah: ${it.javaClass.simpleName}") }.getOrNull()
                    if (lum != null) { mutable.value = lum; measuredOnce = true; report("screenshot OK") }
                    // Only a shot STARTED after the shade began to open counts as the fresh picture.
                    if (lum != null && myId > freshAfterSeq) markFresh()
                }
                if (myId == captureSeq) busy = false
            }

            override fun onFailure(errorCode: Int) {
                if (myId == captureSeq) busy = false
                report("screenshot ditolak Android (kode $errorCode)")
                if (startedEpoch == epoch) scheduleRetry(service, retriesLeft, preOpen)
            }
        }
        val started = runCatching {
            // Before the shade shows, shoot the WHOLE display: over Home a single-window shot is nearly empty (the wallpaper
            // is drawn by the system behind the window), over other apps it also keeps the bars and overlays.
            val wholeDisplayOk = preOpen && shadeExpansion() < 0.08f
            val windowId = if (Build.VERSION.SDK_INT >= 34 && !wholeDisplayOk) topAppWindowId(service) else -1
            if (Build.VERSION.SDK_INT >= 34 && windowId >= 0) { usedWindow = true; service.takeScreenshotOfWindow(windowId, worker, callback) }
            else if (!liveActive || wholeDisplayOk) service.takeScreenshot(Display.DEFAULT_DISPLAY, worker, callback)
            else throw IllegalStateException("no app window") // full-screen shots would contain the shade itself
        }.isSuccess
        if (!started) {
            if (myId == captureSeq) busy = false
            report("screenshot tidak bisa dimulai (tidak ada jendela app / layanan belum siap)")
            scheduleRetry(service, retriesLeft, preOpen)
        }
    }

    /** Id of the top-most application window (the app or Home the person is looking at). */
    private fun topAppWindowId(service: AccessibilityService): Int = try {
        val bounds = Rect()
        service.windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .maxByOrNull { w -> w.getBoundsInScreen(bounds); bounds.width().toLong() * bounds.height() * (if (w.isActive) 2 else 1) }
            ?.id ?: -1
    } catch (_: Throwable) { -1 }

    /**
     * Safety net for the moments a screenshot is refused: the app's last stored picture stands in for the backdrop
     * (only if no fresh picture has arrived), so the shade shows the app and never falls back to the wallpaper.
     */
    fun seed(image: ImageBitmap) {
        if (!SCREENSHOTS_ENABLED) return
        val e = epoch
        worker.execute {
            runCatching {
                if (e != epoch || mutableSnapshot.value != null) return@execute
                val soft = image.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) ?: return@execute
                try {
                    val glass = glassFrom(soft)
                    val smallBmp = Bitmap.createScaledBitmap(soft, (soft.width / SNAPSHOT_DOWNSCALE).coerceAtLeast(1), (soft.height / SNAPSHOT_DOWNSCALE).coerceAtLeast(1), true)
                    val blurred = blurBackdrop(smallBmp)
                    if (e == epoch && mutableSnapshot.value == null) {
                        lastSmall = smallBmp
                        mutableGlass.value = glass
                        mutableSnapshot.value = smallBmp.asImageBitmap()
                        mutableBackdrop.value = blurred
                    }
                } finally { soft.recycle() }
            }
        }
    }

    /** Wallpaper brightness: the starting value, and the answer when screenshots are not allowed. */
    suspend fun loadWallpaper(ctx: Context) {
        val map = try { WallpaperBlur.load(ctx)?.luminance } catch (_: Throwable) { null } ?: return
        mutable.value = map.mean(0f, 0f, map.width.toFloat(), map.height.toFloat())
    }

    private var lastTiny: IntArray? = null
    private var lastGlassAt = 0L
    /** When the shade started to open: the tile glass is not swapped during the opening animation (one look, no flicker). */
    @Volatile private var openStamp = 0L
    /**
     * False from the moment the shade starts opening until the FIRST fresh picture that differs from the kept one lands.
     * The kept picture can be of the previous screen (scrolled app, other Home page), so the tile glass must not wait
     * out [OPEN_GLASS_LOCK_MS] with it: the first real change swaps it in at once, later swaps keep the lock (no flicker).
     */
    @Volatile private var freshSinceOpen = true

    /**
     * False from the moment the shade starts to open until a picture taken AFTER that moment has landed (or [FRESH_MAX_WAIT_MS]
     * passed, e.g. Android refused the shot). While false the panel draws no backdrop and no tile glass from older pictures: the
     * kept picture of the previous screen and the wallpaper stand-in used to flash for a moment and "collide" with the real app.
     */
    val fresh = kotlinx.coroutines.flow.MutableStateFlow(true)
    @Volatile private var freshAfterSeq = 0
    private val freshTimeout = Runnable { fresh.value = true }

    /**
     * HOISLY-CC-STALE-BACKDROP-FIX: when the app in front changed (A -> B), the kept blurred picture can still be of A, because the
     * accessibility event of the new window arrives late and the first pictures are taken while the app transition still plays.
     * [keptShotAt] = when the shot behind the kept picture was STARTED; [fgChangedAt] = last time another app came to the front.
     * The kept picture is only trusted when it was taken clearly AFTER the last app change had settled. Otherwise the panel does not
     * draw it at all and waits for the fresh picture (a short fade-in) instead of showing the previous app and replacing it later.
     */
    @Volatile private var keptShotAt = 0L
    @Volatile private var fgChangedAt = 0L
    @Volatile private var lastShotStart = 0L
    val keptTrusted = kotlinx.coroutines.flow.MutableStateFlow(true)

    private fun keptTrustedNow(): Boolean = fgChangedAt == 0L || keptShotAt >= fgChangedAt + FG_SETTLE_MS

    private fun beginOpening() {
        keptTrusted.value = keptTrustedNow()
        freshAfterSeq = captureSeq
        fresh.value = false
        main.removeCallbacks(freshTimeout)
        main.postDelayed(freshTimeout, FRESH_MAX_WAIT_MS)
    }

    private fun markFresh() {
        main.removeCallbacks(freshTimeout)
        fresh.value = true
    }

    /** Compares a tiny copy of [bmp] with the last published picture (true = the screen changed, or there was none). */
    private fun changedSinceLast(bmp: Bitmap): Boolean {
        val w = 24; val h = 40
        val px = IntArray(w * h)
        Bitmap.createScaledBitmap(bmp, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
        val old = lastTiny
        val had = mutableSnapshot.value != null
        if (old != null && had) {
            var diff = 0L
            for (i in px.indices) {
                val a = px[i]; val b = old[i]
                diff += kotlin.math.abs(((a shr 16) and 255) - ((b shr 16) and 255)) +
                    kotlin.math.abs(((a shr 8) and 255) - ((b shr 8) and 255)) +
                    kotlin.math.abs((a and 255) - (b and 255))
            }
            if (diff / (px.size * 3f) < 6f) return false
        }
        lastTiny = px
        return true
    }

    /** Share (0..1) of clearly opaque pixels, judged on a tiny copy. */
    private fun opaqueShare(bmp: Bitmap): Float {
        val w = 24; val h = 40
        val px = IntArray(w * h)
        Bitmap.createScaledBitmap(bmp, w, h, true).getPixels(px, 0, w, 0, 0, w, h)
        return px.count { (it ushr 24) >= 240 }.toFloat() / px.size
    }

    private fun measure(result: AccessibilityService.ScreenshotResult, fromWindow: Boolean): Float {
        val buffer = result.hardwareBuffer
        try {
            val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace) ?: error("no bitmap")
            val soft = hardware.copy(Bitmap.Config.ARGB_8888, false)
            hardware.recycle()
            try {
                // Only publish a new backdrop when the screen really changed: identical pictures used to be swapped in
                // again and again, which made the blur pulse.
                // A one-window shot that is mostly see-through (Home, launchers) must not replace a good whole-display picture.
                val skipPublish = fromWindow && haveFull && opaqueShare(soft) < 0.85f
                val changed = if (skipPublish) false else changedSinceLast(soft)
                if (changed && !fromWindow) haveFull = true
                // Keep a small live copy of the real screen for the no-window-blur fallback backdrop.
                val nowMs = SystemClock.uptimeMillis()
                if (changed) runCatching {
                    val sw = (soft.width / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
                    val sh = (soft.height / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
                    val smallBmp = Bitmap.createScaledBitmap(soft, sw, sh, true)
                    val e = epoch
                    val blurred = blurBackdrop(smallBmp)
                    if (e == epoch) {
                        lastSmall = smallBmp
                        mutableSnapshot.value = smallBmp.asImageBitmap()
                        mutableBackdrop.value = blurred
                        keptShotAt = lastShotStart
                    }
                }
                val firstFresh = changed && liveActive && !freshSinceOpen
                if (changed && (mutableGlass.value == null || firstFresh || (nowMs - lastGlassAt > GLASS_MIN_INTERVAL_MS && (!liveActive || nowMs - openStamp > OPEN_GLASS_LOCK_MS)))) {
                    if (firstFresh) freshSinceOpen = true
                    lastGlassAt = nowMs
                    runCatching { mutableGlass.value = glassFrom(soft) }
                }
                val w = soft.width
                val h = soft.height
                val row = IntArray(w)
                val picked = ArrayList<Float>(((w / STEP) + 1) * ((h / STEP) + 1))
                var y = 0
                while (y < h) {
                    soft.getPixels(row, 0, w, 0, y, w, 1)
                    var x = 0
                    while (x < w) {
                        val p = row[x]
                        val r = (p shr 16) and 0xFF
                        val g = (p shr 8) and 0xFF
                        val b = p and 0xFF
                        picked.add((0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f)
                        x += STEP
                    }
                    y += STEP
                }
                picked.sort()
                return if (picked.isEmpty()) mutable.value else picked[picked.size / 2]
            } finally {
                soft.recycle()
            }
        } finally {
            buffer.close()
        }
    }

    /**
     * Light or dark decision. The backdrop is first darkened by the user's dim scrim, then the
     * choice is made with a margin: above [LIGHT_ABOVE] the light card and black text are used.
     */
    fun isLight(backdropLuminance: Float, dim: Float): Boolean {
        val behindGlass = backdropLuminance * (1f - dim) + 0.04f * dim
        return behindGlass > LIGHT_ABOVE
    }

    /**
     * Backdrop = the system's live window blur (FLAG_BLUR_BEHIND) whenever the phone allows it. When it does NOT
     * (many phones switch it off), ONE picture of the screen is taken just before the shade opens and blurred by the
     * panel: no wallpaper, and no live picture swapping (that was what made the blur blink).
     */
    const val SCREENSHOTS_ENABLED = true
    /** Continuous re-capture while the shade is open (Android 14+). Safe now: the panel layers new pictures over the old one, so nothing blinks. */
    const val LIVE_ENABLED = true
    const val LIGHT_ABOVE = 0.60f
    private const val STEP = 24
    private const val SNAPSHOT_DOWNSCALE = 4
    /** Strongest backdrop blur (slider at 100%), in dp of the real screen. */
    private const val BACKDROP_MAX_BLUR_DP = 72f
    private const val TILE_MAX_BLUR_DP = 48f
    private const val MIN_INTERVAL_MS = 30L
    private const val RETRY_MS = 30L
    private const val GLASS_MIN_INTERVAL_MS = 250L
    private const val OPEN_GLASS_LOCK_MS = 700L
    private const val PREFETCH_DELAY_MS = 500L
    /** An app change needs this long to settle (its open / close motion) before a picture of it can be trusted. */
    private const val FG_SETTLE_MS = 450L
    private const val REFRESH_DELAY_MS = 320L
    private const val LIVE_INTERVAL_MS = 500L
    /** A request that never answered is treated as dead after this long, so it can never block the next one. */
    private const val BUSY_TIMEOUT_MS = 450L
    /** Retries are 30 ms apart now, so the count must cover Android's ~333 ms screenshot gap. */
    private const val PRE_OPEN_RETRIES = 16
    /** Longest the backdrop waits for a fresh picture before the panel shows whatever it has. */
    private const val FRESH_MAX_WAIT_MS = 450L
}

/** Text and chip colours for the notification side, picked from the backdrop. */
fun ShadePalette.adaptTo(light: Boolean): ShadePalette {
    val ink = if (light) Color(0xFF111113) else Color.White
    return copy(
        dark = !light,
        text = ink,
        textSecondary = ink.copy(alpha = if (light) 0.68f else 0.74f),
        onInactive = ink,
        inactive = ink.copy(alpha = 0.14f),
        chip = ink.copy(alpha = 0.16f),
        card = ink.copy(alpha = 0.10f),
        handle = ink.copy(alpha = 0.40f),
        active = ink,
        onActive = if (light) Color.White else Color(0xFF111113),
    )
}
