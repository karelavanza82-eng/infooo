package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp

/** Lock widget sizes: width in areas (1..4) to height in dp. */
internal val LOCK_SIZES = listOf(1 to 72, 1 to 110, 1 to 150, 2 to 72, 2 to 110, 2 to 150, 3 to 72, 3 to 110, 4 to 72, 4 to 150)

/** Lock widget card: style 0 = none, 1 = the clock's glass, 2 = solid. colour 0 = original, 1 = auto (wallpaper). */
internal object LockWidgetLook {
    var style by mutableIntStateOf(0)
    var level by mutableIntStateOf(1)
    var color by mutableIntStateOf(1)
    var glassDate by mutableStateOf(true)
    private var loaded = false

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("lock_widget_look", Context.MODE_PRIVATE)

    fun init(c: Context) {
        if (loaded) return
        val p = prefs(c)
        style = p.getInt("style", 0); level = p.getInt("level", 1); color = p.getInt("color", 1); glassDate = p.getBoolean("date", true)
        // v101: sekali saja, tanggal kaca dinyalakan juga untuk yang tersimpan mati.
        if (!p.getBoolean("v101", false)) {
            glassDate = true
            p.edit().putBoolean("date", true).putBoolean("v101", true).apply()
        }
        loaded = true
    }

    fun save(c: Context) {
        prefs(c).edit().putInt("style", style).putInt("level", level).putInt("color", color).putBoolean("date", glassDate).apply()
    }
}

/** The chosen colour, or null to keep the widget's own. */
@Composable
internal fun widgetColor(): Color? = when (val c = LockWidgetLook.color) {
    0 -> null
    1 -> com.hoisly.launcher.ui.icon.rememberWallpaperPalette().firstOrNull()?.let { Color(it) }
    else -> Color(c)
}

/** Card behind one widget; [index] keeps each card's glass shader separate. */
@Composable
internal fun WidgetCard(index: Int, modifier: Modifier) {
    val color = widgetColor()
    // Glass (1) tidak punya kartu: kacanya ada di bentuk ikon (GlassMark), latarnya tembus total.
    when (LockWidgetLook.style) {
        2 -> Box(modifier.background(color ?: Color(0xFF1C1C1E), androidx.compose.foundation.shape.RoundedCornerShape(24.dp)))
    }
}

/** Ink colour: black or white on a solid card, the chosen colour when there is no card. */
@Composable
internal fun widgetInkColor(): Int {
    val color = widgetColor() ?: return 0
    return when (LockWidgetLook.style) {
        0 -> color.toArgb()
        2 -> if (color.luminance() > 0.5f) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        else -> 0
    }
}

/** Repaints everything the widget draws in [argb]; 0 keeps its own colours. */
internal fun Modifier.widgetInk(argb: Int): Modifier = if (argb == 0) this else drawWithContent {
    val paint = Paint().apply { colorFilter = ColorFilter.tint(Color(argb), BlendMode.SrcIn) }
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), paint)
    drawContent()
    drawContext.canvas.restore()
}

@Composable
internal fun LockWidgetLookPanel() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by remember { mutableStateOf(false) }
    TextButton({ open = !open }) { Text(if (open) "Atur tampilan ▴" else "Atur tampilan ▾", color = Color.White) }
    if (!open) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Tanpa", "Glass", "Solid").forEachIndexed { n, name ->
            TextButton({ LockWidgetLook.style = n; LockWidgetLook.save(context) }) {
                Text(if (LockWidgetLook.style == n) "● $name" else name, color = Color.White)
            }
        }
    }
    if (LockWidgetLook.style == 1) {
        Text("Bening → blur kuat", color = Color.White)
        com.hoisly.launcher.ui.aurora.AuroraSlider(
            LockWidgetLook.level.toFloat(), { LockWidgetLook.level = Math.round(it) },
            valueRange = 0f..(ClockGlassLevel.entries.size - 1f), steps = (ClockGlassLevel.entries.size - 2).coerceAtLeast(0),
            onValueChangeFinished = { LockWidgetLook.save(context) },
        )
    }
    Text("Warna (abu = asli, lalu otomatis & palet wallpaper)", color = Color.White)
    val palette = com.hoisly.launcher.ui.icon.rememberWallpaperPalette()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        (listOf(0, 1) + palette + listOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt())).distinct().forEach { c ->
            val shown = when (c) { 0 -> Color.Gray; 1 -> Color(palette.firstOrNull() ?: 0xFF888888.toInt()); else -> Color(c) }
            Box(
                Modifier.size(28.dp).background(shown, CircleShape)
                    .border(if (LockWidgetLook.color == c) 3.dp else 1.dp, Color.White, CircleShape)
                    .clickable { LockWidgetLook.color = c; LockWidgetLook.save(context) },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { if (c == 1) Text("A", color = Color.White) }
        }
    }
    TextButton({ LockWidgetLook.glassDate = !LockWidgetLook.glassDate; LockWidgetLook.save(context) }) {
        Text("Tanggal liquid glass: " + if (LockWidgetLook.glassDate) "Nyala" else "Mati", color = Color.White)
    }
}
