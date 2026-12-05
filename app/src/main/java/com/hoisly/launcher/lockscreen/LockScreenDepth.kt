package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.google.android.gms.common.api.OptionalModuleApi
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * iOS "Depth Effect" for the lock-screen clock: the main subject of the wallpaper (a person, a car, a pet...)
 * is cut out of the picture and drawn again IN FRONT of the clock, so the digits look like they pass behind it.
 *
 * Nothing is moved or hidden permanently: the clock is drawn as usual, then the cut-out copy of the
 * wallpaper is laid over the clock's own rectangle only. Where the wallpaper has no clear subject, or
 * the subject does not reach the clock, the overlay is empty and nothing changes.
 *
 * The cut-out comes from ML Kit's on-device subject segmentation (Google Play services). It is computed once
 * per wallpaper in the background and then cached in memory and on disk, so the lock screen is never delayed.
 * If the model is not available (no Google Play services, no internet for the first download) the effect
 * quietly stays off.
 */
object DepthMask {
    private const val MAX_SIDE = 640
    /** Human-readable state of the last attempt, shown in the lock-screen editor to find out why the effect is off. */
    val status = MutableStateFlow("Belum dicoba")
    @Volatile private var memoryKey: Long = 0L
    @Volatile private var memoryMask: ImageBitmap? = null

    /** The subject mask of [wallpaper] (alpha = how much a pixel belongs to the subject), or null. Off the main thread. */
    suspend fun maskFor(context: Context, wallpaper: ImageBitmap): ImageBitmap? = withContext(Dispatchers.Default) {
        status.value = "Menghitung objek wallpaper..."
        runCatching {
            val source = wallpaper.asAndroidBitmap().let {
                if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it
            }
            val key = fingerprint(source)
            if (memoryKey == key) memoryMask?.let { status.value = "Siap: objek wallpaper terdeteksi"; return@runCatching it }
            val file = File(context.applicationContext.cacheDir, "lock_depth_$key.png")
            if (file.exists()) {
                BitmapFactory.decodeFile(file.path)?.asImageBitmap()?.let {
                    memoryKey = key; memoryMask = it
                    status.value = "Siap: objek wallpaper terdeteksi"
                    return@runCatching it
                }
            }
            val mask = segment(context.applicationContext, source) ?: return@runCatching null
            runCatching { file.outputStream().use { mask.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            // Keep only the latest mask on disk.
            context.applicationContext.cacheDir.listFiles { f -> f.name.startsWith("lock_depth_") && f != file }?.forEach { it.delete() }
            status.value = "Siap: objek wallpaper terdeteksi"
            mask.asImageBitmap().also { memoryKey = key; memoryMask = it }
        }.onFailure { status.value = "Gagal: ${it.javaClass.simpleName} ${it.message.orEmpty().take(220)}" }.getOrNull()
    }

    /** Cheap identity of a bitmap's content: size plus a grid of sampled pixels. */
    private fun fingerprint(bitmap: Bitmap): Long {
        var hash = bitmap.width * 31L + bitmap.height
        val steps = 12
        for (iy in 1..steps) for (ix in 1..steps) {
            val x = (bitmap.width * ix / (steps + 1)).coerceIn(0, bitmap.width - 1)
            val y = (bitmap.height * iy / (steps + 1)).coerceIn(0, bitmap.height - 1)
            hash = hash * 1_000_003L + bitmap.getPixel(x, y)
        }
        return hash
    }

    /**
     * The subject-segmentation model is an optional Google Play services module. Apps installed outside the Play Store
     * (sideloaded APKs) never get it from the manifest hint, and using the segmenter without it crashes inside Play
     * services (NullPointerException). So ask Play services to install it first and wait until it is ready.
     */
    private suspend fun ensureModel(context: Context, api: OptionalModuleApi): Boolean {
        val client = ModuleInstall.getClient(context)
        val available = suspendCancellableCoroutine<Boolean> { cont ->
            client.areModulesAvailable(api)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it.areModulesAvailable()) }
                .addOnFailureListener { if (cont.isActive) cont.resume(true) } // cannot check: just try
        }
        if (available) return true
        status.value = "Mengunduh model objek (butuh internet)..."
        return withTimeoutOrNull(180_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val listener = object : InstallStatusListener {
                    override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                        when (update.installState) {
                            ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                                client.unregisterListener(this)
                                if (cont.isActive) cont.resume(true)
                            }
                            ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                            ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                                client.unregisterListener(this)
                                status.value = "Gagal mengunduh model (kode ${update.errorCode})"
                                if (cont.isActive) cont.resume(false)
                            }
                            else -> {
                                // Live progress, so the status line shows that the download is really running.
                                val info = update.progressInfo
                                val total = info?.totalBytesToDownload ?: 0L
                                val label = when (update.installState) {
                                    ModuleInstallStatusUpdate.InstallState.STATE_PENDING -> "Menunggu giliran unduh..."
                                    ModuleInstallStatusUpdate.InstallState.STATE_INSTALLING -> "Memasang model..."
                                    ModuleInstallStatusUpdate.InstallState.STATE_DOWNLOAD_PAUSED -> "Unduhan terjeda (cek internet / Wi-Fi)"
                                    else -> "Mengunduh model objek"
                                }
                                status.value = if (total > 0L) {
                                    val done = info?.bytesDownloaded ?: 0L
                                    "$label: ${(done * 100 / total).toInt()}% (${done / 1024} / ${total / 1024} KB)"
                                } else "$label..."
                            }
                        }
                    }
                }
                val request = ModuleInstallRequest.newBuilder().addApi(api).setListener(listener).build()
                client.installModules(request)
                    .addOnSuccessListener { r ->
                        if (r.areModulesAlreadyInstalled()) { client.unregisterListener(listener); if (cont.isActive) cont.resume(true) }
                    }
                    .addOnFailureListener { e ->
                        client.unregisterListener(listener)
                        status.value = "Gagal minta unduh model: ${e.message.orEmpty().take(120)}"
                        if (cont.isActive) cont.resume(false)
                    }
                cont.invokeOnCancellation { client.unregisterListener(listener) }
            }
        } ?: run { status.value = "Unduh model terlalu lama (timeout 3 menit)"; false }
    }

    private suspend fun segment(context: Context, source: Bitmap): Bitmap? {
        val scale = MAX_SIDE / max(source.width, source.height).toFloat()
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(source, (source.width * scale).roundToInt().coerceAtLeast(1), (source.height * scale).roundToInt().coerceAtLeast(1), true)
        } else source.copy(Bitmap.Config.ARGB_8888, false)
        val options = SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build()
        val segmenter = SubjectSegmentation.getClient(options)
        return try {
            if (!ensureModel(context, segmenter)) return null // status already set
            status.value = "Menghitung objek wallpaper..."
            val confidence = suspendCancellableCoroutine<java.nio.FloatBuffer?> { cont ->
                segmenter.process(InputImage.fromBitmap(small, 0))
                    .addOnSuccessListener { result -> if (cont.isActive) cont.resume(result.foregroundConfidenceMask) }
                    .addOnFailureListener { e -> status.value = "Gagal memuat model: ${e.message.orEmpty().take(90)}"; if (cont.isActive) cont.resume(null) }
                    .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
            } ?: return null // status already set by the failure listener
            val w = small.width
            val h = small.height
            if (confidence.capacity() < w * h) return null
            confidence.rewind()
            val pixels = IntArray(w * h)
            var covered = 0
            for (i in 0 until w * h) {
                val c = confidence.get(i)
                // Sharpen the soft edge a little so the cut-out has a clean outline.
                val t = ((c - 0.35f) / 0.30f).coerceIn(0f, 1f)
                val a = (t * t * (3f - 2f * t) * 255f).roundToInt()
                if (a > 128) covered++
                pixels[i] = a shl 24
            }
            // No real subject (or the whole picture is "subject"): leave the clock alone.
            val share = covered / (w * h).toFloat()
            if (share < 0.01f || share > 0.90f) {
                status.value = "Tidak ada objek yang jelas di wallpaper (${(share * 100).roundToInt()}% terdeteksi)"
                return null
            }
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        } finally {
            segmenter.close()
        }
    }
}

/** The subject mask of the current lock-screen wallpaper; null while it is being computed or when the effect is off. */
@Composable
fun rememberDepthMask(wallpaper: ImageBitmap?, enabled: Boolean): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(initialValue = null, wallpaper, enabled) {
        value = if (enabled && wallpaper != null) DepthMask.maskFor(context, wallpaper) else null
    }
}

/**
 * Draws the subject of [wallpaper] again, on top of the clock. It fills the whole screen like the wallpaper
 * (ContentScale.Crop) but only inside [clipBounds] (the clock's rectangle in screen pixels), and with the same
 * top dimming as the lock screen, so it joins the picture underneath without a seam.
 */
@Composable
fun DepthForeground(
    wallpaper: ImageBitmap,
    mask: ImageBitmap,
    clipBounds: Rect,
    alpha: Float,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    Spacer(
        modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                this.alpha = alpha
            }
            .drawWithContent {
                if (clipBounds.isEmpty || alpha <= 0.01f) return@drawWithContent
                val scale = max(size.width / wallpaper.width, size.height / wallpaper.height)
                val dstW = (wallpaper.width * scale).roundToInt()
                val dstH = (wallpaper.height * scale).roundToInt()
                val dstOffset = IntOffset(((size.width - dstW) / 2f).roundToInt(), ((size.height - dstH) / 2f).roundToInt())
                val dstSize = IntSize(dstW, dstH)
                clipRect(clipBounds.left, clipBounds.top, clipBounds.right, clipBounds.bottom) {
                    drawImage(wallpaper, dstOffset = dstOffset, dstSize = dstSize)
                    // The lock screen dims the top of the wallpaper a little; do the same so the subject matches.
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = .16f), .30f to Color.Transparent, .72f to Color.Transparent, 1f to Color.Black.copy(alpha = .30f)),
                    )
                    // Keep only the subject.
                    drawImage(mask, dstOffset = dstOffset, dstSize = dstSize, blendMode = BlendMode.DstIn)
                }
            },
    )
}
