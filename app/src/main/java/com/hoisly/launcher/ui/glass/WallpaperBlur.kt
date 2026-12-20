package com.hoisly.launcher.ui.glass

import android.app.WallpaperManager
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.WindowManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Wallpaper images for glass surfaces, laid out exactly like the system draws the wallpaper
 * on screen but downscaled. Glass surfaces sample their region from them.
 *
 * @param image blurred and saturated copy, [downscale] times smaller: the Frosted glass and
 *   the body of Liquid glass.
 * @param sharp unblurred copy, [sharpDownscale] times smaller: the refracting rim of Liquid
 *   glass. The same bitmap as the home blur backdrop, so it costs no extra memory.
 * @param luminance brightness of [image] for the adaptive tone of Liquid glass.
 * @param body the flat middle of Liquid glass, [sharpDownscale] times smaller: the sharp
 *   wallpaper mixed with a light blur of itself and saturated, all baked in once so the
 *   shader needs a single lookup there. Only made when Liquid glass is possible (Android 13+
 *   and [sharp] given).
 */
class GlassSource(
    val image: ImageBitmap,
    val downscale: Int,
    val sharp: ImageBitmap? = null,
    val sharpDownscale: Int = WallpaperBlur.PREVIEW_DOWNSCALE,
    val luminance: LuminanceMap? = null,
    val body: ImageBitmap? = null,
)

/**
 * Loads and blurs the system wallpaper for glass surfaces.
 *
 * The wallpaper is drawn by the system behind our transparent window, so we can't blur
 * "what's behind a view" directly. Instead we fetch the bitmap once, blur a small copy
 * and let every glass element draw its own slice of it (see [glass]).
 */
object WallpaperBlur {
    const val DOWNSCALE = 8
    /** Sharp wallpaper shared by previews, the full home backdrop and the Liquid glass rim; bounds bitmap memory. */
    const val PREVIEW_DOWNSCALE: Int = 3
    /** Blur radius in downscaled pixels (~56 screen px). */
    private const val RADIUS = 7
    /** Liquid glass scattering: a light blur (~13 screen px) that keeps the wallpaper recognisable. */
    private const val FROST_RADIUS = 20
    /**
     * Control Center glass: blur radius (in [PREVIEW_DOWNSCALE]d pixels, three passes) of Liquid glass. As strong as the shade's own backdrop
     * blur, so tiles take the smooth colour of the background (nothing recognisable, no black or saturated blobs).
     */
    private const val CC_FROST_RADIUS = 48

    /** Saturation boost of the blurred copy; Liquid glass applies it to the sharp copy too. */
    const val SATURATION: Float = 1.6f

    /** True once a wallpaper was read successfully through WallpaperManager in this process. */
    @Volatile
    private var loadedOnce = false

    /** Why the last read failed (shown in logcat, tag HoislyGlass); null when it worked. */
    @Volatile
    var lastFailure: String? = null
        private set

    @Volatile
    private var appContext: Context? = null

    /** The runtime permission WallpaperManager checks: Photos on Android 13+, storage before. */
    fun mediaPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasMediaPermission(context: Context): Boolean =
        context.checkSelfPermission(mediaPermission()) == PackageManager.PERMISSION_GRANTED

    /**
     * Whether the system lets us read the wallpaper bitmap. WallpaperManager checks the media
     * read permission (Android 13+: READ_MEDIA_IMAGES; some ROMs report it as an ignored appop,
     * "Op READ_MEDIA_IMAGES ignore"), and on some ROMs All files access is accepted instead.
     * A read that already worked counts as access. UI uses this for the "allow wallpaper access" prompt.
     */
    fun hasAccess(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || loadedOnce) return true
        val context = appContext ?: return false
        if (hasMediaPermission(context)) return true
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && Environment.isExternalStorageManager()
    }

    /** Changes whenever the user sets a new wallpaper; -1 if unknown. */
    fun wallpaperId(context: Context): Int = runCatching {
        appContext = context.applicationContext
        WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    }.getOrDefault(-1)

    /**
     * Blurs the wallpaper for glass surfaces; [sharp] is the [loadPreview] image of the same
     * wallpaper, if any. Returns `null` only when WallpaperManager cannot provide an image.
     */
    suspend fun load(context: Context, sharp: ImageBitmap? = null): GlassSource? = withContext(Dispatchers.Default) {
        val small = render(context, DOWNSCALE, SATURATION) ?: return@withContext null
        val pixels = boxBlur(small, RADIUS, passes = 3)
        val luminance = LuminanceMap.fromArgb(pixels, small.width, small.height)
        // Build the shader body from the exact same preview bitmap used by the refracting rim.
        // Re-reading WallpaperManager here can return a different frame/image on vendor ROMs.
        val body = if (sharp != null && isLiquidGlassSupported(Build.VERSION.SDK_INT)) {
            renderBodyFromSharp(sharp)
        } else null
        GlassSource(small.asImageBitmap(), DOWNSCALE, sharp, PREVIEW_DOWNSCALE, luminance, body)
    }

    /**
     * Sharp wallpaper as it looks on the home screen, [downscale] times smaller.
     * Used by home backdrop blur and the live preview in settings. `null` when not readable.
     */
    suspend fun loadPreview(context: Context, downscale: Int = PREVIEW_DOWNSCALE): ImageBitmap? = withContext(Dispatchers.Default) {
        render(context, downscale, saturation = 1f)?.asImageBitmap()
    }

    /**
     * The wallpaper at full screen resolution, for the moving wallpaper. `null` when it is not
     * provided by WallpaperManager or too big for memory.
     */
    suspend fun loadFull(context: Context): ImageBitmap? = withContext(Dispatchers.Default) {
        runCatching { render(context, 1, saturation = 1f)?.asImageBitmap() }.getOrNull()
    }

    /**
     * Glass source made from a real screenshot of what is behind the shade (app, game, home...), so
     * Liquid / Frosted glass over other apps refracts the live content instead of the static wallpaper.
     * Blocking: call it from a worker thread. [screen] is a software ARGB_8888 bitmap of the whole display.
     */
    fun fromScreenshot(screen: Bitmap, deepFrost: Boolean = false): GlassSource? = runCatching {
        val sw = screen.width.coerceAtLeast(1)
        val sh = screen.height.coerceAtLeast(1)
        val sharpBmp = Bitmap.createScaledBitmap(screen, (sw / PREVIEW_DOWNSCALE).coerceAtLeast(1), (sh / PREVIEW_DOWNSCALE).coerceAtLeast(1), true)
            .copy(Bitmap.Config.ARGB_8888, true)
        val small = Bitmap.createScaledBitmap(screen, (sw / DOWNSCALE).coerceAtLeast(1), (sh / DOWNSCALE).coerceAtLeast(1), true)
            .copy(Bitmap.Config.ARGB_8888, true)
        val pixels = boxBlur(small, RADIUS, passes = 3)
        val luminance = LuminanceMap.fromArgb(pixels, small.width, small.height)
        val sharp = sharpBmp.asImageBitmap()
        val body = if (isLiquidGlassSupported(Build.VERSION.SDK_INT)) {
            if (deepFrost) renderBodyFromSharp(sharp, CC_FROST_RADIUS, 256)?.let { punchBody(it) } else renderBodyFromSharp(sharp)
        } else null
        // Control Center (deepFrost): the rim refracts the SAME blurred picture as the body, so nothing behind a tile is
        // ever see-through or recognisable, not even at the edge of the lens.
        val rim = if (deepFrost && body != null) body else sharp
        GlassSource(small.asImageBitmap(), DOWNSCALE, rim, PREVIEW_DOWNSCALE, luminance, body)
    }.getOrNull()

    /**
     * Same picture, but the flat middle of Liquid glass is the fully blurred copy (no sharp wallpaper mixed in).
     * Used by the Control Center: tile interiors stay blurred like Frosted glass, while the rim of Liquid glass keeps
     * its sharp refraction and shine. Blocking: call it from a worker thread.
     */
    fun deepFrost(source: GlassSource): GlassSource {
        val sharp = source.sharp ?: return source
        if (!isLiquidGlassSupported(Build.VERSION.SDK_INT)) return source
        val body = renderBodyFromSharp(sharp, CC_FROST_RADIUS, 256)?.let { punchBody(it) } ?: return source
        return GlassSource(source.image, source.downscale, body, source.sharpDownscale, source.luminance, body)
    }

    /**
     * Fully blurred copy of [sharp] (same size) to be the body of Liquid glass on the Lock Screen and the
     * Notification Center. Blocking: call it from a worker thread.
     */
    fun liquidBody(sharp: ImageBitmap): ImageBitmap? = renderBodyFromSharp(sharp)

    /** Build the Liquid body from the same wallpaper frame as [sharp], avoiding a second
     * WallpaperManager read that may disagree or fail on vendor-specific implementations. */
    private fun renderBodyFromSharp(
        sharp: ImageBitmap,
        radius: Int = FROST_RADIUS,
        mix: Int = 256, // fully blurred body: the user's blur strength decides how much of it shows
    ): ImageBitmap? = runCatching {
        val bitmap = sharp.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, true) ?: return null
        val w = bitmap.width
        val h = bitmap.height
        val original = IntArray(w * h)
        bitmap.getPixels(original, 0, w, 0, 0, w, h)
        val blurred = boxBlur(bitmap, radius, passes = 3)
        val t = mix.coerceIn(0, 256)
        for (i in blurred.indices) blurred[i] = mixArgb(original[i], blurred[i], t)
        bitmap.setPixels(blurred, 0, w, 0, 0, w, h)
        bitmap.asImageBitmap()
    }.getOrNull()

    /**
     * GlassTileView's backdrop colour: saturation 1.8 then brightness x1.22 (ColorMatrix, same numbers as the source file),
     * baked into the blurred body once, so every Control Center tile shows the vivid, brighter frosted picture.
     */
    private fun punchBody(body: ImageBitmap): ImageBitmap = runCatching {
        val src = body.asAndroidBitmap()
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val cm = android.graphics.ColorMatrix().apply { setSaturation(CC_SATURATION) }
        val b = CC_BRIGHTNESS
        cm.postConcat(android.graphics.ColorMatrix(floatArrayOf(b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, b, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = android.graphics.ColorMatrixColorFilter(cm)
        }
        android.graphics.Canvas(out).drawBitmap(src, 0f, 0f, paint)
        out.asImageBitmap()
    }.getOrDefault(body)

    private const val CC_SATURATION = 1.8f
    private const val CC_BRIGHTNESS = 1.22f

    /** a + (b - a) × t / 256 per channel. */
    private fun mixArgb(a: Int, b: Int, t: Int): Int {
        var out = 0
        for (shift in 0..24 step 8) {
            val ca = (a ushr shift) and 0xFF
            val cb = (b ushr shift) and 0xFF
            out = out or ((ca + ((cb - ca) * t shr 8)) shl shift)
        }
        return out
    }

    /**
     * Reads the current wallpaper with every route the platform offers, newest first, and logs
     * the reason when none works instead of failing silently (the glass then stays Frosted).
     */
    private fun readWallpaper(context: Context): Drawable? {
        appContext = context.applicationContext
        val manager = WallpaperManager.getInstance(context)
        val failures = mutableListOf<String>()

        // Route A: file-descriptor API. Some OEM WallpaperManager implementations expose
        // the wallpaper through this route even when drawable/peekDrawable are blocked.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            var descriptor: ParcelFileDescriptor? = null
            try {
                descriptor = manager.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)
                if (descriptor != null) {
                    val bitmap = descriptor.use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) }
                    if (bitmap != null) return BitmapDrawable(context.resources, bitmap).toSoftwareDrawable(context)
                    failures += "getWallpaperFile: bitmap decode returned null"
                } else {
                    failures += "getWallpaperFile: no system wallpaper descriptor"
                }
            } catch (e: SecurityException) {
                failures += "getWallpaperFile: SecurityException ${e.message}"
                runCatching { descriptor?.close() }
            } catch (e: Throwable) {
                failures += "getWallpaperFile: ${e.javaClass.simpleName} ${e.message}"
                runCatching { descriptor?.close() }
            }
        }

        // Route B/C: public drawable APIs. Keep both because OEM builds differ.
        val attempts = listOf<Pair<String, () -> Drawable?>>(
            "drawable" to { manager.drawable },
            "peekDrawable" to { manager.peekDrawable() },
        )
        for ((name, read) in attempts) {
            try {
                val d = read()
                if (d == null) {
                    failures += "$name: returned null"
                    continue
                }
                return d.toSoftwareDrawable(context)
            } catch (e: SecurityException) {
                failures += "$name: SecurityException ${e.message}"
            } catch (e: Throwable) {
                failures += "$name: ${e.javaClass.simpleName} ${e.message}"
            }
        }
        // Our own factory wallpaper is readable without any permission: use the bundled copy while it is still in place.
        FactoryWallpaper.drawableIfCurrent(context)?.let { return it }
        lastFailure = failures.joinToString(" | ").ifEmpty {
            "WallpaperManager returned no system wallpaper (live wallpaper or vendor restriction)"
        }
        Log.w(GLASS_TAG, "Wallpaper unreadable on API ${Build.VERSION.SDK_INT}: $lastFailure")
        return null
    }

    /** Some platform builds hand out HARDWARE bitmaps, which a software Canvas refuses to draw. */
    private fun Drawable.toSoftwareDrawable(context: Context): Drawable {
        val bitmap = (this as? BitmapDrawable)?.bitmap ?: return this
        if (bitmap.config != Bitmap.Config.HARDWARE) return this
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return this
        return BitmapDrawable(context.resources, copy)
    }

    /** Draws the wallpaper center-cropped to the screen, like the system does, [downscale] times smaller. */
    private fun render(context: Context, downscale: Int, saturation: Float): Bitmap? {
        val drawable = readWallpaper(context) ?: return null
        loadedOnce = true
        lastFailure = null

        val metrics = context.getSystemService(WindowManager::class.java)
        val screen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            metrics.maximumWindowMetrics.bounds
        } else {
            android.graphics.Rect(0, 0,
                context.resources.displayMetrics.widthPixels,
                context.resources.displayMetrics.heightPixels)
        }
        val sw = screen.width().coerceAtLeast(1)
        val sh = screen.height().coerceAtLeast(1)
        val ww = drawable.intrinsicWidth.takeIf { it > 0 } ?: sw
        val wh = drawable.intrinsicHeight.takeIf { it > 0 } ?: sh

        val outW = (sw / downscale).coerceAtLeast(1)
        val outH = (sh / downscale).coerceAtLeast(1)
        val scale = max(sw.toFloat() / ww, sh.toFloat() / wh) / downscale
        val dx = (outW - ww * scale) / 2f
        val dy = (outH - wh * scale) / 2f

        val small = createBitmap(outW, outH)
        Canvas(small).apply {
            translate(dx, dy)
            scale(scale, scale)
            drawable.setBounds(0, 0, ww, wh)
            if (saturation != 1f) {
                drawable.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
            }
            drawable.draw(this)
            drawable.colorFilter = null
        }
        return small
    }

    /**
     * Blurred copy of [src] made on the CPU (three box passes, radius in [src] pixels ~ gaussian sigma). Independent of
     * RenderEffect / window blur, so the result is blurred on every phone. Blocking: call it from a worker thread.
     *
     * The result is always fully opaque. A screenshot of one window has see-through holes where that window drew
     * nothing (bars, overlays, edges); blurring those as-is left them transparent, so the sharp app showed through at the
     * screen edges. Colours are blurred premultiplied, so a hole is filled with the blurred colours around it.
     */
    fun blurCopy(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            val r = ((p shr 16) and 0xFF) * a / 255
            val g = ((p shr 8) and 0xFF) * a / 255
            val b = (p and 0xFF) * a / 255
            px[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        if (radius > 0) blurPixels(px, w, h, radius, 3)
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            px[i] = if (a < 4) {
                0xFF111113.toInt()
            } else {
                val r = (((p shr 16) and 0xFF) * 255 / a).coerceAtMost(255)
                val g = (((p shr 8) and 0xFF) * 255 / a).coerceAtMost(255)
                val b = ((p and 0xFF) * 255 / a).coerceAtMost(255)
                (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    /** Three box blur passes approximate a gaussian. Cheap because the bitmap is tiny. Returns the blurred pixels. */
    private fun boxBlur(bitmap: Bitmap, radius: Int, passes: Int): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)
        blurPixels(src, w, h, radius, passes)
        bitmap.setPixels(src, 0, w, 0, 0, w, h)
        return src
    }

    /** In-place box blur of raw ARGB pixels (every channel averaged independently). */
    private fun blurPixels(src: IntArray, w: Int, h: Int, radius: Int, passes: Int) {
        val tmp = IntArray(w * h)
        repeat(passes) {
            blurLine(src, tmp, w, h, radius, horizontal = true)
            blurLine(tmp, src, w, h, radius, horizontal = false)
        }
    }

    private fun blurLine(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val div = 2 * r + 1
        for (line in 0 until lines) {
            fun idx(i: Int): Int {
                val c = i.coerceIn(0, len - 1)
                return if (horizontal) line * w + c else c * w + line
            }
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val p = input[idx(i)]
                sa += p ushr 24; sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF
            }
            for (i in 0 until len) {
                output[idx(i)] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = input[idx(i + r + 1)]
                val rem = input[idx(i - r)]
                sa += (add ushr 24) - (rem ushr 24)
                sr += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
                sb += (add and 0xFF) - (rem and 0xFF)
            }
        }
    }
}
