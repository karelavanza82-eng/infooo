package com.hoisly.launcher.controlcenter

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import android.hardware.SensorManager
import android.hardware.SensorEventListener
import android.hardware.SensorEvent
import android.hardware.Sensor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import android.content.Context
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.itshedimisawi.vitro.Glass
import io.github.itshedimisawi.vitro.GlassAppearance
import io.github.itshedimisawi.vitro.GlassBackdrop
import io.github.itshedimisawi.vitro.glassEffect
import io.github.itshedimisawi.vitro.Raised

/** Non-null di Android 13+: seluruh CC memakai satu latar bersama ini. */
val LocalCcVitro = staticCompositionLocalOf<GlassBackdrop?> { null }

/** Satu angka setelan kaca; bisa digeser di pengaturan CC. */
class VitroKnob(val key: String, val label: String, val default: Float, val range: ClosedFloatingPointRange<Float>) {
    var value by mutableFloatStateOf(default)
}

/** Kaca tipis yang sedikit timbul, khusus Control Center. */
object VitroTune {
    val blur = VitroKnob("blur", "Blur latar (dp)", 40.0f, 0f..50f)
    val opacity = VitroKnob("opacity", "Kepekatan kaca", 0.10f, 0f..0.4f)
    val saturation = VitroKnob("saturation", "Kepekatan warna", 1.6f, 0.5f..2f)
    val depth = VitroKnob("depth", "Kedalaman", 0.08f, 0f..0.3f)
    val bevelWidth = VitroKnob("bevelWidth", "Lebar bevel (dp)", 1.0f, 0f..6f)
    val bevel = VitroKnob("bevel", "Kuat bevel", 0.0f, 0f..0.5f)
    val refraction = VitroKnob("refraction", "Refraksi tepi", 0.30f, 0f..0.4f)
    val edge = VitroKnob("edge", "Lebar refraksi (dp)", 18.0f, 0f..24f)
    val borderWidth = VitroKnob("borderWidth", "Tebal garis (dp)", 0.7f, 0f..2f)
    val border = VitroKnob("border", "Garis putih", 0.0f, 0f..0.8f)
    val specular = VitroKnob("specular", "Kilau arah cahaya", 0.0f, 0f..0.6f)
    val inner = VitroKnob("inner", "Bayangan dalam", 0.0f, 0f..0.3f)
    val outer = VitroKnob("outer", "Bayangan luar", 0.05f, 0f..0.15f)
    const val MIN_SCRIM = 0.20f
    /** Blur maksimum ShadeBackdrop (BACKDROP_MAX_BLUR_DP). */
    private const val MAX_BACKDROP_DP = 72f
    val knobs = listOf(blur, opacity, saturation, depth, bevelWidth, bevel, refraction, edge, borderWidth, border, specular, inner, outer)

    /** 10 dp pada slider Blur bawaan (72%); slider itu tetap berfungsi. */
    fun backdropStrength(slider: Float): Float = (slider / 0.72f) * (blur.value / MAX_BACKDROP_DP)

    private fun prefs(context: Context) = context.getSharedPreferences("vitro_cc_v9", Context.MODE_PRIVATE)
    fun load(context: Context) {
        val p = prefs(context)
        knobs.forEach { it.value = p.getFloat(it.key, it.default).coerceIn(it.range.start, it.range.endInclusive) }
    }
    fun set(context: Context, knob: VitroKnob, value: Float) {
        knob.value = value
        prefs(context).edit().putFloat(knob.key, value).apply()
    }
    fun reset(context: Context) = knobs.forEach { set(context, it, it.default) }

    fun glass(tint: Color, shift: Float): Glass = Glass.Regular.copy(
        // Satu latar bersama sudah di-blur di CPU: tiap tile cukup satu pass, tanpa blur ulang.
        blurRadius = 0.dp,
        refractionHeight = edge.value.dp,
        refractionAmount = (refraction.value * 48f).dp,
        dispersion = 0f,
        saturation = saturation.value,
        appearance = GlassAppearance.Dark,
        tint = tint,
        shadowRadius = 8.dp,
        shadowOffset = 3.dp,
        // Vitro mengalikan bayangan material gelap dengan 0.15.
        shadowOpacity = outer.value / 0.15f,
        raised = Raised(
            opacity = opacity.value,
            adaptive = true,
            depth = depth.value,
            bevelWidth = bevelWidth.value.dp,
            bevelStrength = bevel.value,
            borderWidth = borderWidth.value.dp,
            border = border.value,
            specular = specular.value,
            innerShadow = inner.value,
            lift = shift * 0.25f,
        ),
    )
}

fun Modifier.vitroCcGlass(backdrop: GlassBackdrop, shape: CornerBasedShape, tint: Color, shift: Float): Modifier =
    this.glassEffect(backdrop, VitroTune.glass(tint, shift), shape).clip(shape).ccRim(shape)

/** Arah cahaya (derajat). 45 = dari kiri atas; berubah mengikuti kemiringan HP. */
object CcLight {
    var angle by mutableFloatStateOf(45f)
}

/** Baca sensor hanya selama Control Center terbuka. */
@Composable
fun CcLightSensor() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = (event.values[0] / 9.8f).coerceIn(-1f, 1f)
                val y = (event.values[1] / 9.8f).coerceIn(-1f, 1f)
                val target = 45f + x * 70f + (y - 0.7f) * 30f
                // Dihaluskan, dan perubahan kecil diabaikan supaya tidak menggambar ulang terus.
                val next = CcLight.angle + (target - CcLight.angle) * 0.12f
                if (kotlin.math.abs(next - CcLight.angle) > 0.25f) CcLight.angle = next
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
}

/** Sorot tepi bertingkat di dua sisi berlawanan: kilau lembut lebar + garis tajam. */
private fun Modifier.ccRim(shape: CornerBasedShape): Modifier = drawWithContent {
    drawContent()
    val rad = Math.toRadians(CcLight.angle.toDouble())
    val dx = kotlin.math.cos(rad).toFloat()
    val dy = kotlin.math.sin(rad).toFloat()
    val half = (size.width * kotlin.math.abs(dx) + size.height * kotlin.math.abs(dy)) / 2f
    val reach = Offset(dx * half, dy * half)
    val outline = shape.createOutline(size, layoutDirection, this)
    fun rim(width: Float, strength: Float) = drawOutline(
        outline,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.80f * strength),
            0.15f to Color.White.copy(alpha = 0.50f * strength),
            0.32f to Color.White.copy(alpha = 0.16f * strength),
            0.68f to Color.White.copy(alpha = 0.16f * strength),
            0.85f to Color.White.copy(alpha = 0.38f * strength),
            1f to Color.White.copy(alpha = 0.62f * strength),
            start = center - reach,
            end = center + reach,
        ),
        style = Stroke(width),
    )
    rim(6.dp.toPx(), 0.16f)
    rim(1.6.dp.toPx(), 1f)
}
