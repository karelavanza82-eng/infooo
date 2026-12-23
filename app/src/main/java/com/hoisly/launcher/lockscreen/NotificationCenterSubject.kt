package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Depth effect of the Notification Center (manual, like the Lock Screen one).
 *
 * The user cuts the subject out of the Notification Center wallpaper themselves (any other app) and picks the
 * transparent PNG here. Hoisly never removes a background: it only stores the PNG that was picked and draws it in
 * front of the clock ([SubjectLayerForeground]), so the digits pass behind the subject.
 *
 * It is independent from [LockSubjectLayer]: the Notification Center has its own wallpaper, and a cut-out of the
 * Lock Screen picture would not line up with it.
 */
object NotificationCenterSubject {
    enum class ImportResult { OK, UNREADABLE, NO_TRANSPARENCY }

    /** Bumped whenever the stored PNG changes, so the sheet reloads it. */
    val version = MutableStateFlow(0)
    /** True while an automatic cut-out is running (Home and the all-apps overlay both host the sheet: only one may cut at a time). */
    val busy = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Why the last automatic cut-out failed (shown in the Notification Center settings); empty when it worked. */
    val failure = MutableStateFlow("")
    /** Picture that could not be cut out, so it is not retried on every opening. */
    @Volatile var failedKey = ""
    private const val MAX_SIDE = 2048
    private const val PROBE_SIDE = 96
    private const val FILE = "notification_center_subject.png"

    private const val KEY_FILE = "notification_center_subject.key"
    private const val MANUAL_KEY = "manual"

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE)
    private fun keyFile(context: Context) = File(context.applicationContext.filesDir, KEY_FILE)

    /** A hand-picked PNG is never regenerated; an automatic cut-out must match the CURRENT Notification Center wallpaper. */
    fun isCurrent(context: Context, key: String): Boolean {
        if (!file(context).exists()) return false
        val stored = runCatching { keyFile(context).readText() }.getOrDefault("")
        return stored == MANUAL_KEY || LockSubjectLayer.samePicture(stored, key)
    }

    /** Saves an automatic cut-out (same proportions as the wallpaper it was made from). */
    suspend fun save(context: Context, bitmap: Bitmap, key: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            keyFile(context).writeText(key)
            version.value = version.value + 1
            true
        }.getOrDefault(false)
    }

    fun exists(context: Context): Boolean = file(context).exists()

    /** Copies the picked PNG into the app's storage (downscaled if huge). A picture without transparency is refused. */
    suspend fun import(context: Context, uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching ImportResult.UNREADABLE
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching ImportResult.UNREADABLE
            if (!bitmap.hasAlpha() || !subjectHasTransparency(probe(bitmap))) {
                // A JPEG / screenshot would cover the whole top of the sheet with a solid picture.
                bitmap.recycle()
                return@runCatching ImportResult.NO_TRANSPARENCY
            }
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            keyFile(context).writeText(MANUAL_KEY)
            version.value = version.value + 1
            ImportResult.OK
        }.getOrDefault(ImportResult.UNREADABLE)
    }

    fun remove(context: Context) {
        val had = file(context).delete()
        runCatching { keyFile(context).delete() }
        if (had) version.value = version.value + 1
    }

    suspend fun load(context: Context): ImageBitmap? = withContext(Dispatchers.IO) {
        val f = file(context)
        if (!f.exists()) null else runCatching { BitmapFactory.decodeFile(f.path)?.let { SubjectSolidify.hardenAlpha(it) }?.asImageBitmap() }.getOrNull()
    }

    /** A small copy of [bitmap] (at most [PROBE_SIDE] px on the long side) to look for transparent pixels cheaply. */
    private fun probe(bitmap: Bitmap): IntArray {
        val k = PROBE_SIDE.toFloat() / max(bitmap.width, bitmap.height)
        val w = (bitmap.width * k).toInt().coerceIn(1, bitmap.width)
        val h = (bitmap.height * k).toInt().coerceIn(1, bitmap.height)
        val small = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, false)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()
        return px
    }
}

/** True when at least one pixel (ARGB) is see-through, the same alpha limit [SubjectSolidify.hardenAlpha] uses. */
internal fun subjectHasTransparency(pixels: IntArray): Boolean = pixels.any { (it ushr 24) < 12 }

/**
 * The depth layer the Notification Center draws: its own PNG when one was picked. Without one, the Lock Screen's PNG is
 * used only while the sheet shows the same (Home / Lock) wallpaper, because then it still lines up. With an own
 * wallpaper and no own PNG there is no depth effect.
 */
@Composable
fun rememberNotificationCenterSubject(ownWallpaper: Boolean): State<ImageBitmap?> {
    val context = LocalContext.current
    val v by NotificationCenterSubject.version.collectAsState()
    val own = produceState<ImageBitmap?>(initialValue = null, v) { value = NotificationCenterSubject.load(context) }
    val shared = rememberSubjectLayer()
    return rememberUpdatedState(own.value ?: if (ownWallpaper) null else shared.value)
}
