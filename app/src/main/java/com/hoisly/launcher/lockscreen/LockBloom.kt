package com.hoisly.launcher.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.rememberWallpaperVersion
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.FactoryWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max

private const val FADE_MS = 200f
private const val COLS = 48
private const val ROWS = 48

/** Warna wallpaper gelembung. Urutan ini juga urutan geser di mode edit. */
internal class BubbleColor(val wallpaper: Int, val bg: Int, val depth: Int, val sprites: Map<String, Int>)

internal val BUBBLE_COLORS = listOf(
    BubbleColor(
        R.drawable.bubble_merah_wallpaper, R.drawable.bubble_merah_bg, R.drawable.bubble_merah_depth,
        mapOf("a" to R.drawable.bubble_merah_a, "b" to R.drawable.bubble_merah_b, "c" to R.drawable.bubble_merah_c, "d" to R.drawable.bubble_merah_d),
    ),
    BubbleColor(
        R.drawable.bubble_pink_wallpaper, R.drawable.bubble_pink_bg, R.drawable.bubble_pink_depth,
        mapOf("a" to R.drawable.bubble_pink_a, "b" to R.drawable.bubble_pink_b, "c" to R.drawable.bubble_pink_c, "d" to R.drawable.bubble_pink_d),
    ),
    BubbleColor(
        R.drawable.bubble_nude_wallpaper, R.drawable.bubble_nude_bg, R.drawable.bubble_nude_depth,
        mapOf("a" to R.drawable.bubble_nude_a, "b" to R.drawable.bubble_nude_b, "c" to R.drawable.bubble_nude_c, "d" to R.drawable.bubble_nude_d),
    ),
    BubbleColor(
        R.drawable.bubble_emas_wallpaper, R.drawable.bubble_emas_bg, R.drawable.bubble_emas_depth,
        mapOf("a" to R.drawable.bubble_emas_a, "b" to R.drawable.bubble_emas_b, "c" to R.drawable.bubble_emas_c, "d" to R.drawable.bubble_emas_d),
    ),
    BubbleColor(
        R.drawable.bubble_tosca_wallpaper, R.drawable.bubble_tosca_bg, R.drawable.bubble_tosca_depth,
        mapOf("a" to R.drawable.bubble_tosca_a, "b" to R.drawable.bubble_tosca_b, "c" to R.drawable.bubble_tosca_c, "d" to R.drawable.bubble_tosca_d),
    ),
)

internal fun bubbleColorIndex(context: Context): Int =
    Math.floorMod(context.getSharedPreferences("hoisly_wall", 0).getInt("i", 0), BUBBLE_COLORS.size)

/** false = bawaan (foto merah diam). true setelah warna dipilih lewat geser di mode edit. */
private fun bubbleAnimated(context: Context): Boolean =
    context.getSharedPreferences("hoisly_wall", 0).getBoolean("anim", false)

private class BubbleImages(
    val bg: android.graphics.Bitmap, val sprites: List<android.graphics.Bitmap>, val full: android.graphics.Bitmap,
)

private fun decodeBubble(context: Context, res: Int): android.graphics.Bitmap =
    BitmapFactory.decodeResource(context.resources, res, BitmapFactory.Options().apply { inScaled = false })!!

private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** Seberapa terlihat lapisan depth: 0 saat gelembung masih bergerak, 1 setelah diam. */
internal object BloomState {
    val front = mutableFloatStateOf(1f)
}

internal class BloomDepth(val on: Boolean, val layer: ImageBitmap?)

@Composable
internal fun rememberBloomDepth(ownVersion: Long, wanted: Boolean): BloomDepth {
    val context = LocalContext.current
    var on by remember { mutableStateOf(false) }
    // Diperiksa ulang saat wallpaper sistem berganti.
    val wallVersion = rememberWallpaperVersion()
    LaunchedEffect(ownVersion, wallVersion) { on = FactoryWallpaper.isBloomOnLock(context, ownVersion) }
    val color = remember(on, wallVersion, ownVersion) { bubbleColorIndex(context) }
    val animated = remember(on, wallVersion, ownVersion) { bubbleAnimated(context) }
    val layer by produceState<ImageBitmap?>(null, on, wanted, color, animated) {
        value = if (!on || !wanted) null else withContext(Dispatchers.IO) {
            // Hanya gelembung besar di tengah yang boleh menutupi jam.
            runCatching { decodeBubble(context, if (animated) BUBBLE_COLORS[color].depth else R.drawable.bubble_merah_asli_depth).asImageBitmap() }.getOrNull()
        }
    }
    return BloomDepth(on, layer)
}

/** Gelembung bergerak masuk setiap layar menyala. Hanya untuk wallpaper gelembung bawaan. */
@Composable
internal fun LockBloom(ownVersion: Long, enabled: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val time = remember { Animatable(0f) }          // milidetik sejak layar menyala
    val total = BUBBLE_MS
    var active by remember { mutableStateOf(false) }
    var color by remember { mutableIntStateOf(bubbleColorIndex(context)) }
    val wallVersion = rememberWallpaperVersion()
    LaunchedEffect(ownVersion, wallVersion) {
        active = bubbleAnimated(context) && FactoryWallpaper.isBloomOnLock(context, ownVersion)
        color = bubbleColorIndex(context)
    }
    val version by rememberUpdatedState(ownVersion)

    DisposableEffect(Unit) {
        fun play() {
            scope.launch {
                active = bubbleAnimated(context) && FactoryWallpaper.isBloomOnLock(context, version)
                color = bubbleColorIndex(context)
                time.snapTo(0f)
                time.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                // Saat layar mati kembali ke awal, supaya bingkai pertama saat menyala sudah benar.
                if (intent.action == Intent.ACTION_SCREEN_ON) play() else scope.launch { time.snapTo(0f) }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }.isSuccess
        if (context.getSystemService(PowerManager::class.java)?.isInteractive == true) play()
        onDispose { if (registered) runCatching { context.unregisterReceiver(receiver) } }
    }

    val images by produceState<BubbleImages?>(null, active, color) {
        value = if (!active) null else withContext(Dispatchers.IO) {
            runCatching {
                val c = BUBBLE_COLORS[color]
                BubbleImages(
                    decodeBubble(context, c.bg),
                    BUBBLES.map { decodeBubble(context, c.sprites.getValue(it.id)) },
                    decodeBubble(context, c.wallpaper),
                )
            }.getOrNull()
        }
    }
    val animating = enabled && active
    LaunchedEffect(animating) {
        if (!animating) BloomState.front.floatValue = 1f
        else snapshotFlow { time.value }.collect {
            BloomState.front.floatValue = smooth((it / total - 0.85f) / 0.15f)
        }
    }
    DisposableEffect(Unit) { onDispose { BloomState.front.floatValue = 1f } }
    if (!animating) return
    val finished by remember { derivedStateOf { time.value >= total } }
    if (finished) return

    // Minta 120 Hz selama animasi (diabaikan oleh layar 60 Hz), lalu kembalikan.
    DisposableEffect(Unit) {
        var c: Context? = context
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val window = (c as? android.app.Activity)?.window
        val before = window?.attributes?.preferredRefreshRate ?: 0f
        window?.let { w -> w.attributes = w.attributes.apply { preferredRefreshRate = 120f } }
        onDispose { window?.let { w -> w.attributes = w.attributes.apply { preferredRefreshRate = before } } }
    }

    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG) }
    val verts = remember { FloatArray((COLS + 1) * (ROWS + 1) * 2) }

    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val loaded = images
            if (loaded == null) {
                native.drawColor(android.graphics.Color.BLACK)
                return@drawIntoCanvas
            }
            val t = time.value
            // Sama dengan ContentScale.Crop.
            val s = max(size.width / BUBBLE_W, size.height / BUBBLE_H)
            val dx = (size.width - BUBBLE_W * s) / 2f
            val dy = (size.height - BUBBLE_H * s) / 2f
            val dst = RectF(dx, dy, dx + BUBBLE_W * s, dy + BUBBLE_H * s)
            paint.alpha = 255
            native.drawBitmap(loaded.bg, null, dst, paint)
            BUBBLES.forEachIndexed { i, b ->
                warpMesh(b, t, s, dx, dy, verts)
                native.drawBitmapMesh(loaded.sprites[i], COLS, ROWS, verts, 0, null, 0, paint)
            }
            // Menyatu ke gambar asli di akhir.
            paint.alpha = (smooth((t / total - 0.85f) / 0.15f) * 255).toInt()
            native.drawBitmap(loaded.full, null, dst, paint)
            // Muncul lembut dari gelap.
            val dark = ((1f - smooth(t / FADE_MS)) * 255).toInt()
            if (dark > 0) native.drawColor(android.graphics.Color.argb(dark, 0, 0, 0))
        }
    }
}

/** Posisi titik mesh sebuah gelembung pada waktu [ms]: dari bulat ke bentuk aslinya. */
private fun warpMesh(b: BubbleSpec, ms: Float, s: Float, dx: Float, dy: Float, verts: FloatArray) {
    val last = b.motion.size / 5 - 1
    val pos = (ms * BUBBLE_HZ / 1000f).coerceIn(0f, last.toFloat())
    val k = pos.toInt().coerceAtMost(last - 1)
    val f = pos - k
    fun at(j: Int) = b.motion[k * 5 + j] + (b.motion[(k + 1) * 5 + j] - b.motion[k * 5 + j]) * f
    val cx = at(0)
    val cy = at(1)
    val halfW = at(2) / 2f
    val halfH = at(3) / 2f
    val morph = at(4)
    val n = b.outline.size
    var i = 0
    for (row in 0..ROWS) for (col in 0..COLS) {
        val ux = (b.box[0] + b.box[2] * col / COLS - b.rest[0]) / b.rest[2]
        val uy = (b.box[1] + b.box[3] * row / ROWS - b.rest[1]) / b.rest[3]
        val a = ((atan2(uy, ux) + PI) / (2.0 * PI)).toFloat() * n
        val j = a.toInt() % n
        val edge = b.outline[j] + (b.outline[(j + 1) % n] - b.outline[j]) * (a - a.toInt())
        val scale = (1f - morph) / edge + morph
        verts[i++] = dx + (cx + ux * scale * halfW) * s
        verts[i++] = dy + (cy + uy * scale * halfH) * s
    }
}
