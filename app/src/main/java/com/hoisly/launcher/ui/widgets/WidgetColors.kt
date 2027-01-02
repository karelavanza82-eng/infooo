package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import com.hoisly.launcher.ui.aurora.AuroraSlider
import com.hoisly.launcher.ui.shape.iosCorner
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
import androidx.compose.ui.graphics.lerp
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

/** Warna Notification Center = warna Lock Screen (yang terpisah hanya Depth Effect). */
internal fun ncColorId(id: String) = if (id == LOCK_CLOCK_COLOR_ID) LOCK_NC_CLOCK_COLOR_ID else id

/** Warna jam Notification Center: mengikuti lock screen sampai dipilih sendiri di sana. */
internal const val LOCK_NC_CLOCK_COLOR_ID = "lock_nc_clock"

/** Picked colour of a lock element; in the Notification Center its own one first, else the lock screen's. */
@Composable
internal fun lockInk(id: String): Color? =
    // "_own": pilihan bawaan (null) di Notification Center juga dihitung, tidak jatuh ke warna lock screen.
    if (LocalNcColors.current) WidgetColors.text(ncColorId(id)) else WidgetColors.text(id)

/** Lock-screen elements have no card, only their text / glyphs take a colour. */
internal fun isLockColorId(id: String) = id.startsWith("lock_")

/** Own card and text colour of each placed widget, stored by widget id. Changes show on the home screen at once. */
internal object WidgetColors {
    /** Widget whose colour panel is open. */
    var editing by mutableStateOf<String?>(null)
    /** Digital clock whose city picker was asked for from the long-press menu. */
    var cityRequest by mutableStateOf<String?>(null)

    /** Widget tanpa kartu (Jam Tebal): panel warnanya hanya tab "Teks". */
    val textOnly = mutableSetOf<String>()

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

    fun owned(id: String): Boolean = values["${id}_own"] == 1

    /** Reset preset: warna Notification Center kembali mengikuti lock screen. */
    fun followLock(context: Context) {
        val id = LOCK_NC_CLOCK_COLOR_ID
        set(id, true, null)
        values.remove("${id}_own")
        save(context, id)
    }

    fun set(id: String, textTarget: Boolean, color: Color?) {
        if (id == LOCK_NC_CLOCK_COLOR_ID) values["${id}_own"] = 1
        val key = id + if (textTarget) "_text" else "_card"
        if (color == null) values.remove(key) else values[key] = color.toArgb()
        values.remove(key + "_base")
        values.remove(key + "_shade")
    }

    private fun key(id: String, textTarget: Boolean) = id + if (textTarget) "_text" else "_card"

    /** Warna palet asli, sebelum digelapkan / diterangkan. */
    fun base(id: String, textTarget: Boolean): Color? =
        values[key(id, textTarget) + "_base"]?.let { Color(it) } ?: values[key(id, textTarget)]?.let { Color(it) }

    /** 0 = hitam, 0.5 = warna asli, 1 = putih. */
    fun shade(id: String, textTarget: Boolean): Float = (values[key(id, textTarget) + "_shade"] ?: 500) / 1000f

    fun setShade(id: String, textTarget: Boolean, level: Float) {
        val base = base(id, textTarget) ?: return
        val k = key(id, textTarget)
        values[k + "_base"] = base.toArgb()
        values[k + "_shade"] = (level * 1000).toInt()
        values[k] = (if (level < 0.5f) lerp(Color.Black, base, level * 2f) else lerp(base, Color.White, level * 2f - 1f)).toArgb()
    }

    /** Kekuatan pantulan putih / hitam (0..1), bawaan sama dengan Control Center. */
    fun white(id: String): Float = (values[id + "_white"] ?: 850) / 1000f
    fun black(id: String): Float = (values[id + "_black"] ?: 380) / 1000f
    fun setWhite(id: String, level: Float) { values[id + "_white"] = (level * 1000).toInt() }
    fun setBlack(id: String, level: Float) { values[id + "_black"] = (level * 1000).toInt() }

    /** Writes the widget's colours to disk (called when a finger lifts, not on every move). */
    fun save(context: Context, id: String) {
        prefs(context).edit().apply {
            listOf("_card", "_text", "_card_base", "_text_base", "_card_shade", "_text_shade", "_white", "_black", "_own").map { id + it }.forEach { key -> values[key]?.let { putInt(key, it) } ?: remove(key) }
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
    var textTarget by remember(id) { mutableStateOf(isLockColorId(id) || id in WidgetColors.textOnly) }
    var darkPanel by remember(id) { mutableStateOf(false) }
    val ink = Color.White   // HOISLY-GLASS-EVERYWHERE: the editor is always Hiosly liquid glass

    fun close() {
        WidgetColors.save(context, id)
        if (forId != null) onClose() else WidgetColors.editing = null
    }

    val screenDp = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    var tab by remember(id) { mutableIntStateOf(0) }

    val panel: @Composable () -> Unit = {
        val current = if (textTarget) WidgetColors.text(id) else WidgetColors.card(id)
        val base = WidgetColors.base(id, textTarget)
        fun pick(color: Color?) {
            WidgetColors.set(id, textTarget, color)
            WidgetColors.save(context, id)
        }
        fun mixed() = base ?: Color(0xFFFFD60A)
        val save = { WidgetColors.save(context, id) }

        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = PanelPeek.alpha }
                .navigationBarsPadding()
                .padding(6.dp)
                .glass(RoundedCornerShape(36.dp), tint = Color.White.copy(alpha = 0.14f), profile = com.hoisly.launcher.ui.glass.GlassProfile.Panel)
                .heightIn(max = (screenDp * 0.40f).dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val clockWidget = id in WidgetColors.textOnly
            val lockId = isLockColorId(id)
            val tabs = when {
                clockWidget -> listOf("Warna", "Kaca", "Ukuran")
                lockId -> listOf("Warna")
                else -> listOf("Latar", "Teks", "Pantulan")
            }
            if (!clockWidget && !lockId) textTarget = tab == 1
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Brightness6, "Panel terang / gelap", tint = ink,
                    modifier = Modifier.align(Alignment.CenterStart).size(22.dp).clickable { darkPanel = !darkPanel })
                CompactTabs(tabs, tab) { tab = it }
                Icon(Icons.Rounded.Colorize, "Ambil warna wallpaper", tint = ink,
                    modifier = Modifier.align(Alignment.CenterEnd).size(22.dp).clickable { pick(wallpaper) })
            }

            val colourTab = if (clockWidget || lockId) tab == 0 else tab < 2
            if (colourTab) {
                val light = Color(0xFFF4F5F8)
                val dark = Color(0xFF111113)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip("Terang", current == light, Modifier.weight(1f)) { pick(light) }
                    CompactChip("Gelap", current == dark, Modifier.weight(1f)) { pick(dark) }
                    CompactChip("Bawaan", current == null, Modifier.weight(1f)) { pick(null) }
                    CompactChip("Warna", current != null && current != light && current != dark, Modifier.weight(1f)) { pick(mixed()) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.hoisly.launcher.ui.icon.rememberWallpaperPalette().forEach { value ->
                        Box(
                            Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(Color(value))
                                .border(if (base == Color(value)) 2.5.dp else 1.dp, Color.White.copy(alpha = if (base == Color(value)) 1f else 0.4f), RoundedCornerShape(50))
                                .clickable { pick(Color(value)) },
                        )
                    }
                }
                CompactRow("Gelap / terang") {
                    ColorSlider(WidgetColors.shade(id, textTarget), listOf(Color.Black, mixed(), Color.White), mixed(), {
                        WidgetColors.setShade(id, textTarget, it)
                    }, save)
                }
                extra?.invoke(ink)
            }

            if (clockWidget && tab == 1 && android.os.Build.VERSION.SDK_INT >= 33) {
                val solid = ClockWidgetGlass.solid(context, id)
                val level = ClockWidgetGlass.level(context, id)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChip("Solid", solid) { ClockWidgetGlass.setSolid(context, id, true) }
                    com.hoisly.launcher.lockscreen.ClockGlassLevel.entries.forEach { value ->
                        CompactChip(
                            if (value == com.hoisly.launcher.lockscreen.ClockGlassLevel.Strong) "Blur kuat" else value.label,
                            level == value && !solid,
                        ) { ClockWidgetGlass.setSolid(context, id, false); ClockWidgetGlass.set(context, id, value) }
                    }
                }
                if (!solid) {
                    val bright = ClockWidgetGlass.bright(context, id)
                    CompactRow("Perak ${(bright * 100).toInt()}%") { AuroraSlider(bright, { ClockWidgetGlass.setBright(context, id, it) }) }
                }
            }
            if (clockWidget && tab == 2) {
                val px = ClockWidgetGlass.widen(context, id)
                CompactRow("Lebar ${px.toInt()} px") {
                    AuroraSlider(px, { ClockWidgetGlass.setWiden(context, id, it) }, valueRange = 0f..com.hoisly.launcher.lockscreen.MAX_WIDEN_PX)
                }
            }
            if (!clockWidget && !lockId && tab == 2) {
                CompactRow("Putih") {
                    ColorSlider(WidgetColors.white(id), listOf(Color(0x33FFFFFF), Color.White), Color.White, { WidgetColors.setWhite(id, it) }, save)
                }
                CompactRow("Hitam") {
                    ColorSlider(WidgetColors.black(id), listOf(Color(0x33000000), Color.Black), Color.Black, { WidgetColors.setBlack(id, it) }, save)
                }
            }
        }
    }
    if (inline) {
        // No Dialog window here: the Notification Center can live in an overlay window, where a Dialog cannot open.
        Box(Modifier.fillMaxSize().pointerInput(id) { detectTapGestures { close() } }, contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.pointerInput(Unit) { detectTapGestures { } }) { panel() }
        }
    } else {
        com.hoisly.launcher.ui.glass.GlassDialogHost(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false), morph = false) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                window?.setDimAmount(0f)
                window?.setGravity(android.view.Gravity.BOTTOM)
            }
            panel()
        }
    }
}

@Composable
private fun ColorSlider(fraction: Float, colors: List<Color>, thumb: Color, onChange: (Float) -> Unit, onDone: () -> Unit) {
    AuroraSlider(fraction, onChange, onValueChangeFinished = onDone, trackBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(colors))
}
