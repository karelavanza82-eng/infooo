package com.hoisly.launcher.lockscreen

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
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
    /** Which stored colour this panel edits (the lock screen and the Notification Center keep their own). */
    colorId: String = LOCK_CLOCK_COLOR_ID,
    /** The "distance from the status bar" slider only exists on the lock screen. */
    showGap: Boolean = true,
    compact: Boolean = false,
    /** null = tombol kecilkan jam disembunyikan. */
    onCompact: (() -> Unit)? = null,
    /** null = pilihan Solid / Liquid Glass disembunyikan. */
    material: ClockMaterial? = null,
    onMaterial: (ClockMaterial) -> Unit = {},
) {
    val context = LocalContext.current
    val white = Color.White
    val stored = WidgetColors.text(colorId)
    var drag by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { ClockGlassParams.load(context) }
    fun close() { WidgetColors.save(context, colorId); onClose() }
    // Liquid glass Hoisly; kadar blur tetap mengikuti setelan Hoisly.
    val glassStyle = LocalGlassStyle.current
    CompositionLocalProvider(LocalGlassStyle provides glassStyle.copy(mode = GlassMode.Liquid)) {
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
                .glass(RoundedCornerShape(36.dp), tint = Color.Black.copy(alpha = 0.22f), profile = GlassProfile.Panel)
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
                Text("Font & Warna", color = white, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (onCompact != null) RoundIcon(Modifier.align(Alignment.CenterEnd), compact, onCompact) {
                    val h = size.height * 0.38f
                    val r = CornerRadius(3.dp.toPx())
                    drawRoundRect(white, Offset(0f, size.height * 0.08f), Size(size.width, h), r)
                    drawRoundRect(white, Offset(0f, size.height * 0.54f), Size(size.width, h), r)
                }
            }
            Box(
                Modifier.size(84.dp, 64.dp).border(2.dp, white, iosCorner(16.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("12", color = white, fontFamily = FontFamily(Font(R.font.lock_sf_ui)), fontSize = 38.sp) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("B", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 14.dp))
                Box(Modifier.weight(1f)) { WeightSlider(weight, onWeightChange, onWeightDone) }
            }
            if (showGap) {
                Column(Modifier.fillMaxWidth()) {
                    Text("Jarak status bar (termasuk date): ${gap.toInt()}", color = white, fontSize = 13.sp)
                    IosSlider(
                        value = gap.coerceIn(0f, 200f), valueRange = 0f..200f,
                        onValueChange = onGapChange, onValueChangeFinished = onGapDone, onValueChangeCancelled = onGapDone,
                        color = white.copy(alpha = 0.9f), trackColor = white.copy(alpha = 0.25f),
                    )
                }
            }
            if (material != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Solid", true to "Liquid Glass").forEach { (glass, label) ->
                        Box(
                            Modifier.weight(1f).height(38.dp).clip(CircleShape)
                                .background(white.copy(alpha = if (material.glass == glass) 0.30f else 0.10f))
                                .clickable { onMaterial(material.copy(glass = glass)) },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = white, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (material.glass) {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Blur: ${(material.blur * 100).toInt()}%", color = white, fontSize = 13.sp)
                        IosSlider(
                            value = material.blur, valueRange = 0f..1f,
                            onValueChange = { onMaterial(material.copy(blur = it)) },
                            color = white.copy(alpha = 0.9f), trackColor = white.copy(alpha = 0.25f),
                        )
                        Text("Transparan: ${(material.clarity * 100).toInt()}%", color = white, fontSize = 13.sp)
                        IosSlider(
                            value = material.clarity, valueRange = 0f..1f,
                            onValueChange = { onMaterial(material.copy(clarity = it)) },
                            color = white.copy(alpha = 0.9f), trackColor = white.copy(alpha = 0.25f),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (listOf<Color?>(null) + PRESETS).forEach { c ->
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
                            .background(c ?: white.copy(alpha = 0.18f)),
                    )
                }
            }
        }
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
