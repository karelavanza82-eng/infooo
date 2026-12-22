package com.hoisly.launcher.lockscreen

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
@Volatile private var busy = false

/** Ganti wallpaper Home Screen DAN Lock Screen sekaligus. */
internal fun changeHoislyWallpaper(context: Context, scope: CoroutineScope, step: Int) {
    if (busy) return
    busy = true
    val app = context.applicationContext
    val store = app.getSharedPreferences("hoisly_wall", 0)
    scope.launch(Dispatchers.IO) {
        try {
            val next = Math.floorMod(store.getInt("i", 0) + step, walls.size)
            val bmp = BitmapFactory.decodeResource(app.resources, walls[next])
            WallpaperManager.getInstance(app).setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            // Lock screen Hoisly mendahulukan wallpaper miliknya sendiri, jadi ikut diganti.
            LockScreenOwnWallpaper.init(app)
            LockScreenOwnWallpaper.save(app, Uri.parse("android.resource://${app.packageName}/${walls[next]}"))
            store.edit().putInt("i", next).apply()
        } catch (e: Exception) {
            android.util.Log.w("Hoisly", "ganti wallpaper gagal", e)
        } finally {
            busy = false
        }
    }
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
