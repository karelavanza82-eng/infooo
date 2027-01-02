package com.hoisly.launcher.lockscreen

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.nativeCanvas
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
import com.hoisly.launcher.ui.aurora.AuroraSlider
import com.hoisly.launcher.ui.settings.IosSlider
import com.hoisly.launcher.ui.settings.IosSwitch
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Clock fonts offered in the editor: the Hoisly default and the two tall ones. The second value is only the font used to DRAW
 * the "12" preview (the Hoisly font's own digits are tiny there); the clock itself keeps the real font of each choice.
 */
private val FONT_CHOICES = listOf(
    "original" to R.font.lock_sf_ui,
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
    val isNc = colorId == com.hoisly.launcher.ui.widgets.LOCK_NC_CLOCK_COLOR_ID
    val stored = WidgetColors.text(colorId)
    var drag by remember { mutableFloatStateOf(0f) }
    var editColor by remember { mutableStateOf(false) }
    // Pensil jam membaca wallpaper LOCKSCREEN, bukan Home.
    val ncState by NotificationCenterPreferences.state.collectAsState()
    val lockWall by if (isNc) rememberNotificationCenterWallpaper(ncState.wallpaperVersion) else rememberLockScreenWallpaper()
    val memory = remember { context.getSharedPreferences("clock_wall", android.content.Context.MODE_PRIVATE) }
    var wallBase by remember { mutableStateOf<Int?>(null) }
    val presets = com.hoisly.launcher.ui.icon.rememberWallpaperPalette(lockWall?.asAndroidBitmap()).map { Color(it) }
    var level by remember(colorId) { mutableFloatStateOf(memory.getFloat(colorId, 0.5f)) }
    val scope = rememberCoroutineScope()
    fun applyWall() {
        val base = wallBase ?: return
        WidgetColors.set(colorId, true, Color(com.hoisly.launcher.ui.icon.shadeColor(base, level)))
    }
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
                .graphicsLayer { translationY = drag; alpha = com.hoisly.launcher.ui.widgets.PanelPeek.alpha }
                .glass(RoundedCornerShape(36.dp), tint = Color.Black.copy(alpha = 0.10f), profile = GlassProfile.Panel)
                .pointerInput(Unit) { detectTapGestures { } }
                .heightIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.48f).dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(20.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (drag > 70.dp.toPx()) close() else drag = 0f },
                        onDragCancel = { drag = 0f },
                    ) { change, dy -> change.consume(); drag = (drag + dy).coerceAtLeast(0f) }
                },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(white.copy(alpha = 0.45f))) }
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
                FontTile(font != "tall" && (!showGap || font != "custom"), "", R.font.hoisly_lock_clock, weight) { onFont("original") }
                FontTile(font == "tall", "", R.font.hoisly_lock_tall, weight) { onFont("tall") }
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
            Box(Modifier.fillMaxWidth().height(1.dp).background(white.copy(alpha = 0.15f)))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (listOf<Color?>(null) + presets).forEach { c ->
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                // Putih persis berarti "belum memilih warna" bagi jam.
                                WidgetColors.set(colorId, true, c)
                                WidgetColors.save(context, colorId)
                            }
                            .then(if (stored == c) Modifier.border(2.dp, white, CircleShape) else Modifier)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(if (c != null) SolidColor(c) else Brush.linearGradient(listOf(Color(0xFF8E7A9E), Color(0xFFD19A80)))),
                    )
                }
            }
            // Bisa digulir supaya panel tidak menutupi jam.
            Column(Modifier.fillMaxWidth().heightIn(max = 250.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Transparan .. blur kuat, takaran sama dengan 4 tile widget jam Home.
            if (android.os.Build.VERSION.SDK_INT >= 33) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(true to "Kaca", false to "Solid").forEach { (glass, name) ->
                    val on = ClockGlassParams.liquid == glass
                    Text(
                        name, color = if (on) Color.Black else white, fontSize = 14.sp,
                        modifier = Modifier.clip(CircleShape).background(white.copy(alpha = if (on) 1f else 0.15f))
                            .clickable { ClockGlassParams.liquid = glass; ClockGlassParams.save(context) }
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                    )
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 && ClockGlassParams.liquid) Column(Modifier.fillMaxWidth()) {
                val amount = ClockGlassParams.amount
                val name = listOf("Transparan", "Ringan", "Sedang", "Blur kuat")[(amount * 3f).roundToInt().coerceIn(0, 3)]
                Text("Kaca: $name", color = white, fontSize = 12.sp)
                AuroraSlider(
                    value = amount,
                    onValueChange = { ClockGlassParams.amount = it },
                    onValueChangeFinished = { ClockGlassParams.save(context) },
                )
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 && ClockGlassParams.liquid) Column(Modifier.fillMaxWidth()) {
                Text("Terang perak ${(ClockGlassParams.bright * 100).roundToInt()}%", color = white, fontSize = 12.sp)
                AuroraSlider(ClockGlassParams.bright, { ClockGlassParams.bright = it }, onValueChangeFinished = { ClockGlassParams.save(context) })
            }
            if (font == "tall") Column(Modifier.fillMaxWidth()) {
                Text("Lebar samping ${ClockGlassParams.widen.roundToInt()} px", color = white, fontSize = 12.sp)
                AuroraSlider(
                    ClockGlassParams.widen, { ClockGlassParams.widen = it }, valueRange = 0f..MAX_WIDEN_PX,
                    onValueChangeFinished = { ClockGlassParams.save(context) },
                )
            }
            if (!isNc) Column(Modifier.fillMaxWidth()) {
                ClockSizePref.load(sheetContext)
                Text("Ukuran ${Math.round(ClockSizePref.scale * 100)}%", color = Color.White, fontSize = 12.sp)
                IosSlider(
                    value = ClockSizePref.scale,
                    onValueChange = { ClockSizePref.set(it) },
                    onValueChangeFinished = { ClockSizePref.save(sheetContext) },
                    onValueChangeCancelled = { ClockSizePref.save(sheetContext) },
                    valueRange = 0.5f..1f,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            WeightSlider(weight, onWeightChange, onWeightDone)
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
            else Thumb12(isTallClockFont(fontRes))
        }
        if (label.isNotEmpty()) Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}

/** Thumbnail "12" memenuhi kotak: font 1 = angka acuan, font 2 = bentuk tinggi di ukuran paling pendek. */
@Composable
private fun Thumb12(tall: Boolean) {
    val path = remember(tall) {
        val out = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
        var edge = 0f
        for (d in 1..2) {
            val part = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
            if (tall) part.addPath(TallClockGlyph.digit(d, TallClockGlyph.MIN_H, 0f, 0f, 44f)) else RefDigits.add(part, d, 0f, 1f)
            val b = android.graphics.RectF().also { part.computeBounds(it, true) }
            part.offset(edge - b.left, 0f)
            edge += b.width() * 1.14f
            out.addPath(part)
        }
        out
    }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE } }
    Canvas(Modifier.size(68.dp, 54.dp)) {
        val b = android.graphics.RectF().also { path.computeBounds(it, true) }
        val s = minOf(size.width / b.width(), size.height / b.height())
        val m = android.graphics.Matrix().apply {
            setTranslate(-b.centerX(), -b.centerY())
            postScale(s, s)
            postTranslate(size.width / 2f, size.height / 2f)
        }
        val fitted = android.graphics.Path().also { path.transform(m, it) }
        drawContext.canvas.nativeCanvas.drawPath(fitted, paint)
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

/** Posisi slider (0..1) ke tebal: 30% = tebal bawaan; ujung tipis dan tebal tetap sama. */
private const val DEFAULT_WEIGHT_POS = 0.3f

internal fun weightAt(pos: Float): Float =
    if (pos <= DEFAULT_WEIGHT_POS) MIN_CLOCK_WEIGHT + (USER_DEFAULT_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT) * pos / DEFAULT_WEIGHT_POS
    else USER_DEFAULT_CLOCK_WEIGHT + (MAX_CLOCK_WEIGHT - USER_DEFAULT_CLOCK_WEIGHT) * (pos - DEFAULT_WEIGHT_POS) / (1f - DEFAULT_WEIGHT_POS)

private fun positionOf(weight: Float): Float =
    (if (weight <= USER_DEFAULT_CLOCK_WEIGHT) DEFAULT_WEIGHT_POS * (weight - MIN_CLOCK_WEIGHT) / (USER_DEFAULT_CLOCK_WEIGHT - MIN_CLOCK_WEIGHT)
    else DEFAULT_WEIGHT_POS + (1f - DEFAULT_WEIGHT_POS) * (weight - USER_DEFAULT_CLOCK_WEIGHT) / (MAX_CLOCK_WEIGHT - USER_DEFAULT_CLOCK_WEIGHT)).coerceIn(0f, 1f)

/** Thickness slider: the knob moves smoothly, the digits are only rebuilt ~20 times over the whole slider. */
@Composable
private fun WeightSlider(weight: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    var local by remember { mutableFloatStateOf(positionOf(weight)) }
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(weight) { if (!held) local = positionOf(weight) }
    Column(Modifier.fillMaxWidth()) {
        Text("Ketebalan ${Math.round(local * 100)}%", color = Color.White, fontSize = 12.sp)
        IosSlider(
            value = local,
            onValueChange = { v ->
                held = true
                local = v
                val snapped = weightAt(Math.round(v * 20f) / 20f)
                if (snapped != weight) onChange(snapped)
            },
            onValueChangeFinished = { held = false; onDone() },
            onValueChangeCancelled = { held = false; onDone() },
            valueRange = 0f..1f,
            color = Color.White.copy(alpha = 0.9f),
            trackColor = Color.White.copy(alpha = 0.25f),
        )
    }
}
