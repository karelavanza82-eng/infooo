package com.hoisly.launcher.lockscreen

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.settings.IosSlider
import com.hoisly.launcher.ui.settings.IosSwitch
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors
import com.hoisly.launcher.ui.aurora.AuroraSlider
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Clock fonts offered in the editor: the Hoisly default and the two tall ones. The second value is only the font used to DRAW
 * the "12" preview (the Hoisly font's own digits are tiny there); the clock itself keeps the real font of each choice.
 */
private val FONT_CHOICES = listOf(
    "original" to R.font.lock_sf_ui,
)

/** Ready-made colours of the clock. Any other colour is mixed with the Warna / Kepekatan / Terang sliders. */
private val PRESETS: List<Color> = listOf(Color.Black,
    Color(0xFFFEFEFE), Color(0xFFB8F1FF), Color(0xFF5CE1E6), Color(0xFF7DFFB2), Color(0xFFE5FF7A), Color(0xFFFFE3A3),
    Color(0xFFFFB38A), Color(0xFFFF6B81), Color(0xFFF58CFF), Color(0xFFB69CFF), Color(0xFF6F8CFF), Color(0xFF1B2340),
)

private fun hsvOf(c: Color?): FloatArray {
    val out = floatArrayOf(200f, 0.55f, 1f)
    if (c != null) android.graphics.Color.colorToHSV(c.toArgb(), out)
    return out
}

/**
 * The lock-screen clock editor, kept simple (like the iOS "Font & Color" sheet): the digits "12" in every font, the thickness
 * slider, the colours and, once a colour is picked, one dark / light slider. It floats over the lock screen on frosted glass.
 * Tap outside to close.
 */
@Composable
internal fun LockClockFontColorPanel(
    font: String,
    onFont: (String) -> Unit,
    weight: Float,
    onWeightChange: (Float) -> Unit,
    onWeightDone: () -> Unit,
    look: String,
    onLook: (String) -> Unit,
    gap: Float,
    onGapChange: (Float) -> Unit,
    onGapDone: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    /** null = slider ukuran disembunyikan (Notification Center). */
    scale: Float? = null,
    onScaleChange: (Float) -> Unit = {},
    onScaleDone: () -> Unit = {},
    /** Which stored colour this panel edits (the lock screen and the Notification Center keep their own). */
    colorId: String = LOCK_CLOCK_COLOR_ID,
    /** The "distance from the status bar" slider only exists on the lock screen. */
    showGap: Boolean = true,
    compact: Boolean = false,
    /** null = tombol kecilkan jam disembunyikan. */
    onCompact: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val white = Color.White
    val stored = WidgetColors.text(colorId)
    var drag by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { ClockGlassParams.load(context) }
    fun close() { WidgetColors.save(context, colorId); onClose() }
    // Liquid glass Hoisly; kadar blur tetap mengikuti setelan Hoisly.
    val glassStyle = LocalGlassStyle.current
    CompositionLocalProvider(LocalGlassStyle provides glassStyle) {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(10.dp)
                .graphicsLayer { translationY = drag }
                .glass(RoundedCornerShape(36.dp), tint = Color.Black.copy(alpha = 0.10f), profile = GlassProfile.Panel)
                .pointerInput(Unit) { detectTapGestures { } }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (drag > 70.dp.toPx()) close() else drag = 0f },
                        onDragCancel = { drag = 0f },
                    ) { change, dy -> change.consume(); drag = (drag + dy).coerceAtLeast(0f) }
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(white.copy(alpha = 0.45f)))
            Box(Modifier.fillMaxWidth().height(42.dp), contentAlignment = Alignment.Center) {
                RoundIcon(Modifier.align(Alignment.CenterStart), false, {}) {
                    val st = Stroke(1.7.dp.toPx())
                    drawCircle(white, style = st)
                    drawOval(white, Offset(size.width * 0.27f, 0f), Size(size.width * 0.46f, size.height), style = st)
                    drawLine(white, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), st.width)
                }
                Text("Font & Color", color = white, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (onCompact != null) RoundIcon(Modifier.align(Alignment.CenterEnd), compact, onCompact) {
                    val h = size.height * 0.38f
                    val r = CornerRadius(3.dp.toPx())
                    drawRoundRect(white, Offset(0f, size.height * 0.08f), Size(size.width, h), r)
                    drawRoundRect(white, Offset(0f, size.height * 0.54f), Size(size.width, h), r)
                }
            }
            // Lock screen: bawaan, semua font sendiri, lalu tombol tambah. Notification Center hanya yang bawaan.
            val sheetContext = LocalContext.current
            val version = CustomClockFont.version
            val fonts = remember(version) { CustomClockFont.list(sheetContext) }
            var toDelete by remember(version) { mutableStateOf<java.io.File?>(null) }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FontTile(!showGap || font != "custom", "", R.font.hoisly_lock_clock, weight) { onFont("original") }
                if (showGap) {
                    fonts.forEach { file ->
                        val active = remember(version) { CustomClockFont.isActive(sheetContext, file) }
                        OwnFontTile(font == "custom" && active, file, onLongClick = { toDelete = file }) {
                            if (CustomClockFont.select(sheetContext, file)) onFont("custom")
                        }
                    }
                    FontTile(false, "Tambah", null, weight) { FontPickActivity.start(sheetContext) }
                }
            }
            toDelete?.let { file ->
                Text("Hapus \"${file.name}\"?", color = Color(0xFFFF6B81), fontSize = 14.sp,
                    modifier = Modifier.clickable {
                        if (font == "custom" && CustomClockFont.isActive(sheetContext, file)) onFont("original")
                        CustomClockFont.delete(sheetContext, file)
                    })
            }
            WeightSlider(weight, onWeightChange, onWeightDone)
            if (scale != null) {
                Text("Ukuran  ${(scale * 100).toInt()}%", color = white, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                IosSlider(
                    value = scale, valueRange = 0.5f..1f,
                    onValueChange = onScaleChange, onValueChangeFinished = onScaleDone, onValueChangeCancelled = onScaleDone,
                    color = white.copy(alpha = 0.9f), trackColor = white.copy(alpha = 0.25f),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(white.copy(alpha = 0.15f)))
            ClockColorPicker(stored, colorId)
            // Seperti iOS: kiri = kaca jernih, kanan = buram.
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
                listOf(true to "Glass", false to "Solid").forEach { (value, name) ->
                    Box(
                        Modifier.width(120.dp).clip(CircleShape)
                            .background(if (ClockGlassParams.liquid == value) white.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { ClockGlassParams.liquid = value; ClockGlassParams.save(context) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(name, color = white, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            // Pilihan gaya kaca, hanya muncul kalau Glass dipilih.
            if (ClockGlassParams.liquid) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.Center) {
                ClockGlassLevel.entries.forEach { value ->
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(if (ClockGlassParams.level == value) white.copy(alpha = 0.22f) else Color.Transparent)
                            .clickable { ClockGlassParams.level = value; ClockGlassParams.save(context) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(value.label, color = white, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
            }
            // Jarak jam dari status bar (tidak ada di iOS, dipertahankan agar fiturnya tidak hilang).
            if (showGap) IosSlider(
                value = gap.coerceIn(0f, 200f), valueRange = 0f..200f,
                onValueChange = onGapChange, onValueChangeFinished = onGapDone, onValueChangeCancelled = onGapDone,
                color = white.copy(alpha = 0.9f), trackColor = white.copy(alpha = 0.25f),
            )
        }
    }
    }
}

/** 8 warna bawaan + 144 warna, 3 baris geser ke samping; di bawahnya slider warna dan gelap-terang. */
private val CLOCK_GRID: List<Color?> = buildList {
    add(null)
    addAll(PRESETS)
    while (size % 3 != 0) add(Color.White)
    for (h in 0 until 36) {
        add(Color.hsv(h * 10f, 0.35f, 1f))
        add(Color.hsv(h * 10f, 0.70f, 1f))
        add(Color.hsv(h * 10f, 0.90f, 0.65f))
    }
    for (v in listOf(0.85f, 0.65f, 0.45f)) add(Color.hsv(0f, 0f, v))
}

@Composable
private fun ClockColorPicker(stored: Color?, colorId: String) {
    val context = LocalContext.current
    val hsl = remember(stored) {
        val hsv = floatArrayOf(200f, 0f, 1f)
        stored?.let { android.graphics.Color.colorToHSV(it.toArgb(), hsv) }
        hsv[0] to (hsv[2] * (1f - hsv[1] / 2f)).coerceIn(0f, 1f)
    }
    // Hue disimpan sendiri supaya tidak hilang saat digeser ke hitam atau putih.
    var hue by remember { mutableFloatStateOf(hsl.first) }
    var shade by remember { mutableFloatStateOf(hsl.second) }
    fun mixed() = if (shade < 0.5f) Color.hsv(hue, 1f, shade * 2f) else Color.hsv(hue, 2f - shade * 2f, 1f)
    fun save() = WidgetColors.save(context, colorId)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CLOCK_GRID.chunked(3).forEach { column ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                column.forEach { c ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .clickable {
                                c?.let {
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(it.toArgb(), hsv)
                                    hue = hsv[0]
                                    shade = (hsv[2] * (1f - hsv[1] / 2f)).coerceIn(0f, 1f)
                                }
                                WidgetColors.set(colorId, true, c)
                                save()
                            }
                            .then(if (stored == c) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                            .padding(4.dp).clip(CircleShape)
                            .background(if (c != null) SolidColor(c) else Brush.linearGradient(listOf(Color(0xFF8E7A9E), Color(0xFFD19A80)))),
                    )
                }
            }
        }
    }
    AuroraSlider(
        value = hue / 360f,
        onValueChange = { hue = it * 359.9f; if (shade > 0.9f || shade < 0.1f) shade = 0.6f; WidgetColors.set(colorId, true, mixed()) },
        onValueChangeFinished = { save() },
        trackBrush = Brush.horizontalGradient(List(13) { Color.hsv(it * 30f % 360f, 1f, 1f) }),
    )
    AuroraSlider(
        value = shade,
        onValueChange = { shade = it; WidgetColors.set(colorId, true, mixed()) },
        onValueChangeFinished = { save() },
        trackBrush = Brush.horizontalGradient(listOf(Color.Black, Color.hsv(hue, 1f, 1f), Color.White)),
    )
}

@Composable
private fun FontTile(selected: Boolean, label: String, fontRes: Int?, weight: Float, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1f else 0.9f, spring(dampingRatio = 0.55f, stiffness = 350f), label = "font")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                .size(78.dp, 64.dp)
                .border(2.dp, Color.White.copy(alpha = if (selected) 0.6f else 0f), iosCorner(16.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            // Digambar dengan perender jam yang sama, jadi bentuk angkanya persis seperti di lock screen.
            if (fontRes == null) Text("+", color = Color.White, fontSize = 34.sp)
            else HoislySolidClock("12", Color.White, Modifier.size(56.dp, 42.dp), fontRes, weight, true) { 0f }
        }
        if (label.isNotEmpty()) Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OwnFontTile(selected: Boolean, file: java.io.File, onLongClick: () -> Unit, onClick: () -> Unit) {
    val family = remember(file) {
        runCatching { FontFamily(android.graphics.Typeface.Builder(file).build()!!) }.getOrDefault(FontFamily.Default)
    }
    Column(Modifier.width(78.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(78.dp, 64.dp)
                .border(2.dp, Color.White.copy(alpha = if (selected) 0.6f else 0f), iosCorner(16.dp))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.text.BasicText(
                "12", style = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 40.sp, fontFamily = family),
            )
        }
    }
}

@Composable
private fun RoundIcon(modifier: Modifier, active: Boolean, onClick: () -> Unit, icon: DrawScope.() -> Unit) {
    Box(
        modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = if (active) 0.28f else 0.08f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(22.dp), icon) }
}

/** Thickness slider: the knob moves smoothly, the digits are only rebuilt ~20 times over the whole slider. */
@Composable
private fun WeightSlider(weight: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    val step = (MAX_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT) / 20f
    var local by remember { mutableFloatStateOf(weight) }
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(weight) { if (!held) local = weight }
    IosSlider(
        value = local,
        onValueChange = { v ->
            held = true
            local = v
            val snapped = (MIN_CLOCK_WEIGHT + Math.round((v - MIN_CLOCK_WEIGHT) / step) * step).coerceIn(MIN_CLOCK_WEIGHT, MAX_CLOCK_WEIGHT)
            if (snapped != weight) onChange(snapped)
        },
        onValueChangeFinished = { held = false; onDone() },
        onValueChangeCancelled = { held = false; onDone() },
        valueRange = MIN_CLOCK_WEIGHT..MAX_CLOCK_WEIGHT,
        color = Color.White.copy(alpha = 0.9f),
        trackColor = Color.White.copy(alpha = 0.25f),
    )
}
