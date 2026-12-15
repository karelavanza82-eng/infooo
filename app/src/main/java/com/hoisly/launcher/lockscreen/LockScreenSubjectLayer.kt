package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A transparent PNG the user picks (usually the subject of the wallpaper, cut out, with a transparent
 * background). It is drawn in FRONT of the clock, in the clock's rectangle, so the digits pass behind it,
 * and it stays where it is while the lock screen is swiped up (it does not follow the sheet and fades out as soon as the sheet is pulled up).
 *
 * The PNG should be exported from the same picture as the wallpaper (same proportions): it is laid over
 * the screen exactly like the wallpaper is (center-crop), so the subject lines up with the wallpaper.
 */
object LockSubjectLayer {
    /** Bumped whenever the picked image changes, so the lock screen reloads it. */
    val version = MutableStateFlow(0)
    private const val MAX_SIDE = 2048

    private fun file(context: Context) = File(context.applicationContext.filesDir, "lock_subject_layer.png")

    fun exists(context: Context): Boolean = file(context).exists()

    /** Copies the picked image into the app's storage (downscaled if huge). Returns false if it can't be read. */
    suspend fun import(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    /** Saves an already-cut-out bitmap (same proportions as the wallpaper) as the depth layer. */
    suspend fun save(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    fun remove(context: Context) {
        file(context).delete()
        version.value = version.value + 1
    }

    suspend fun load(context: Context): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = file(context)
        if (!f.exists()) null else runCatching { BitmapFactory.decodeFile(f.path)?.let { SubjectSolidify.hardenAlpha(it) }?.asImageBitmap() }.getOrNull()
    }
}

/** The picked transparent layer, or null when there is none. */
@Composable
fun rememberSubjectLayer(): State<ImageBitmap?> {
    val context = LocalContext.current
    val v by LockSubjectLayer.version.collectAsState()
    return produceState<ImageBitmap?>(initialValue = null, v) { value = LockSubjectLayer.load(context) }
}

/**
 * Draws [layer] over the screen like the wallpaper (center-crop) but only inside [clipBounds], the clock's
 * rectangle in screen pixels. It is a sibling of the lock sheet, so it does not move when the sheet is pulled up.
 */
@Composable
fun SubjectLayerForeground(layer: ImageBitmap, clipBounds: Rect, alpha: Float, offsetY: Float = 0f, modifier: Modifier = Modifier.fillMaxSize()) {
    Spacer(
        modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                this.alpha = alpha
                translationY = offsetY
            }
            .drawWithContent {
                if (clipBounds.isEmpty || alpha <= 0.01f) return@drawWithContent
                val scale = max(size.width / layer.width, size.height / layer.height)
                val dstW = (layer.width * scale).roundToInt()
                val dstH = (layer.height * scale).roundToInt()
                // From the very top of the screen down to the bottom of the clock, full width. The picture is drawn
                // exactly as it is: fully solid, no fade, no softening.
                // A little below the clock's box: the bevel / shadow of the digits reaches past their layout bounds,
                // and without this margin a thin line of the clock stays visible under the fog.
                val clipBottom = (clipBounds.bottom + 10.dp.toPx()).coerceIn(0f, size.height)
                clipRect(0f, 0f, size.width, clipBottom) {
                    drawImage(
                        layer,
                        dstOffset = IntOffset(((size.width - dstW) / 2f).roundToInt(), ((size.height - dstH) / 2f).roundToInt()),
                        dstSize = IntSize(dstW, dstH),
                    )
                    // Same dimming the lock screen puts over the wallpaper (only where the PNG has pixels), so the
                    // subject matches the wallpaper underneath.
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f)),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
            },
    )
}


/** Makes a subject mask fully solid: no holes, no thin see-through gaps, nothing translucent under the subject. */
object SubjectSolidify {
    /** Edits [solid] in place (row-major, [w] x [h]). */
    fun close(solid: BooleanArray, w: Int, h: Int) {
        if (w <= 0 || h <= 0 || solid.size < w * h) return
        // 1. Horizontal gaps (mist between rock faces) up to ~14% of the width.
        val maxGap = (w * 0.14f).toInt().coerceAtLeast(4)
        for (y in 0 until h) {
            var last = -1
            val row = y * w
            for (x in 0 until w) {
                if (solid[row + x]) {
                    if (last >= 0 && x - last - 1 in 1..maxGap) for (k in last + 1 until x) solid[row + k] = true
                    last = x
                }
            }
        }
        // 2. Everything under the subject's top edge is subject: a mountain does not get see-through toward its foot.
        for (x in 0 until w) {
            var seen = false
            for (y in 0 until h) {
                val i = y * w + x
                if (solid[i]) seen = true else if (seen) solid[i] = true
            }
        }
        // 3. Enclosed holes: flood the background from the borders, whatever is not reached becomes solid.
        val reach = BooleanArray(w * h)
        val stack = IntArray(w * h)
        var sp = 0
        fun push(i: Int) { if (!solid[i] && !reach[i]) { reach[i] = true; stack[sp++] = i } }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (sp > 0) {
            val i = stack[--sp]
            val x = i % w
            val y = i / w
            if (x > 0) push(i - 1)
            if (x < w - 1) push(i + 1)
            if (y > 0) push(i - w)
            if (y < h - 1) push(i + w)
        }
        for (i in 0 until w * h) if (!solid[i] && !reach[i]) solid[i] = true
    }

    /**
     * Fog / cloud / mist hugging the subject is usually left out of the cut-out. Grows [solid] outwards from the subject
     * through pale, low-saturation pixels of [pixels] (ARGB of the wallpaper), at most ~13% of the width, so the mist
     * becomes part of the subject and the clock can no longer show through it.
     */
    fun growFog(solid: BooleanArray, pixels: IntArray, w: Int, h: Int) {
        if (w <= 0 || h <= 0 || solid.size < w * h || pixels.size < w * h) return
        val maxDist = (w * 0.13f).toInt().coerceAtLeast(4)
        fun fog(c: Int): Boolean {
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val mx = maxOf(r, maxOf(g, b))
            val mn = minOf(r, minOf(g, b))
            if (mx < 155) return false
            return (mx - mn).toFloat() / mx < 0.28f
        }
        val dist = IntArray(w * h) { if (solid[it]) 0 else -1 }
        var queue = IntArray(w * h)
        var head = 0
        var tail = 0
        for (i in 0 until w * h) if (solid[i]) queue[tail++] = i
        while (head < tail) {
            val i = queue[head++]
            val d = dist[i]
            if (d >= maxDist) continue
            val x = i % w
            val y = i / w
            fun visit(j: Int) {
                if (dist[j] == -1 && fog(pixels[j])) {
                    dist[j] = d + 1
                    solid[j] = true
                    queue[tail++] = j
                }
            }
            if (x > 0) visit(i - 1)
            if (x < w - 1) visit(i + 1)
            if (y > 0) visit(i - w)
            if (y < h - 1) visit(i + w)
        }
    }

    /** For a PNG picked by hand: every pixel that is even slightly visible becomes fully opaque. */
    fun hardenAlpha(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val a = px[i] ushr 24
            px[i] = if (a >= 12) (px[i] and 0x00FFFFFF) or (0xFF shl 24) else 0
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}


/**
 * Automatic subject cut-out for the depth effect: the wallpaper's foreground (person, car, mountain...) is separated
 * on the device by Google's subject segmentation and stored as the depth layer, so the user never has to cut anything
 * out by hand. The result has the same proportions as the wallpaper, so it lines up exactly.
 */
object LockSubjectCutout {
    /** Short description of the last failure, shown in the depth tile so it can be reported. */
    @Volatile var lastError: String = ""

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }

    suspend fun generate(context: Context, wallpaper: Bitmap): Boolean = withContext(Dispatchers.Default) {
        lastError = ""
        runCatching {
            val soft = if (wallpaper.config == Bitmap.Config.ARGB_8888 && !wallpaper.isRecycled) wallpaper
            else wallpaper.copy(Bitmap.Config.ARGB_8888, false)
            val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
            try {
                // A side-loaded APK does not get the model from the Play Store: ask Google Play services to download
                // it now (needs internet once) and wait for it, otherwise process() fails with "module not downloaded".
                runCatching {
                    val installer = com.google.android.gms.common.moduleinstall.ModuleInstall.getClient(context)
                    val available = installer.areModulesAvailable(segmenter).awaitResult()
                    if (!available.areModulesAvailable()) {
                        installer.installModules(
                            com.google.android.gms.common.moduleinstall.ModuleInstallRequest.newBuilder().addApi(segmenter).build(),
                        ).awaitResult()
                    }
                }.onFailure { lastError = "unduh model: ${it.message ?: it::class.java.simpleName}" }
                val result = segmenter.process(InputImage.fromBitmap(soft, 0)).awaitResult()
                val foreground = result.foregroundBitmap
                if (foreground == null) { lastError = "tidak ada objek terdeteksi"; return@runCatching false }
                LockSubjectLayer.save(context, foreground)
            } finally {
                segmenter.close()
            }
        }.getOrElse {
            lastError = (it.message ?: it::class.java.simpleName).take(90)
            false
        }
    }
}
