package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.glass.glass
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.detectTapGestures
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/** Id under which the lock-screen clock keeps its colour (edit mode of the lock screen). */
internal const val LOCK_CLOCK_COLOR_ID = "lock_clock"
/** Same idea for the other lock-screen elements: date, left widget, right shortcuts / hello. */
internal const val LOCK_DATE_COLOR_ID = "lock_date"
internal const val LOCK_WIDGET_COLOR_ID = "lock_widget"
internal const val LOCK_SHORTCUT_COLOR_ID = "lock_shortcut"
/** Hoisly 3 keeps its own colours (red by default) so picking one never changes Hoisly 1 / 2. */
internal const val LOCK_H3_CLOCK_COLOR_ID = "lock_h3_clock"
internal const val LOCK_H3_DATE_COLOR_ID = "lock_h3_date"
internal const val LOCK_H3_WIDGET_COLOR_ID = "lock_h3_widget"

/** True inside the Notification Center: its elements may carry colours of their own. */
internal val LocalNcColors = androidx.compose.runtime.staticCompositionLocalOf { false }

internal fun ncColorId(id: String) = "lock_nc_" + id.removePrefix("lock_")

/** Picked colour of a lock element; in the Notification Center its own one first, else the lock screen's. */
@Composable
internal fun lockInk(id: String): Color? =
    if (LocalNcColors.current) WidgetColors.text(ncColorId(id)) ?: WidgetColors.text(id) else WidgetColors.text(id)

/** Lock-screen elements have no card, only their text / glyphs take a colour. */
internal fun isLockColorId(id: String) = id.startsWith("lock_")

/** Own card and text colour of each placed widget, stored by widget id. Changes show on the home screen at once. */
internal object WidgetColors {
    /** Widget whose colour panel is open. */
    var editing by mutableStateOf<String?>(null)
    /** Digital clock whose city picker was asked for from the long-press menu. */
    var cityRequest by mutableStateOf<String?>(null)

    private val values = mutableStateMapOf<String, Int>()
    private var loaded = false

    private fun prefs(context: Context) = context.getSharedPreferences("widget_colors", Context.MODE_PRIVATE)

    fun reload(context: Context) {
        loaded = false
        values.clear()
        load(context)
    }

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        prefs(context).all.forEach { (key, value) -> if (value is Int) values[key] = value }
    }

    fun card(id: String): Color? = values["${id}_card"]?.let { Color(it) }
    fun text(id: String): Color? = values["${id}_text"]?.let { Color(it) }

    fun set(id: String, textTarget: Boolean, color: Color?) {
        val key = id + if (textTarget) "_text" else "_card"
        if (color == null) values.remove(key) else values[key] = color.toArgb()
    }

    /** Writes the widget's colours to disk (called when a finger lifts, not on every move). */
    fun save(context: Context, id: String) {
        prefs(context).edit().apply {
            listOf("${id}_card", "${id}_text").forEach { key -> values[key]?.let { putInt(key, it) } ?: remove(key) }
        }.apply()
    }
}

/** iOS-style colour panel at the bottom of the home screen; tap outside to close. */
@Composable
internal fun WidgetColorPanel(forId: String? = null, onClose: () -> Unit = {}, extra: (@Composable (Color) -> Unit)? = null, inline: Boolean = false, glassStyle: Boolean = false) {
    val id = forId ?: WidgetColors.editing ?: return
    val context = LocalContext.current
    val wallpaper = rememberWallpaperTint()
    // The lock-screen clock has no card, only its digits take a colour: open straight on the text tab.
    var textTarget by remember(id) { mutableStateOf(isLockColorId(id)) }
    var darkPanel by remember(id) { mutableStateOf(false) }
    val ink = if (darkPanel || glassStyle) Color.White else Color(0xFF3A3A3C)

    fun close() {
        WidgetColors.save(context, id)
        if (forId != null) onClose() else WidgetColors.editing = null
    }

    val panel: @Composable () -> Unit = {
        val current = if (textTarget) WidgetColors.text(id) else WidgetColors.card(id)
        // Slider positions live here, so the hue is kept when the shade reaches black or white.
        val start = remember(id, textTarget) {
            val hsv = floatArrayOf(45f, 1f, 1f)
            current?.let { android.graphics.Color.colorToHSV(it.toArgb(), hsv) }
            hsv
        }
        var hue by remember(id, textTarget) { mutableFloatStateOf(start[0]) }
        var shade by remember(id, textTarget) {
            mutableFloatStateOf(if (start[2] < 1f) start[2] / 2f else 1f - start[1] / 2f)
        }
        fun pick(color: Color?) {
            WidgetColors.set(id, textTarget, color)
            WidgetColors.save(context, id)
        }
        // Left half: black to the pure hue. Right half: pure hue to white.
        fun mixed() = if (shade < 0.5f) Color.hsv(hue, 1f, shade * 2f) else Color.hsv(hue, 2f - shade * 2f, 1f)
        val save = { WidgetColors.save(context, id) }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(6.dp)
                .then(
                    if (glassStyle) Modifier.glass(RoundedCornerShape(36.dp), tint = Color.White.copy(alpha = 0.14f), profile = com.hoisly.launcher.ui.glass.GlassProfile.Panel)
                    else Modifier.clip(RoundedCornerShape(36.dp)).background(if (darkPanel) Color(0xE61C1C1E) else Color(0xE6E5E1E6)),
                )
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Icon(Icons.Rounded.Brightness6, "Panel terang / gelap", tint = ink,
                    modifier = Modifier.size(26.dp).clickable { darkPanel = !darkPanel })
                Row {
                    // The lock-screen clock has no card: a "Background" tab would change a colour nobody draws,
                    // so it only offers the one tab that really colours the digits.
                    val tabs = if (isLockColorId(id)) listOf("Teks") else listOf("Background", "Teks")
                    tabs.forEachIndexed { tabIndex, label ->
                        val index = if (isLockColorId(id)) 1 else tabIndex
                        val selected = textTarget == (index == 1)
                        Text(
                            label,
                            color = if (selected) Color(0xFF1C1C1E) else ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(if (selected) Color.White else Color.Transparent)
                                .clickable { textTarget = index == 1 }
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }
                }
                // Takes the main colour of the wallpaper.
                Icon(Icons.Rounded.Colorize, "Ambil warna wallpaper", tint = ink,
                    modifier = Modifier.size(26.dp).clickable { pick(wallpaper) })
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                val light = Color(0xFFF4F5F8)
                val dark = Color(0xFF111113)
                Tile("Terang", Color(0xFF2F8CE8), Color.White, ink, current == light) { pick(light) }
                Tile("Gelap", dark, Color.White, ink, current == dark) { pick(dark) }
                Tile("Bawaan", Color(0xFF8E8E93), Color.White, ink, current == null) { pick(null) }
                Tile("Berwarna", dark, mixed(), ink, current != null && current != light && current != dark) { pick(mixed()) }
            }

            key(id, textTarget) {
                ColorSlider(hue / 360f, List(13) { Color.hsv(it * 30f % 360f, 1f, 1f) }, mixed(), {
                    hue = it * 359.9f
                    WidgetColors.set(id, textTarget, mixed())
                }, save)
                ColorSlider(shade, listOf(Color.Black, Color.hsv(hue, 1f, 1f), Color.White), mixed(), {
                    shade = it
                    WidgetColors.set(id, textTarget, mixed())
                }, save)
            }
            // Extra rows of the owner of the panel (the lock-screen clock adds its thickness slider here).
            extra?.invoke(ink)
        }
    }
    if (inline) {
        // No Dialog window here: the Notification Center can live in an overlay window, where a Dialog cannot open.
        Box(Modifier.fillMaxSize().pointerInput(id) { detectTapGestures { close() } }, contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.pointerInput(Unit) { detectTapGestures { } }) { panel() }
        }
    } else {
        Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                window?.setDimAmount(0f)
                window?.setGravity(android.view.Gravity.BOTTOM)
            }
            panel()
        }
    }
}

/** One of the four preview icons with its name under it, like the iOS icon style row. */
@Composable
private fun Tile(label: String, background: Color, symbol: Color, ink: Color, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(15.dp)).background(background), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Cloud, null, tint = symbol, modifier = Modifier.size(42.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ColorSlider(fraction: Float, colors: List<Color>, thumb: Color, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
        Canvas(
            Modifier.fillMaxWidth().height(36.dp).pointerInput(Unit) {
                awaitEachGesture {
                    fun move(x: Float) {
                        val radius = size.height / 2f
                        change(((x - radius) / (size.width - radius * 2)).coerceIn(0f, 1f))
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    move(down.position.x)
                    while (true) {
                        val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!pointer.pressed) break
                        pointer.consume()
                        move(pointer.position.x)
                    }
                    done()
                }
            },
        ) {
            val radius = size.height / 2f
            drawRoundRect(Brush.horizontalGradient(colors), cornerRadius = CornerRadius(radius))
            val center = Offset(radius + (size.width - radius * 2) * fraction, radius)
            drawCircle(thumb, radius - 3.dp.toPx(), center)
            drawCircle(Color.White, radius - 3.dp.toPx(), center, style = Stroke(4.dp.toPx()))
        }
}
