package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.data.WidgetPhotos
import com.hoisly.launcher.R
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetSize
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// ---------------------------------------------------------------------------------------------
// Config of a Countdown widget. It is stored as one string in WidgetItem.quoteText, so no new
// layout fields are needed: "title|epochDay|MODE|PALETTE|TEXT|emoji".
// ---------------------------------------------------------------------------------------------

internal enum class RefMode(@StringRes val labelRes: Int) {
    PASSED(R.string.ref_mode_passed), UNTIL(R.string.ref_mode_until), AGE(R.string.ref_mode_age),
    YEAR(R.string.ref_mode_year), MONTH(R.string.ref_mode_month), DAY(R.string.ref_mode_day),
    /** Countdown with a progress bar over a photo background. */
    EVENT(R.string.ref_mode_event),
}

/** [STYLE] = use the widget's own Light / Dark / Glass style; the others are the solid cards of the reference. */
// New countdowns start on STYLE so the Liquid / Frosted / Dark / Light choice of the gallery actually shows; a solid colour is opt-in.
internal enum class RefPalette(@StringRes val labelRes: Int, val bg: Color?) {
    STYLE(R.string.ref_palette_style, null),
    WHITE(R.string.ref_palette_white, Color(0xFFFFFFFF)),
    BLACK(R.string.ref_palette_black, Color(0xFF111113)),
    BLUE(R.string.ref_palette_blue, Color(0xFF0A6CFF)),
    TEAL(R.string.ref_palette_teal, Color(0xFF1B8F9B)),
    ORANGE(R.string.ref_palette_orange, Color(0xFFE9794B)),
}

/** How the texts are coloured: palette ink, the wallpaper's colour, or colourful like the reference. */
internal enum class RefText(@StringRes val labelRes: Int) {
    DEFAULT(R.string.ref_text_default), WALLPAPER(R.string.ref_text_wallpaper), COLORFUL(R.string.ref_text_colorful),
}

internal data class RefConfig(
    val title: String,
    val epochDay: Long,
    val mode: RefMode,
    val palette: RefPalette,
    val text: RefText,
    val emoji: String,
    /** Day an [RefMode.EVENT] started counting; its progress bar runs from here to [epochDay]. */
    val startDay: Long = LocalDate.now().toEpochDay(),
) {
    fun encode(): String = listOf(clean(title), epochDay, mode.name, palette.name, text.name, clean(emoji), startDay).joinToString("|")

    private fun clean(value: String) = value.replace('|', ' ').replace('\n', ' ')

    companion object {
        fun default(): RefConfig = RefConfig("Work from home", LocalDate.now().toEpochDay() - 239, RefMode.PASSED, RefPalette.STYLE, RefText.DEFAULT, "🏡")

        /** [keepBlank] is for the editor, where the title may be empty while typing. */
        fun parse(raw: String?, keepBlank: Boolean = false): RefConfig {
            val base = default()
            if (raw.isNullOrBlank()) return base
            val p = raw.split('|')
            fun <T : Enum<T>> pick(index: Int, values: Array<T>, fallback: T): T = values.firstOrNull { it.name == p.getOrNull(index) } ?: fallback
            return RefConfig(
                title = p.getOrNull(0)?.takeIf { keepBlank || it.isNotBlank() } ?: base.title,
                epochDay = p.getOrNull(1)?.toLongOrNull() ?: base.epochDay,
                mode = pick(2, RefMode.entries.toTypedArray(), base.mode),
                palette = pick(3, RefPalette.entries.toTypedArray(), base.palette),
                text = pick(4, RefText.entries.toTypedArray(), base.text),
                emoji = p.getOrNull(5) ?: base.emoji,
                startDay = p.getOrNull(6)?.toLongOrNull() ?: base.startDay,
            )
        }
    }
}

internal fun WidgetEntry.refConfig(): RefConfig = RefConfig.parse(quoteText?.substringBefore('\n'))

internal const val REF_LIST_ROWS = 3

/** The three rows of a [com.hoisly.launcher.data.WidgetKind.CountdownList], one encoded [RefConfig] per line. */
internal fun refRows(raw: String?): List<RefConfig> {
    val today = LocalDate.now()
    val defaults = listOf(
        RefConfig("Peach", today.toEpochDay() - 321, RefMode.AGE, RefPalette.BLUE, RefText.DEFAULT, "🐱"),
        RefConfig("${today.year}", today.toEpochDay(), RefMode.YEAR, RefPalette.BLUE, RefText.DEFAULT, ""),
        RefConfig("Work from home", today.toEpochDay() - 239, RefMode.PASSED, RefPalette.BLUE, RefText.DEFAULT, "🏡"),
    )
    val lines = raw?.split('\n').orEmpty()
    return List(REF_LIST_ROWS) { i -> lines.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { RefConfig.parse(it) } ?: defaults[i] }
}

// ---------------------------------------------------------------------------------------------
// Values
// ---------------------------------------------------------------------------------------------

internal data class RefWords(val days: String, val yearsOld: String, val passed: String, val inWord: String)

internal data class RefValue(
    val number: String,
    val unit: String,
    val subtitle: String,
    /** 0..1 for rings, bars and dots; null when the mode has none. */
    val fraction: Float?,
    val dots: Pair<Int, Int>? = null,
)

private fun fmtDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))

@Composable
private fun refWords() = RefWords(
    stringResource(R.string.ref_unit_days), stringResource(R.string.ref_unit_years_old),
    stringResource(R.string.ref_passed), stringResource(R.string.ref_in),
)

internal fun refValue(cfg: RefConfig, now: LocalDateTime, words: RefWords): RefValue {
    val today = now.toLocalDate()
    val epochToday = today.toEpochDay()
    return when (cfg.mode) {
        RefMode.PASSED -> {
            val days = epochToday - cfg.epochDay
            RefValue(days.coerceAtLeast(0).toString(), words.days, "${fmtDate(cfg.epochDay)} · ${words.passed}", null)
        }
        RefMode.UNTIL -> {
            val days = cfg.epochDay - epochToday
            RefValue(days.coerceAtLeast(0).toString(), words.days, "${fmtDate(cfg.epochDay)} · ${if (days >= 0) words.inWord else words.passed}", null)
        }
        RefMode.EVENT -> {
            val days = cfg.epochDay - epochToday
            val span = cfg.epochDay - cfg.startDay
            val fraction = if (days <= 0 || span <= 0) 1f else ((epochToday - cfg.startDay).toFloat() / span).coerceIn(0f, 1f)
            RefValue(days.coerceAtLeast(0).toString(), words.days, "${fmtDate(cfg.epochDay)} · ${if (days >= 0) words.inWord else words.passed}", fraction)
        }
        RefMode.AGE -> {
            val days = (epochToday - cfg.epochDay).coerceAtLeast(0)
            RefValue(String.format(Locale.US, "%.2f", days / 365.25), words.yearsOld, "${fmtDate(cfg.epochDay)} · $days ${words.days}", null)
        }
        RefMode.YEAR -> {
            val length = today.lengthOfYear()
            val day = today.dayOfYear
            val fraction = ((day - 1) + (now.hour * 60 + now.minute) / 1440f) / length
            RefValue(String.format(Locale.US, "%.2f", fraction * 100), "%", "${day}d/${length}d · ${words.passed}", fraction)
        }
        RefMode.MONTH -> {
            val length = today.lengthOfMonth()
            val day = today.dayOfMonth
            val fraction = ((day - 1) + (now.hour * 60 + now.minute) / 1440f) / length
            RefValue("${(fraction * 100).toInt()}", "%", "${day}d/${length}d · ${words.passed}", fraction, day to length)
        }
        RefMode.DAY -> {
            val minutes = now.hour * 60 + now.minute
            val fraction = minutes / 1440f
            RefValue("${(fraction * 100).toInt()}", "%", "${now.hour}h/24h · ${words.passed}", fraction)
        }
    }
}

private val ColorfulTitles = listOf(Color(0xFFD7F34A), Color(0xFFFF5A52), Color(0xFF5AD7FF), Color(0xFFFFB347), Color(0xFFB794FF), Color(0xFF5CE08A))
private val ColorfulNumbers = listOf(Color(0xFF9AA6FF), Color(0xFFFF7ACB), Color(0xFFFFE066), Color(0xFF6EE7B7), Color(0xFFFF9F7A), Color(0xFF7ABBFF))

/** Colours of the three texts of a card: title, big number, the small grey lines. */
private data class RefInk(val title: Color, val number: Color, val dim: Color)

internal fun readableInk(color: Color, onDark: Boolean): Color {
    var c = color
    if (onDark && c.luminance() < 0.55f) c = androidx.compose.ui.graphics.lerp(c, Color.White, 0.55f)
    if (!onDark && c.luminance() > 0.35f) c = androidx.compose.ui.graphics.lerp(c, Color.Black, 0.55f)
    return c
}

@Composable
private fun refInk(cfg: RefConfig, base: Color, onDark: Boolean): RefInk {
    val dim = base.copy(alpha = 0.55f)
    return when (cfg.text) {
        RefText.DEFAULT -> RefInk(base, base, dim)
        RefText.WALLPAPER -> {
            val tint = readableInk(LocalWidgetTint.current, onDark)
            RefInk(base, tint, tint.copy(alpha = 0.7f))
        }
        RefText.COLORFUL -> {
            val seed = (cfg.title.hashCode() and 0x7fffffff)
            val t = ColorfulTitles[seed % ColorfulTitles.size]
            val n = ColorfulNumbers[(seed / 7) % ColorfulNumbers.size]
            RefInk(readableInk(t, onDark), readableInk(n, onDark), dim)
        }
    }
}

/** Solid card of the palette, or null when the widget's own style draws the background. */
internal fun refPaletteBackground(entry: WidgetEntry): Color? = entry.refConfig().palette.bg

// ---------------------------------------------------------------------------------------------
// Countdown / progress widget
// ---------------------------------------------------------------------------------------------

@Composable
internal fun CountdownWidget(entry: WidgetEntry) {
    val cfg = remember(entry.quoteText) { entry.refConfig() }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(cfg.mode) {
        while (true) {
            now = LocalDateTime.now()
            delay(if (cfg.mode == RefMode.DAY || cfg.mode == RefMode.YEAR) 60_000L else 300_000L)
        }
    }
    val words = refWords()
    val value = remember(cfg, now, words) { refValue(cfg, now, words) }
    val context = LocalContext.current
    val generation = WidgetPhotos.generation
    val photo by produceState<ImageBitmap?>(null, entry.id, entry.photo, generation) {
        this.value = if (entry.photo == null) null else WidgetPhotos.load(context, entry.id)?.asImageBitmap()
    }
    // A photo or an event draws its own dark background, so its ink is always light.
    val overImage = entry.photo != null || cfg.mode == RefMode.EVENT
    val onDark = overImage || (cfg.palette.bg?.let { it.luminance() < 0.5f } ?: (LocalWidgetForeground.current.luminance() > 0.5f))
    val base = if (overImage) Color.White
        else cfg.palette.bg?.let { if (onDark) Color.White else Color(0xFF111113) } ?: LocalWidgetForeground.current
    val customInk = LocalCustomInk.current
    val ink: RefInk = if (customInk != null) RefInk(customInk, customInk, customInk.copy(alpha = 0.55f)) else refInk(cfg, base, onDark)
    if (overImage) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3A3A3C), Color(0xFF111113))))) {
            photo?.let {
                Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
            }
        }
    }
    if (cfg.mode == RefMode.EVENT && (entry.size == WidgetSize.Small || entry.size == WidgetSize.Medium)) {
        EventCountdown(cfg, value, ink, wide = entry.size == WidgetSize.Medium)
        return
    }
    when (entry.size) {
        WidgetSize.Tall -> TallCountdown(cfg, value, ink, small = true)
        WidgetSize.TallLarge -> TallCountdown(cfg, value, ink, small = false)
        WidgetSize.Medium -> MediumCountdown(cfg, value, ink)
        else -> SmallCountdown(cfg, value, ink)
    }
}

/** The marathon card of the reference: title on top, yellow number and a progress bar at the bottom. */
@Composable
private fun EventCountdown(cfg: RefConfig, value: RefValue, ink: RefInk, wide: Boolean) {
    val number = if (cfg.text == RefText.DEFAULT) Color(0xFFFFD60A) else ink.number
    val bar: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.height(6.dp).background(Color.White.copy(alpha = 0.3f), CircleShape)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((value.fraction ?: 0f).coerceIn(0.02f, 1f)).background(Color.White, CircleShape))
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(cfg.title, color = ink.title, fontSize = if (wide) 24.sp else 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(value.subtitle, color = ink.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value.number, color = number, fontSize = if (wide) 52.sp else 40.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Text(value.unit, color = ink.dim, fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(bottom = 8.dp))
            if (wide) {
                Spacer(Modifier.width(18.dp))
                bar(Modifier.weight(1f).align(Alignment.CenterVertically))
            }
        }
        if (!wide) bar(Modifier.fillMaxWidth())
    }
}

/** Three countdowns in one card, one row each. */
@Composable
internal fun CountdownListWidget(entry: WidgetEntry) {
    val rows = remember(entry.quoteText) { refRows(entry.quoteText) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(60_000L)
        }
    }
    val words = refWords()
    val card = rows[0].palette.bg
    val onDark = card?.let { it.luminance() < 0.5f } ?: (LocalWidgetForeground.current.luminance() > 0.5f)
    val base = LocalCustomInk.current ?: card?.let { if (onDark) Color.White else Color(0xFF111113) } ?: LocalWidgetForeground.current
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp)) {
        rows.forEach { cfg ->
            val value = refValue(cfg, now, words)
            val ink = refInk(cfg, base, onDark)
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { RefIcon(cfg, value, ink, 28.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(cfg.title, color = ink.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(value.subtitle, color = ink.dim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(value.number, color = ink.number, fontSize = 22.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(value.unit, color = ink.dim, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun RefIcon(cfg: RefConfig, value: RefValue, ink: RefInk, size: Dp) {
    val fraction = value.fraction
    if (fraction != null && cfg.mode != RefMode.MONTH) {
        val ring = if (cfg.mode == RefMode.DAY) Color(0xFF30D158) else Color(0xFFFFD60A)
        Canvas(Modifier.size(size)) {
            val stroke = size.toPx() * 0.17f
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            val tl = Offset(stroke / 2, stroke / 2)
            drawArc(ring.copy(alpha = 0.25f), 0f, 360f, false, tl, arc, style = Stroke(stroke))
            drawArc(ring, -90f, 360f * fraction, false, tl, arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    } else if (cfg.emoji.isNotBlank()) {
        Text(cfg.emoji, fontSize = (size.value * 0.9f).sp, maxLines = 1)
    }
}

@Composable
private fun SmallCountdown(cfg: RefConfig, value: RefValue, ink: RefInk) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        if (cfg.mode == RefMode.MONTH && value.dots != null) {
            DotsGrid(value.dots.first, value.dots.second, ink.number, Modifier.fillMaxWidth())
        } else {
            RefIcon(cfg, value, ink, 30.dp)
        }
        Spacer(Modifier.weight(1f))
        Text(cfg.title, color = ink.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value.subtitle, color = ink.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value.number, color = ink.number, fontSize = 46.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Text(value.unit, color = ink.dim, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun MediumCountdown(cfg: RefConfig, value: RefValue, ink: RefInk) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RefIcon(cfg, value, ink, 28.dp)
            if (cfg.mode != RefMode.MONTH && (value.fraction != null || cfg.emoji.isNotBlank())) Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(cfg.title, color = ink.title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value.subtitle, color = ink.dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.weight(1f))
        if (cfg.mode == RefMode.MONTH && value.dots != null) {
            DotsGrid(value.dots.first, value.dots.second, ink.number, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value.number, color = ink.number, fontSize = 52.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Text(value.unit, color = ink.dim, fontSize = 17.sp, maxLines = 1, modifier = Modifier.padding(bottom = 9.dp))
            Spacer(Modifier.weight(1f))
            val f = value.fraction
            if (f != null && cfg.mode != RefMode.MONTH) {
                Box(Modifier.width(120.dp).height(5.dp).padding(bottom = 0.dp).background(ink.dim.copy(alpha = 0.3f), CircleShape).align(Alignment.CenterVertically)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(f.coerceIn(0.02f, 1f)).background(ink.number, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun TallCountdown(cfg: RefConfig, value: RefValue, ink: RefInk, small: Boolean) {
    val pad = if (small) 6.dp else 14.dp
    Column(
        Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (small) 12.dp else 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (cfg.mode == RefMode.MONTH && value.dots != null) {
            DotsGrid(value.dots.first, value.dots.second, ink.number, Modifier.fillMaxWidth())
        } else {
            RefIcon(cfg, value, ink, if (small) 28.dp else 40.dp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.number, color = ink.number, fontSize = if (small) 26.sp else 46.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(value.unit, color = ink.dim, fontSize = if (small) 11.sp else 15.sp, maxLines = 1)
        }
        Text(
            cfg.title, color = ink.title, fontSize = if (small) 12.sp else 17.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The dotted month calendar of the reference: filled dots are the days that passed. */
@Composable
private fun DotsGrid(passed: Int, total: Int, color: Color, modifier: Modifier) {
    Canvas(modifier.height(24.dp)) {
        val perRow = 10
        val rows = (total + perRow - 1) / perRow
        val gap = size.width / perRow
        val r = (gap * 0.22f).coerceAtMost(size.height / (rows * 2.6f))
        for (i in 0 until total) {
            val x = gap * (i % perRow) + gap / 2
            val y = size.height / rows * (i / perRow) + size.height / rows / 2
            drawCircle(if (i < passed) color else color.copy(alpha = 0.25f), r, Offset(x, y))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Device battery (phone, earbuds, case, Bluetooth)
// ---------------------------------------------------------------------------------------------

private data class DeviceBatteries(val phone: Int, val charging: Boolean, val earbuds: Int?, val case: Int?, val bluetoothOn: Boolean)

private fun readBluetooth(context: Context): Triple<List<Int>, Boolean, Boolean> {
    val adapter: BluetoothAdapter? = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    val on = adapter?.isEnabled == true
    val granted = android.os.Build.VERSION.SDK_INT < 31 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    if (!on || !granted) return Triple(emptyList(), on, granted)
    // BluetoothDevice.isConnected / getBatteryLevel are hidden but still work through reflection on most phones; -1 = unknown.
    val levels = runCatching {
        adapter!!.bondedDevices.filter { d ->
            runCatching { BluetoothDevice::class.java.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)
        }.mapNotNull { d ->
            runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(d) as Int }.getOrNull()?.takeIf { it in 0..100 }
        }
    }.getOrDefault(emptyList())
    return Triple(levels, on, granted)
}

@Composable
private fun rememberDeviceBatteries(): DeviceBatteries {
    val context = LocalContext.current
    var phone by remember { mutableStateOf(0 to false) }
    var bt by remember { mutableStateOf(Triple(emptyList<Int>(), false, true)) }
    DisposableEffect(context) {
        fun update(intent: Intent?) {
            intent ?: return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            phone = (level * 100 / scale) to (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = update(intent)
        }
        update(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(context) {
        while (true) {
            bt = readBluetooth(context)
            delay(20_000)
        }
    }
    return DeviceBatteries(phone.first, phone.second, bt.first.getOrNull(0), bt.first.getOrNull(1), bt.second)
}

@Composable
private fun BatteryRing(level: Int?, ring: Color, size: Dp, label: String?, fg: Color, glyph: @Composable () -> Unit, charging: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = this.size.width * 0.1f
                val arc = Size(this.size.width - stroke, this.size.height - stroke)
                val tl = Offset(stroke / 2, stroke / 2)
                drawArc(Color(0xFF8E8E93).copy(alpha = 0.35f), 0f, 360f, false, tl, arc, style = Stroke(stroke))
                if (level != null) drawArc(ring, -90f, 360f * level / 100f, false, tl, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            glyph()
            if (charging) {
                Icon(Icons.Rounded.Bolt, null, tint = fg, modifier = Modifier.align(Alignment.TopEnd).size(size * 0.28f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label ?: level?.let { "$it %" } ?: "—", color = fg, fontSize = (size.value * 0.27f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
internal fun DeviceBatteryWidget(size: WidgetSize) {
    val b = rememberDeviceBatteries()
    val fg = LocalWidgetForeground.current
    val green = Color(0xFF30D158)
    val red = Color(0xFFFF453A)
    val phoneColor = if (b.phone <= 20 && !b.charging) red else green
    when (size) {
        WidgetSize.Medium -> Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BatteryRing(b.phone, phoneColor, 62.dp, null, fg, { Icon(Icons.Rounded.Smartphone, null, tint = fg.copy(alpha = 0.85f), modifier = Modifier.size(26.dp)) }, b.charging)
            BatteryRing(b.earbuds, green, 62.dp, null, fg, { Icon(Icons.Rounded.Headphones, null, tint = fg, modifier = Modifier.size(26.dp)) })
            BatteryRing(b.case, green, 62.dp, null, fg, { Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(24.dp)) })
            BatteryRing(if (b.bluetoothOn) 100 else 0, green, 62.dp, if (b.bluetoothOn) "On" else "Off", fg, { Icon(Icons.Rounded.Bluetooth, null, tint = fg, modifier = Modifier.size(26.dp)) })
        }
        WidgetSize.Tall -> Column(Modifier.fillMaxSize().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            BatteryRing(b.phone, phoneColor, 46.dp, null, fg, { Icon(Icons.Rounded.Smartphone, null, tint = fg.copy(alpha = 0.85f), modifier = Modifier.size(20.dp)) }, b.charging)
            BatteryRing(b.earbuds, green, 46.dp, null, fg, { Icon(Icons.Rounded.Headphones, null, tint = fg, modifier = Modifier.size(20.dp)) })
        }
        else -> Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BatteryRing(b.phone, phoneColor, 56.dp, null, fg, { Icon(Icons.Rounded.Smartphone, null, tint = fg.copy(alpha = 0.85f), modifier = Modifier.size(24.dp)) }, b.charging)
                BatteryRing(b.earbuds, green, 56.dp, null, fg, { Icon(Icons.Rounded.Headphones, null, tint = fg, modifier = Modifier.size(24.dp)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                BatteryRing(b.case, green, 56.dp, null, fg, { Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(22.dp)) })
                BatteryRing(if (b.bluetoothOn) 100 else 0, green, 56.dp, if (b.bluetoothOn) "On" else "Off", fg, { Icon(Icons.Rounded.Bluetooth, null, tint = fg, modifier = Modifier.size(24.dp)) })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Big date ("Mon Mar 30")
// ---------------------------------------------------------------------------------------------

@Composable
internal fun DateBigWidget(size: WidgetSize) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000)
        }
    }
    val locale = Locale.getDefault()
    val weekday = today.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    val month = today.month.getDisplayName(TextStyle.SHORT, locale)
    val fg = LocalWidgetForeground.current
    val tall = size == WidgetSize.Tall
    Column(
        Modifier.fillMaxSize().padding(if (tall) 4.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (tall) {
            Text(weekday, color = Color(0xFFFF453A), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(month, color = Color(0xFF8E8E93), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        } else {
            Row {
                Text(weekday, color = Color(0xFFFF453A), fontSize = if (size == WidgetSize.Medium) 26.sp else 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.width(8.dp))
                Text(month, color = Color(0xFF8E8E93), fontSize = if (size == WidgetSize.Medium) 26.sp else 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
        Text(
            today.dayOfMonth.toString(), color = fg,
            fontSize = when (size) { WidgetSize.Tall -> 44.sp; WidgetSize.Medium -> 96.sp; else -> 92.sp },
            fontWeight = FontWeight.Medium, maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Album art card (the memory-photo card of the reference, with the song's cover instead of a photo)
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AlbumArtWidget(size: WidgetSize) {
    val music = rememberMusicState()
    val playing = music.playing
    val isPlaying = rememberEffectivePlaying(playing)
    val art = playing?.artwork
    Box(Modifier.fillMaxSize()) {
        if (art != null) {
            Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
            }
        }
        // Soft shade under the text, like the reference's photo.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.62f))))
        val tall = size == WidgetSize.Tall
        val title = playing?.title ?: "Not Playing"
        val artist = playing?.artist.orEmpty()
        if (tall) {
            Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(artist, color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            val big = size != WidgetSize.Small
            Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 14.dp, end = 76.dp)) {
                Text(title, color = Color.White, fontSize = if (big) 26.sp else 22.sp, lineHeight = if (big) 28.sp else 24.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(artist, color = Color.White.copy(alpha = 0.8f), fontSize = if (big) 17.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp).size(if (big) 54.dp else 46.dp)
                    .background(Color.White.copy(alpha = 0.32f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(if (big) 30.dp else 26.dp))
            }
        }
    }
}
