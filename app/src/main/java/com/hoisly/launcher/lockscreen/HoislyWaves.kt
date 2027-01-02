package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.*
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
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

    /** Frame transisi (wallpaper, potongan depth); null kalau tidak sedang digeser. */
    var live by mutableStateOf<Pair<ImageBitmap, ImageBitmap>?>(null)
        private set
    /** Wallpaper lock screen yang sedang tampil. */
    var shown: ImageBitmap? = null

    private var from: Bitmap? = null
    private var to: Bitmap? = null
    private var target = 0
    private var left = true
    private var progress = 0f
    private var busy = false
    private var loading: Job? = null
    private var rendering: Job? = null
    private var pending = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    /** Tiga buffer dipakai bergantian: tanpa alokasi 10 MB per frame (penyebab patah). */
    private val pool = arrayOfNulls<Pair<Bitmap, Bitmap>>(3)
    private var slot = 0
    private var backup: List<Pair<String, ByteArray?>>? = null
    private var backupIndex = 0
    private val files = listOf("lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key")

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
        val base = shown?.asAndroidBitmap() ?: return
        if (busy || dx == 0f) return
        val toLeft = dx < 0f
        if (from == null || toLeft != left) {
            left = toLeft
            val start = from ?: base.copy(Bitmap.Config.ARGB_8888, false)
            from = start
            target = (prefs(c).getInt("i", 0) + if (left) 1 else ART.size - 1) % ART.size
            to = null
            val wanted = target
            loading?.cancel()
            loading = scope.launch {
                val next = withContext(Dispatchers.Default) { art(c, wanted, start.width, start.height) }
                to = next
                draw()
            }
        }
        progress = (abs(dx) / screenWidth).coerceIn(0f, 1f)
        draw()
    }

    /** Render di thread latar; kalau jari lebih cepat, hanya posisi terbaru yang digambar. */
    private fun draw() {
        if (rendering?.isActive == true) { pending = true; return }
        rendering = scope.launch {
            do {
                pending = false
                val a = from ?: break
                val b = to ?: break
                val p = progress
                val l = left
                slot = (slot + 1) % pool.size
                val i = slot
                live = withContext(Dispatchers.Default) { render(a, b, p, l, i) }
                delay(8)
            } while (pending)
        }
    }

    /** Warna baru merembes dari sisi geseran dengan tepi yang sangat lembut; bentuk lipatan tidak bergerak. */
    private fun render(a: Bitmap, b: Bitmap, p: Float, l: Boolean, i: Int): Pair<ImageBitmap, ImageBitmap> {
        val buffers = pool[i]?.takeIf { it.first.width == a.width && it.first.height == a.height }
            ?: (Bitmap.createBitmap(a.width, a.height, Bitmap.Config.ARGB_8888) to
                Bitmap.createBitmap(a.width, a.height, Bitmap.Config.ARGB_8888)).also { pool[i] = it }
        val (out, front) = buffers
        val w = a.width.toFloat()
        val feather = w * 0.9f
        val canvas = Canvas(out)
        canvas.drawBitmap(a, 0f, 0f, null)
        val layer = canvas.saveLayer(null, null)
        canvas.drawBitmap(b, 0f, 0f, null)
        val edge = if (l) w - p * (w + feather) else p * (w + feather) - feather
        val clear = Color.TRANSPARENT
        val solid = Color.BLACK
        canvas.drawPaint(Paint().apply {
            shader = LinearGradient(edge, 0f, edge + feather, a.height * 0.12f, if (l) clear else solid, if (l) solid else clear, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        })
        canvas.restoreToCount(layer)
        front.eraseColor(Color.TRANSPARENT)
        cut(out, front)
        return out.asImageBitmap() to front.asImageBitmap()
    }

    suspend fun release(c: Context) {
        if (busy) return
        busy = true
        try {
            loading?.join()
            val next = to ?: return
            val commit = progress > 0.25f
            animate(progress, if (commit) 1f else 0f, animationSpec = tween(420)) { v, _ -> progress = v; draw() }
            rendering?.join()
            if (commit) {
                withContext(Dispatchers.IO) {
                    if (backup == null) {
                        backupIndex = prefs(c).getInt("i", 0)
                        backup = files.map { n -> n to File(c.filesDir, n).takeIf { it.exists() }?.readBytes() }
                    }
                    val bounds = c.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
                    val full = art(c, target, minOf(bounds.width(), bounds.height()), max(bounds.width(), bounds.height()))
                    File(c.filesDir, files[0]).outputStream().use { full.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    LockSubjectLayer.save(c, cut(full), LockSubjectLayer.fingerprint(next))
                }
                prefs(c).edit().putInt("i", target).apply()
                reload(c)
                // Tunggu gambar baru benar-benar terbaca sebelum frame transisi dilepas (hindari kedip).
                LockScreenOwnWallpaper.load(c, LockScreenOwnWallpaper.version.value)
                LockSubjectLayer.cached = LockSubjectLayer.load(c)
                delay(500)
            }
        } finally {
            rendering?.cancel()
            live = null
            from = null
            to = null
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
