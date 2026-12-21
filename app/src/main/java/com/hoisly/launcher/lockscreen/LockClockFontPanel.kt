package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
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
private val PRESETS: List<Color> = listOf(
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
) {
    val context = LocalContext.current
    val white = Color.White
    val stored = WidgetColors.text(colorId)
    var hue by remember { mutableFloatStateOf(hsvOf(stored)[0]) }
    var sat by remember { mutableFloatStateOf(hsvOf(stored)[1]) }
    var bright by remember { mutableFloatStateOf(hsvOf(stored)[2]) }
    LaunchedEffect(Unit) { ClockGlassParams.load(context) }

    fun setColor(c: Color?) {
        // Exactly Color.White means "no colour picked" to the clock, so a picked white stays a hair below it.
        WidgetColors.set(colorId, true, if (c == Color.White) Color(0xFFFEFEFE) else c)
    }
    fun mix() = setColor(Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), bright.coerceIn(0f, 1f)))
    fun saveColor() = WidgetColors.save(context, colorId)

    LockGlassStyle {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .lockTile(RoundedCornerShape(36.dp))
                .heightIn(max = 430.dp)
                .verticalScroll(rememberScrollState())
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(if (showGap) "Jam" else "Font & Color", color = white, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Atur ulang", color = white.copy(alpha = 0.75f), fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterEnd).clickable { onReset() }.padding(4.dp),
                )
            }

            // Fonts: just the digits "12", each in its own font.
            // Only the Hoisly clock font is left, so there is nothing to choose: the chooser stays hidden.
            if (FONT_CHOICES.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FONT_CHOICES.forEach { (id, res) ->
                    val sel = id == font
                    val family = remember(res) { FontFamily(Font(res)) }
                    Box(
                        Modifier
                            .width(76.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onFont(id) }
                            .then(if (sel) Modifier.border(1.5.dp, white.copy(alpha = 0.75f), RoundedCornerShape(14.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("12", color = white, fontFamily = family, fontSize = 34.sp)
                    }
                }
            }

            // Look of the digits: clear liquid glass (Kaca) or the polished silver relief.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("glass" to "Kaca", "silver" to "Silver").forEach { (id, label) ->
                    val sel = id == look
                    Box(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(white.copy(alpha = if (sel) 0.22f else 0.08f))
                            .clickable { onLook(id) }
                            .then(if (sel) Modifier.border(1.5.dp, white.copy(alpha = 0.75f), RoundedCornerShape(14.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = white, fontSize = 14.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            // Thickness of the digits.
            WeightSlider(weight, onWeightChange, onWeightDone)

            // Colours: "Asli" (no tint), ready-made colours, then a free mix.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<Color?>(null) + PRESETS).forEach { c ->
                    val sel = stored == c
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .clickable {
                                setColor(c)
                                if (c != null) hsvOf(c).let { hue = it[0]; sat = it[1]; bright = it[2] }
                                saveColor()
                            }
                            .then(if (sel) Modifier.border(2.dp, white, CircleShape) else Modifier)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(c ?: white.copy(alpha = 0.18f))
                            .border(1.dp, white.copy(alpha = 0.4f), CircleShape),
                    )
                }
            }
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(List(13) { Color.hsv(it * 30f, 0.8f, 1f) })),
            )
            GlassParamSlider("Warna", hue / 360f, { hue = it * 360f; mix() }, ::saveColor)
            GlassParamSlider("Kepekatan", sat, { sat = it; mix() }, ::saveColor)
            GlassParamSlider("Terang", bright, { bright = it; mix() }, ::saveColor)
            if (look == "glass") {
                GlassParamSlider("Transparansi", ClockGlassParams.clarity, { ClockGlassParams.clarity = it }, { ClockGlassParams.save(context) })
            }

            // Distance of the date + clock block from the top of the screen.
            if (showGap) Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Jarak jam dari status bar", color = white.copy(alpha = 0.85f), fontSize = 13.sp)
                    Text("${gap.roundToInt()} dp", color = white.copy(alpha = 0.6f), fontSize = 12.sp)
                }
                IosSlider(
                    value = gap.coerceIn(0f, MAX_CLOCK_GAP_DP),
                    onValueChange = { onGapChange(it.roundToInt().toFloat()) },
                    onValueChangeFinished = onGapDone,
                    onValueChangeCancelled = onGapDone,
                    valueRange = 0f..MAX_CLOCK_GAP_DP,
                    color = white.copy(alpha = 0.9f),
                    trackColor = white.copy(alpha = 0.25f),
                )
            }
        }
    }
    }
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

/** One labelled 0..1 slider of the Kaca look; the value is written live, saved when the finger lifts. */
@Composable
private fun GlassParamSlider(label: String, value: Float, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        IosSlider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            onValueChangeCancelled = onDone,
            valueRange = 0f..1f,
            color = Color.White.copy(alpha = 0.9f),
            trackColor = Color.White.copy(alpha = 0.25f),
        )
    }
}
