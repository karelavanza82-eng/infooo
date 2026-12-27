package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.Text
import com.hoisly.launcher.ui.widgets.WidgetColors
import java.io.File

/** Pilihan untuk lock screen baru. [colors] null = pakai foto dari galeri. */
internal data class NewLockSpec(val colors: List<Color>?, val glass: Boolean, val tall: Boolean)

private val GRADIENTS = listOf(
    listOf(Color(0xFF0B1026), Color(0xFF3A4CB8), Color(0xFFB7C6FF)),
    listOf(Color(0xFF2A0845), Color(0xFFE0245E), Color(0xFFFF9A76)),
    listOf(Color(0xFF00141A), Color(0xFF007A78), Color(0xFF9FF0D0)),
    listOf(Color(0xFF1A0B00), Color(0xFFC25B00), Color(0xFFFFD58A)),
    listOf(Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFF48484A)),
)

/** Dipanggil SESUDAH LockThemes.create: menulis pilihan ke preset yang baru. */
internal fun applyNewLook(c: Context, spec: NewLockSpec) {
    ClockGlassParams.liquid = spec.glass
    ClockGlassParams.clarity = 0.8f
    ClockGlassParams.save(c)
    LockScreenPreferences.update(c) { it.copy(clockStretchY = if (spec.tall) 2.4f else 1f) }
    val colors = spec.colors ?: return
    val w = 1080
    val h = 2400
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint().apply {
        isDither = true
        shader = android.graphics.LinearGradient(
            0f, 0f, w * 0.6f, h.toFloat(), colors.map { it.toArgb() }.toIntArray(), null, android.graphics.Shader.TileMode.CLAMP,
        )
    }
    android.graphics.Canvas(bitmap).drawPaint(paint)
    File(c.filesDir, "lockscreen_own_wallpaper.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
    bitmap.recycle()
    LockScreenOwnWallpaper.clearCache()
    LockScreenOwnWallpaper.init(c)
}

@Composable
internal fun NewLockScreenSheet(onCancel: () -> Unit, onAdd: (NewLockSpec) -> Unit) {
    var choice by remember { mutableIntStateOf(0) } // -1 = foto
    var glass by remember { mutableStateOf(true) }
    var tall by remember { mutableStateOf(true) }
    val colors = GRADIENTS.getOrNull(choice)
    BackHandler(onBack = onCancel)
    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
            .systemBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(40.dp)) {
            Text("Batal", color = Color.White, fontSize = 17.sp, modifier = Modifier.align(Alignment.CenterStart).clickable(onClick = onCancel))
            Text("Wallpaper Baru", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxHeight().aspectRatio(0.46f).clip(iosCorner(30.dp))
                    .background(Brush.verticalGradient(colors ?: listOf(Color(0xFF2C2C2E), Color(0xFF1C1C1E))))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), iosCorner(30.dp))
                    .padding(top = 28.dp, start = 14.dp, end = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Senin, 1 Jan", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                HoislySolidClock(
                    "9:41", Color.White.copy(alpha = if (glass) 0.45f else 1f),
                    Modifier.fillMaxWidth().fillMaxHeight(if (tall) 0.48f else 0.2f).padding(top = 8.dp),
                    R.font.hoisly_lock_clock, 0f, true,
                ) { 0f }
                if (colors == null) Text("Foto dipilih setelah menekan Tambah", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip("Foto", choice == -1) { choice = -1 }
            GRADIENTS.forEachIndexed { i, g ->
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .border(2.dp, if (choice == i) Color.White else Color.Transparent, CircleShape)
                        .padding(4.dp).clip(CircleShape).background(Brush.verticalGradient(g)).clickable { choice = i },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Glass", glass) { glass = true }
            Chip("Solid", !glass) { glass = false }
            Spacer(Modifier.width(12.dp))
            Chip("Tinggi", tall) { tall = true }
            Chip("Normal", !tall) { tall = false }
        }
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(Color(0xFF0A84FF))
                .clickable { onAdd(NewLockSpec(colors, glass, tall)) },
            contentAlignment = Alignment.Center,
        ) { Text("Tambah", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).background(if (selected) Color.White else Color(0xFF1C1C1E))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    ) { Text(label, color = if (selected) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}
