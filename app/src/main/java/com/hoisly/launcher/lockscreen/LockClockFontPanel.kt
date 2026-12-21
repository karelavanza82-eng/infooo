package com.hoisly.launcher.lockscreen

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

/** Almost-white that GlassClock still sees as a picked colour (declared BEFORE PALETTE: top-level vals initialise in file order). */
private val PICKED_WHITE = Color(0xFFFEFEFE)

/** Colour choices. null = the default silver glass of the clock; 1..3 are white / grey / black, the rest are hues. */
private val PALETTE: List<Color?> = listOf(
    null,
    PICKED_WHITE, Color(0xFFBFBFC4), Color.Black,
    Color(0xFFFF3B30), Color(0xFFFF6B3D), Color(0xFFFF9500), Color(0xFFFFCC00), Color(0xFFC6E03A), Color(0xFF34C759),
    Color(0xFF00C7A0), Color(0xFF30D5C8), Color(0xFF32ADE6), Color(0xFF4FA3F0), Color(0xFF007AFF), Color(0xFF5856D6),
    Color(0xFF7A7CEB), Color(0xFFAF52DE), Color(0xFFC77DF0), Color(0xFFFF2D9B), Color(0xFFFF6FB5), Color(0xFFFF8FA3),
    Color(0xFFA2845E),
)

/** Dark .. the colour .. light, as one slider: left half blends the colour into black, right half into white. */
private fun shaded(base: Color, s: Float): Color {
    // HOISLY-CLOCK-SLIDER: the light end of a CHROMATIC colour is a light tint of it (65 % toward white), not pure white, which looked silver.
    val isNeutral = abs(base.red - base.green) < 0.04f && abs(base.green - base.blue) < 0.04f
    val lightEnd = if (isNeutral) 1f else 0.65f
    val c = if (s < 0.5f) lerp(Color.Black, base, s * 2f) else lerp(base, Color.White, (s - 0.5f) * 2f * lightEnd)
    // GlassClock treats exactly Color.White as "no colour picked" (default silver, darker). A picked white / light end must stay a colour.
    return if (c == Color.White) PICKED_WHITE else c
}


private fun initialColorIndex(current: Color?): Int {
    if (current == null) return 0
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(current.toArgb(), hsv)
    if (hsv[1] < 0.15f) return if (hsv[2] > 0.8f) 1 else if (hsv[2] < 0.2f) 3 else 2
    var best = 4
    var bestDiff = Float.MAX_VALUE
    for (i in 4 until PALETTE.size) {
        val h = FloatArray(3)
        android.graphics.Color.colorToHSV(PALETTE[i]!!.toArgb(), h)
        val d = abs(h[0] - hsv[0]).let { if (it > 180f) 360f - it else it }
        if (d < bestDiff) { bestDiff = d; best = i }
    }
    return best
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
    var selected by remember { mutableIntStateOf(initialColorIndex(WidgetColors.text(colorId))) }
    var shade by remember { mutableFloatStateOf(0.5f) }
    // After "Atur ulang" the colour is the default again: follow it.
    val stored = WidgetColors.text(colorId)
    LaunchedEffect(stored == null) { if (stored == null && selected != 0) selected = 0 }

    fun applyColor(index: Int, s: Float) {
        val base = PALETTE[index]
        WidgetColors.set(colorId, true, if (base == null) null else shaded(base, s))
    }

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

            // Lock screen (showGap): no colour row and no dark / light slider.
            if (!showGap) {
            // Colours.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PALETTE.forEachIndexed { i, base ->
                    val sel = i == selected
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable {
                                selected = i
                                applyColor(i, shade)
                                WidgetColors.save(context, colorId)
                            }
                            .then(if (sel) Modifier.border(2.dp, white, CircleShape) else Modifier)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .then(
                                if (base == null) Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF3F4F6), Color(0xFF9EA1A8))))
                                else Modifier.background(base)
                            )
                            .border(1.dp, white.copy(alpha = 0.25f), CircleShape),
                    )
                }
            }

            // Dark / light of the picked colour.
            if (selected != 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Gelap", color = white.copy(alpha = 0.7f), fontSize = 12.sp)
                Text("Terang", color = white.copy(alpha = 0.7f), fontSize = 12.sp)
            }
            if (selected != 0) {
                IosSlider(
                    value = shade,
                    onValueChange = { shade = it; applyColor(selected, it) },
                    onValueChangeFinished = { WidgetColors.save(context, colorId) },
                    onValueChangeCancelled = { WidgetColors.save(context, colorId) },
                    valueRange = 0f..1f,
                    color = white.copy(alpha = 0.9f),
                    trackColor = white.copy(alpha = 0.25f),
                )
            }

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
