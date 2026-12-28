package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.app.WallpaperManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs

private val walls = intArrayOf(
    R.drawable.walp_hoisly_0, R.drawable.walp_hoisly_1, R.drawable.walp_hoisly_2,
    R.drawable.walp_hoisly_3, R.drawable.walp_hoisly_4, R.drawable.walp_hoisly_5,
)
private class Curtain(val image: ImageBitmap, val step: Int, val id: Int)

private var curtain by mutableStateOf<Curtain?>(null)
private val decoded = android.util.LruCache<Int, Bitmap>(3)
private val saving = Mutex()
@Volatile private var latest = 0
private var index = -1

private fun wallBitmap(app: Context, i: Int): Bitmap = decoded.get(i) ?: run {
    val screen = app.resources.displayMetrics.heightPixels
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(app.resources, walls[i], o)
    o.inSampleSize = (o.outHeight / screen).coerceAtLeast(1)
    o.inJustDecodeBounds = false
    o.inScaled = false
    BitmapFactory.decodeResource(app.resources, walls[i], o).also { decoded.put(i, it) }
}

/** Ganti wallpaper Home Screen DAN Lock Screen sekaligus. */
internal fun changeHoislyWallpaper(context: Context, scope: CoroutineScope, step: Int) {
    val app = context.applicationContext
    val store = app.getSharedPreferences("hoisly_wall", 0)
    if (index < 0) index = store.getInt("i", 0)
    index = Math.floorMod(index + step, walls.size)
    val next = index
    val id = ++latest
    scope.launch(Dispatchers.IO) {
        try {
            curtain = Curtain(wallBitmap(app, next).asImageBitmap(), step, id)
            // Siapkan tetangganya supaya geseran berikutnya tidak menunggu.
            wallBitmap(app, Math.floorMod(next + step, walls.size))
            saving.withLock {
                if (id != latest) return@withLock
                LockScreenOwnWallpaper.save(app, Uri.parse("android.resource://${app.packageName}/${walls[next]}"))
                store.edit().putInt("i", next).apply()
                WallpaperManager.getInstance(app).setBitmap(wallBitmap(app, next), null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
                com.hoisly.launcher.ui.glass.FactoryWallpaper.remember(app, wallBitmap(app, next))
            }
        } catch (e: Exception) {
            android.util.Log.w("Hoisly", "ganti wallpaper gagal", e)
        } finally {
            if (id == latest) { delay(250); if (id == latest) curtain = null }
        }
    }
}

/** Wallpaper baru terbuka seperti tirai dari arah geseran. */
@Composable
internal fun WallpaperCurtain() {
    val c = curtain ?: return
    val open = remember(c.id) { Animatable(0f) }
    LaunchedEffect(c.id) { open.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    Image(
        c.image, null,
        Modifier.fillMaxSize().drawWithContent {
            val w = size.width * open.value
            val left = if (c.step > 0) size.width - w else 0f
            clipRect(left = left, right = left + w) { this@drawWithContent.drawContent() }
        },
        contentScale = ContentScale.Crop,
    )
}

/** Mode edit: geser samping = wallpaper; geser widget ke atas / bawah = pindah posisi. Tidak merebut sentuhan lain. */
internal fun Modifier.hoislyEditGestures(
    enabled: Boolean,
    slots: () -> List<Rect>,
    clock: () -> Rect,
    onWallpaper: (Int) -> Unit,
    onWidgetsTop: (Boolean) -> Unit,
): Modifier = if (!enabled) this else pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        val onWidget = slots().any { it.inflate(24f).contains(down.position) }
        // Pegangan resize jam (pojok kanan bawah) tidak boleh ikut mengganti wallpaper.
        val onHandle = (down.position - clock().bottomRight).getDistance() < 56.dp.toPx()
        var end = down.position
        while (true) {
            val c = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
            end = c.position
            if (!c.pressed) break
        }
        val d = end - down.position
        val min = 64.dp.toPx()
        if (onWidget) {
            if (abs(d.y) > min && abs(d.y) > abs(d.x)) onWidgetsTop(d.y < 0f)
        } else if (!onHandle && abs(d.x) > min * 1.3f && abs(d.x) > abs(d.y) * 2f) {
            onWallpaper(if (d.x < 0f) 1 else -1)
        }
    }
}
