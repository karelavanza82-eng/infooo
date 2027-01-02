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
import kotlinx.coroutines.delay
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
    /** Last loaded layer, shown at once when the screen is rebuilt. */
    @Volatile var cached: ImageBitmap? = null
    private const val MAX_SIDE = 2048
    private const val MANUAL_KEY = "manual"

    private fun file(context: Context) = File(context.applicationContext.filesDir, "lock_subject_layer.png")
    private fun keyFile(context: Context) = File(context.applicationContext.filesDir, "lock_subject_layer.key")

    fun exists(context: Context): Boolean = file(context).exists()

    /** A hand-picked PNG is never regenerated; an automatic cut-out must match the CURRENT wallpaper. */
    fun isCurrent(context: Context, key: String): Boolean {
        if (!file(context).exists()) return false
        val stored = runCatching { keyFile(context).readText() }.getOrDefault("")
        return stored == MANUAL_KEY || samePicture(stored, key)
    }

    /** Cheap fingerprint of a wallpaper (shape + a 12x12 colour sample), compared with tolerance by [samePicture]. */
    fun fingerprint(src: Bitmap): String {
        val soft = if (src.config == Bitmap.Config.ARGB_8888 && !src.isRecycled) src else src.copy(Bitmap.Config.ARGB_8888, false)
        val tiny = Bitmap.createScaledBitmap(soft, 12, 12, true)
        val px = IntArray(12 * 12)
        tiny.getPixels(px, 0, 12, 0, 0, 12, 12)
        if (tiny !== soft) tiny.recycle()
        val sample = px.joinToString("") { "%06x".format(it and 0xFFFFFF) }
        return "v5:${(src.width * 100) / src.height.coerceAtLeast(1)}:$sample"
    }

    /** True when both keys are the same picture, even if it was decoded at another size or slightly differently. */
    fun samePicture(a: String, b: String): Boolean {
        val x = a.split(':'); val y = b.split(':')
        if (x.size != 3 || y.size != 3 || x[0] != "v5" || y[0] != "v5" || x[2].length != y[2].length) return false
        val shape = (x[1].toIntOrNull() ?: return false) - (y[1].toIntOrNull() ?: return false)
        if (kotlin.math.abs(shape) > 2) return false
        var diff = 0
        for (i in x[2].indices step 2) diff += kotlin.math.abs(x[2].substring(i, i + 2).toInt(16) - y[2].substring(i, i + 2).toInt(16))
        return diff / (x[2].length / 2) < 14
    }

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
            keyFile(context).writeText(MANUAL_KEY)
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    /** Saves an already-cut-out bitmap (same proportions as the wallpaper) as the depth layer. */
    suspend fun save(context: Context, bitmap: Bitmap, key: String = ""): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            keyFile(context).writeText(key)
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    fun remove(context: Context) {
        file(context).delete()
        keyFile(context).delete()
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
    val stored = produceState<ImageBitmap?>(initialValue = LockSubjectLayer.cached, v) { value = LockSubjectLayer.load(context).also { LockSubjectLayer.cached = it } }
    return androidx.compose.runtime.rememberUpdatedState(HoislyWaves.live?.second?.takeIf { stored.value != null } ?: stored.value)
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

    /** Fills only SMALL enclosed holes and drops tiny specks; real gaps around the subject stay open. */
    fun clean(solid: BooleanArray, w: Int, h: Int) {
        flipSmall(solid, w, h, value = false, maxArea = w * h / 200, keepBorder = true)
        flipSmall(solid, w, h, value = true, maxArea = w * h / 1000, keepBorder = false)
    }

    private fun flipSmall(m: BooleanArray, w: Int, h: Int, value: Boolean, maxArea: Int, keepBorder: Boolean) {
        val seen = BooleanArray(w * h)
        val q = IntArray(w * h)
        for (start in 0 until w * h) {
            if (seen[start] || m[start] != value) continue
            var head = 0
            var tail = 0
            var border = false
            q[tail++] = start
            seen[start] = true
            while (head < tail) {
                val i = q[head++]
                val x = i % w
                val y = i / w
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) border = true
                fun visit(j: Int) { if (!seen[j] && m[j] == value) { seen[j] = true; q[tail++] = j } }
                if (x > 0) visit(i - 1)
                if (x < w - 1) visit(i + 1)
                if (y > 0) visit(i - w)
                if (y < h - 1) visit(i + w)
            }
            if (tail <= maxArea && !(keepBorder && border)) for (k in 0 until tail) m[q[k]] = !value
        }
    }

    /** Halving steps (each one an exact 2x2 average) before the last resize: thin highlight lines between layers survive. */
    private fun areaScale(src: Bitmap, w: Int, h: Int): Bitmap {
        var cur = src
        while (cur.width / 2 >= w && cur.height / 2 >= h) {
            val next = Bitmap.createScaledBitmap(cur, cur.width / 2, cur.height / 2, true)
            if (cur !== src) cur.recycle()
            cur = next
        }
        val out = Bitmap.createScaledBitmap(cur, w, h, true)
        if (cur !== src && cur !== out) cur.recycle()
        return out
    }

    private class Land(val mask: BooleanArray, val w: Int, val h: Int)

    /**
     * The FOREGROUND of layered wallpapers (mountains, skylines, and abstract ribbons / waves like the iOS ones): the smooth
     * "sky" is flooded from the top edge and stops at every edge (a ridge, the thin bright line along a ribbon), what is not
     * sky and reaches the bottom is foreground. Null when there is no clear sky. Works on a small copy of the picture.
     */
    private fun landLowRes(wallpaper: Bitmap): Land? {
        val w = 360
        val h = (wallpaper.height * w / wallpaper.width).coerceAtLeast(1)
        val small = areaScale(wallpaper, w, h)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        fun diff(a: Int, b: Int) = (kotlin.math.abs((a shr 16 and 255) - (b shr 16 and 255)) +
            kotlin.math.abs((a shr 8 and 255) - (b shr 8 and 255)) + kotlin.math.abs((a and 255) - (b and 255))) / 3
        val sky = BooleanArray(w * h)
        val q = IntArray(w * h)
        var tail = 0
        for (x in 0 until w) { sky[x] = true; q[tail++] = x }
        var head = 0
        while (head < tail) {
            val i = q[head++]
            val x = i % w
            val y = i / w
            fun visit(j: Int) { if (!sky[j] && diff(px[i], px[j]) <= 6) { sky[j] = true; q[tail++] = j } }
            if (x > 0) visit(i - 1)
            if (x < w - 1) visit(i + 1)
            if (y < h - 1) visit(i + w)
            if (y > 0) visit(i - w)
        }
        if (tail.toFloat() / (w * h) !in 0.12f..0.75f) return null
        val land = BooleanArray(w * h)
        head = 0
        tail = 0
        for (i in w * (h - 1) until w * h) if (!sky[i]) { land[i] = true; q[tail++] = i }
        while (head < tail) {
            val i = q[head++]
            val x = i % w
            val y = i / w
            fun visit(j: Int) { if (!land[j] && !sky[j]) { land[j] = true; q[tail++] = j } }
            if (x > 0) visit(i - 1)
            if (x < w - 1) visit(i + 1)
            if (y > 0) visit(i - w)
            if (y < h - 1) visit(i + w)
        }
        clean(land, w, h)
        return Land(land, w, h)
    }

    /** Hard full-resolution foreground mask (kept for callers that need a boolean). */
    fun skyline(wallpaper: Bitmap): BooleanArray? {
        val soft = skylineSoft(wallpaper) ?: return null
        return BooleanArray(soft.size) { soft[it] >= 0.5f }
    }

    /**
     * Foreground coverage 0..1 for every pixel of [wallpaper]. The mask is found on a small copy, smoothed, and enlarged with
     * bilinear filtering, so its edge is a smooth, anti-aliased curve (the old version enlarged it nearest-neighbour: a visibly
     * jagged, blocky boundary where the digits meet the foreground).
     */
    fun skylineSoft(wallpaper: Bitmap): FloatArray? {
        val low = landLowRes(wallpaper) ?: return null
        val w = low.w
        val h = low.h
        var a = FloatArray(w * h) { if (low.mask[it]) 1f else 0f }
        var b = FloatArray(w * h)
        // Two light 3x3 box passes round the stair-steps of the small grid without moving the edge by more than a pixel.
        repeat(2) {
            for (y in 0 until h) for (x in 0 until w) {
                var sum = 0f
                for (dy in -1..1) for (dx in -1..1) sum += a[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
                b[y * w + x] = sum / 9f
            }
            val t = a; a = b; b = t
        }
        val px = IntArray(w * h) { ((a[it] * 255f).toInt().coerceIn(0, 255) shl 24) or 0x00FFFFFF }
        val small = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        val fw = wallpaper.width
        val fh = wallpaper.height
        val big = Bitmap.createScaledBitmap(small, fw, fh, true)
        val out = IntArray(fw * fh)
        big.getPixels(out, 0, fw, 0, 0, fw, fh)
        if (big !== small) big.recycle()
        small.recycle()
        return FloatArray(fw * fh) { (out[it] ushr 24) / 255f }
    }

    /** Removes the faint halo and keeps the soft anti-aliased edge (no jagged or dirty outline). */
    fun hardenAlpha(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val a = px[i] ushr 24
            if (a < 40) px[i] = 0 else if (a > 215) px[i] = px[i] or (0xFF shl 24)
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
    private const val MODEL_WAIT_MS = 120_000L
    private const val MODEL_POLL_MS = 2_000L
    private const val MODEL_RETRIES = 30

    /** Short description of the last failure, shown in the depth tile so it can be reported. */
    @Volatile var lastError: String = ""

    /** What the depth tile shows while working: model check / download progress / cutting. Empty when idle. */
    val status = MutableStateFlow("")

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
    }


    /**
     * Turns ML Kit's confidence mask (plus the skyline for landscapes) into the depth layer, same size as the wallpaper.
     * The layer always uses the wallpaper's own colours, only the outline comes from the mask.
     */
    private fun buildLayer(wallpaper: Bitmap, mask: java.nio.FloatBuffer?): Bitmap? {
        val w = wallpaper.width
        val h = wallpaper.height
        val conf = FloatArray(w * h)
        if (mask != null) {
            mask.rewind()
            if (mask.remaining() >= w * h) mask.get(conf)
        }
        val ml = BooleanArray(w * h) { conf[it] >= 0.5f }
        // Layered wallpapers (mountains, ribbons, waves) are not a "subject" for ML Kit: ALWAYS add the foreground found from
        // the smooth sky, so the digits go behind it whatever ML Kit made of the picture.
        val land = SubjectSolidify.skylineSoft(wallpaper)
        SubjectSolidify.clean(ml, w, h)
        var count = 0
        for (i in 0 until w * h) if (ml[i] || (land != null && land[i] >= 0.5f)) count++
        val coverage = count.toFloat() / (w * h)
        if (coverage < 0.004f) { lastError = "objek tidak terdeteksi, pakai PNG manual di Pengaturan"; return null }
        if (coverage > 0.93f) { lastError = "objek menutupi seluruh layar, depth tidak berguna di wallpaper ini"; return null }
        val out = IntArray(w * h)
        wallpaper.getPixels(out, 0, w, 0, 0, w, h)
        for (i in out.indices) {
            val mlAlpha = if (!ml[i]) 0 else if (conf[i] >= 0.65f || conf[i] < 0.35f) 255
            else (((conf[i] - 0.35f) / 0.3f) * 255).toInt()
            // Foreground edge: a smooth ramp about one pixel wide, not a hard on/off step.
            val l = if (land == null) 0f else land[i]
            val t = ((l - 0.30f) / 0.40f).coerceIn(0f, 1f)
            val landAlpha = (t * t * (3f - 2f * t) * 255f).toInt()
            val alpha = maxOf(mlAlpha, landAlpha)
            out[i] = if (alpha == 0) 0 else (out[i] and 0x00FFFFFF) or (alpha shl 24)
        }
        // A cut-out that swallows the area of the clock (stripes, abstract art) hides the digits: refuse it.
        var hidden = 0
        val from = (h * 0.10f).toInt() * w
        val to = (h * 0.45f).toInt() * w
        for (i in from until to) if ((out[i] ushr 24) > 127) hidden++
        if (hidden > (to - from) * 0.65f) { lastError = "wallpaper ini menutupi angka jam, depth tidak cocok"; return null }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * [save] decides where the cut-out goes: null = the Lock Screen's depth layer, otherwise e.g. the Notification Center's
     * own layer (its wallpaper can be a different picture, so it needs its own cut-out).
     */
    suspend fun generate(
        context: Context,
        wallpaper: Bitmap,
        save: (suspend (Bitmap, String) -> Boolean)? = null,
    ): Boolean = withContext(Dispatchers.Default) {
        lastError = ""
        runCatching {
            val soft = if (wallpaper.config == Bitmap.Config.ARGB_8888 && !wallpaper.isRecycled) wallpaper
            else wallpaper.copy(Bitmap.Config.ARGB_8888, false)
            // Gelombang bawaan: ML Kit tidak mengenalinya, jadi pakai garis lipatan yang sudah diukur.
            if (HoislyWaves.isWave(context, soft)) {
                val layer = HoislyWaves.cut(soft)
                val key = LockSubjectLayer.fingerprint(soft)
                return@runCatching save?.invoke(layer, key) ?: LockSubjectLayer.save(context, layer, key)
            }
            val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build())
            try {
                // A side-loaded APK does not get the model from the Play Store: ask Google Play services to download it
                // (needs internet once). installModules() only says the request was ACCEPTED, the download goes on in the
                // background, so wait until the module is really available before calling process(); otherwise process()
                // fails with "Waiting for the subject segmentation optional module to be downloaded".
                var ready = false
                status.value = "Memeriksa model ML Kit…"
                runCatching {
                    val installer = com.google.android.gms.common.moduleinstall.ModuleInstall.getClient(context)
                    ready = installer.areModulesAvailable(segmenter).awaitResult().areModulesAvailable()
                    if (ready) {
                        status.value = "Model ML Kit sudah ada. Memotong objek…"
                    } else {
                        status.value = "Memulai unduh model ML Kit (perlu internet, sekali saja). Tunggu di layar ini."
                        val listener = com.google.android.gms.common.moduleinstall.InstallStatusListener { update ->
                            val info = update.progressInfo
                            val total = info?.totalBytesToDownload ?: 0L
                            val pct = if (total > 0L) ((info!!.bytesDownloaded * 100L) / total).toInt().coerceIn(0, 100) else -1
                            val mb = if (total > 0L) String.format(java.util.Locale.US, "%.1f / %.1f MB", info!!.bytesDownloaded / 1048576.0, total / 1048576.0) else ""
                            status.value = when (update.installState) {
                                com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_PENDING ->
                                    "Menunggu unduhan dimulai… (cek internet / Google Play services)"
                                com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_DOWNLOADING ->
                                    if (pct >= 0) "Mengunduh model ML Kit $pct% ($mb). Jangan tutup layar ini." else "Mengunduh model ML Kit… Jangan tutup layar ini."
                                com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_DOWNLOAD_PAUSED ->
                                    "Unduhan terjeda, sambungkan internet / Wi-Fi."
                                com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_INSTALLING ->
                                    "Unduhan selesai, memasang model…"
                                com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED ->
                                    "Model ML Kit selesai diunduh. Memotong objek…"
                                else -> status.value
                            }
                        }
                        installer.installModules(
                            com.google.android.gms.common.moduleinstall.ModuleInstallRequest.newBuilder().addApi(segmenter).setListener(listener).build(),
                        ).awaitResult()
                        var waited = 0L
                        while (!ready && waited < MODEL_WAIT_MS) {
                            delay(MODEL_POLL_MS)
                            waited += MODEL_POLL_MS
                            ready = installer.areModulesAvailable(segmenter).awaitResult().areModulesAvailable()
                        }
                    }
                }.onFailure { lastError = "unduh model gagal: ${it.message ?: it::class.java.simpleName}. Cek internet lalu ketuk lagi." }
                if (!ready && lastError.isBlank()) {
                    lastError = "model ML Kit belum selesai diunduh. Pastikan internet aktif (Google Play services harus ada), lalu ketuk Depth Effect lagi; unduhan dilanjutkan."
                    return@runCatching false
                }
                // Even when the module reports available, the first process() can still say "waiting": retry a few times.
                status.value = "Memotong objek dari wallpaper…"
                var result: com.google.mlkit.vision.segmentation.subject.SubjectSegmentationResult? = null
                var attempt = 0
                while (result == null) {
                    try {
                        result = segmenter.process(InputImage.fromBitmap(soft, 0)).awaitResult()
                    } catch (e: Exception) {
                        val waiting = e.message?.contains("optional module", ignoreCase = true) == true ||
                            e.message?.contains("Waiting for", ignoreCase = true) == true
                        if (!waiting || ++attempt > MODEL_RETRIES) throw e
                        delay(MODEL_POLL_MS)
                    }
                }
                val built = buildLayer(soft, result!!.foregroundConfidenceMask)
                    ?: run { if (lastError.isBlank()) lastError = "objek tidak terdeteksi jelas di wallpaper ini"; return@runCatching false }
                val key = LockSubjectLayer.fingerprint(soft)
                if (save != null) save(built, key) else LockSubjectLayer.save(context, built, key)
            } finally {
                status.value = ""
                segmenter.close()
            }
        }.getOrElse {
            lastError = (it.message ?: it::class.java.simpleName).take(90)
            false
        }
    }
}
