package com.hoisly.launcher.lockscreen

import android.app.WallpaperManager
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val walls = listOf(
    "Asli" to R.drawable.walp_hoisly_0, "Terang" to R.drawable.walp_hoisly_1, "Gelap" to R.drawable.walp_hoisly_2,
    "Liquid Glass" to R.drawable.walp_hoisly_3, "Hijau Biru" to R.drawable.walp_hoisly_4, "Aurora" to R.drawable.walp_hoisly_5,
)

/** Editor: geser kiri/kanan (atau ketuk) untuk mengganti wallpaper sistem dengan versi warna Hoisly. */
@Composable
internal fun HoislyWallpaperSwipe(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val store = remember { context.getSharedPreferences("hoisly_wall", 0) }
    var index by remember { mutableIntStateOf(store.getInt("i", -1)) }
    var busy by remember { mutableStateOf(false) }
    fun go(step: Int) {
        if (busy) return
        val next = if (index < 0) 0 else Math.floorMod(index + step, walls.size)
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = BitmapFactory.decodeResource(context.resources, walls[next].second)
                    WallpaperManager.getInstance(context).setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM)
                }.isSuccess
            }
            if (ok) { index = next; store.edit().putInt("i", next).apply() }
            busy = false
        }
    }
    Text(
        "‹  " + (if (index < 0) "Wallpaper Hoisly" else walls[index].first) + "  ›",
        color = Color.White,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -40f) go(1) else if (total > 40f) go(-1) },
                ) { change, dx -> change.consume(); total += dx }
            }
            .clickable { go(1) }
            .padding(horizontal = 28.dp, vertical = 14.dp),
    )
}
