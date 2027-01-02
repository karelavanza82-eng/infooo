package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.*
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/** Wallpaper gelombang bawaan (8 warna, lipatan sama persis) + transisi warna yang mengikuti jari. */
internal object HoislyWaves {
    private val ART = intArrayOf(
        R.drawable.hoisly_default_wallpaper, R.drawable.hoisly_wave_1, R.drawable.hoisly_wave_2, R.drawable.hoisly_wave_3,
        R.drawable.hoisly_wave_4, R.drawable.hoisly_wave_5, R.drawable.hoisly_wave_6, R.drawable.hoisly_wave_7,
    )

    var shown: ImageBitmap? = null
    private var old by mutableStateOf<ImageBitmap?>(null)
    private var next by mutableStateOf<ImageBitmap?>(null)
    private var oldFront by mutableStateOf<ImageBitmap?>(null)
    private var nextFront by mutableStateOf<ImageBitmap?>(null)
    /** Hanya dibaca saat menggambar: geser jari tidak memicu recomposition atau bikin bitmap baru. */
    private var progress by mutableFloatStateOf(0f)
    private var left by mutableStateOf(true)
    private var target = 0
    private var busy = false
    private var loading: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var backup: List<Pair<String, ByteArray?>>? = null
    private var backupIndex = 0
    private val files = listOf("lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key")

    val active: Boolean get() = old != null
    private val past by derivedStateOf { progress > 0.5f }
    /** Sumber kaca jam: pindah ke warna baru sekali saja, di tengah geseran. */
    val live: Pair<ImageBitmap, ImageBitmap>?
        get() {
            if (!past) return null
            return (next ?: return null) to (nextFront ?: return null)
        }

    /** Gambar lama + gambar baru bertopeng gradasi lembut, seluruhnya di GPU. */
    @Composable
    fun Reveal(front: Boolean) {
        val a = (if (front) oldFront else old) ?: return
        Image(a, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        val b = (if (front) nextFront else next) ?: return
        Image(
            b, null,
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val f = size.width * 0.9f
                    val p = progress
                    val x = if (left) size.width - p * (size.width + f) else p * (size.width + f) - f
                    val colors = listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black)
                    drawRect(Brush.horizontalGradient(if (left) colors else colors.reversed(), startX = x, endX = x + f), blendMode = BlendMode.DstIn)
                },
            contentScale = ContentScale.Crop,
        )
    }

    private val DEPTH_EDGE = intArrayOf(
        11236, 11072, 10911, 10794, 10717, 10642, 10565, 10488, 10435, 10402, 10369, 10335, 10303, 10272, 10241,
        10207, 10197, 10184, 10169, 10156, 10145, 10135, 10127, 10120, 10115, 10110, 10106, 10101, 10102, 10106,
        10109, 10111, 10115, 10121, 10128, 10136, 10144, 10152, 10159, 10166, 10173, 10186, 10199, 10212, 10226,
        10241, 10256, 10271, 10286, 10301, 10317, 10334, 10351, 10368, 10385, 10402, 10423, 10443, 10462, 10482,
        10501, 10521, 10541, 10562, 10584, 10605, 10625, 10646, 10667, 10689, 10711, 10736, 10762, 10787, 10811,
        10836, 10860, 10884, 10909, 10933, 10957, 10983, 11009, 11035, 11060, 11085, 11110, 11135, 11160, 11184,
        11207, 11230, 11252, 11273, 11296, 11320, 11338, 11357, 11377, 11397, 11417, 11436, 11455, 11474, 11492,
        11508, 11524, 11539, 11554, 11570, 11586, 11595, 11605, 11615, 11625, 11635, 11645, 11655, 11664, 11672,
        11680, 11687, 11693, 11699, 11706, 11713, 11709, 11703, 11697, 11691, 11686, 11683, 11680, 11671, 11655,
        11640, 11624, 11607, 11590, 11574, 11559, 11528, 11496, 11463, 11430, 11397, 11367, 11316, 11257, 11198,
        11136, 11071, 11003, 10912, 10801, 10686, 10569, 10417, 10246, 10045, 9766, 9731,
    )


    private fun art(c: Context, i: Int, w: Int, h: Int): Bitmap {
        val src = BitmapFactory.decodeResource(c.resources, ART[i], BitmapFactory.Options().apply { inScaled = false })
        val k = max(w / src.width.toFloat(), h / src.height.toFloat())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val x = (w - src.width * k) / 2f
        val y = (h - src.height * k) / 2f
        Canvas(out).drawBitmap(src, null, RectF(x, y, x + src.width * k, y + src.height * k), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Bagian di bawah lipatan utama (yang menutupi jam) dari gambar yang sudah di-crop tengah. */
    fun cut(full: Bitmap, into: Bitmap? = null): Bitmap {
        val k = max(full.width / 1282f, full.height / 2576f)
        val x = (full.width - 1282f * k) / 2f
        val y = (full.height - 2576f * k) / 2f
        val path = Path().apply {
            moveTo(0f, DEPTH_EDGE[0] / 10f * k + y)
            DEPTH_EDGE.forEachIndexed { i, v -> lineTo(minOf(i * 8f, 1281f) * k + x, v / 10f * k + y) }
            lineTo(full.width.toFloat(), DEPTH_EDGE.last() / 10f * k + y)
            lineTo(full.width.toFloat(), full.height.toFloat())
            lineTo(0f, full.height.toFloat())
            close()
        }
        val out = into ?: Bitmap.createBitmap(full.width, full.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(full, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        })
        return out
    }

    /** True kalau [wallpaper] adalah salah satu gelombang bawaan (juga saat dipilih lagi dari galeri). */
    fun isWave(c: Context, wallpaper: Bitmap): Boolean {
        val key = LockSubjectLayer.fingerprint(wallpaper)
        val h = 480
        val w = max(1, h * wallpaper.width / wallpaper.height)
        return ART.indices.any { LockSubjectLayer.samePicture(key, LockSubjectLayer.fingerprint(art(c, it, w, h))) }
    }

    private fun prefs(c: Context) = c.getSharedPreferences("hoisly_waves", Context.MODE_PRIVATE)

    /** [dx] = jarak geser dari titik awal; negatif = warna berikutnya. */
    fun drag(c: Context, dx: Float, screenWidth: Float) {
        val base = shown ?: return
        if (busy || dx == 0f) return
        val toLeft = dx < 0f
        if (old == null || toLeft != left) {
            left = toLeft
            old = old ?: base
            next = null
            nextFront = null
            target = (prefs(c).getInt("i", 0) + if (left) 1 else ART.size - 1) % ART.size
            val wanted = target
            val from = old!!.asAndroidBitmap()
            loading?.cancel()
            loading = scope.launch {
                val made = withContext(Dispatchers.Default) {
                    val n = art(c, wanted, from.width, from.height)
                    Triple(cut(from), n, cut(n))
                }
                oldFront = made.first.asImageBitmap()
                nextFront = made.third.asImageBitmap()
                next = made.second.asImageBitmap()
            }
        }
        progress = (abs(dx) / screenWidth).coerceIn(0f, 1f)
    }

    suspend fun release(c: Context) {
        if (busy) return
        busy = true
        try {
            loading?.join()
            val picture = next?.asAndroidBitmap() ?: return
            val commit = progress > 0.25f
            animate(progress, if (commit) 1f else 0f, animationSpec = tween(380)) { v, _ -> progress = v }
            if (commit) {
                withContext(Dispatchers.IO) {
                    if (backup == null) {
                        backupIndex = prefs(c).getInt("i", 0)
                        backup = files.map { n -> n to File(c.filesDir, n).takeIf { it.exists() }?.readBytes() }
                    }
                    val bounds = c.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
                    val full = art(c, target, minOf(bounds.width(), bounds.height()), max(bounds.width(), bounds.height()))
                    File(c.filesDir, files[0]).outputStream().use { full.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    LockSubjectLayer.save(c, cut(full), LockSubjectLayer.fingerprint(picture))
                }
                prefs(c).edit().putInt("i", target).apply()
                reload(c)
                LockScreenOwnWallpaper.load(c, LockScreenOwnWallpaper.version.value)
                LockSubjectLayer.cached = LockSubjectLayer.load(c)
                delay(500)
            }
        } finally {
            old = null
            next = null
            oldFront = null
            nextFront = null
            progress = 0f
            busy = false
        }
    }

    private fun reload(c: Context) {
        LockScreenOwnWallpaper.clearCache()
        LockScreenOwnWallpaper.init(c)
    }

    /** Done / editor dibuka: pilihan sekarang menjadi tetap. */
    fun keep() { backup = null }

    /** Cancel: kembalikan wallpaper sebelum digeser. */
    fun cancel(c: Context) {
        val old = backup ?: return
        old.forEach { (n, bytes) -> File(c.filesDir, n).let { if (bytes == null) it.delete() else it.writeBytes(bytes) } }
        prefs(c).edit().putInt("i", backupIndex).apply()
        backup = null
        reload(c)
        LockSubjectLayer.version.value += 1
    }
}
