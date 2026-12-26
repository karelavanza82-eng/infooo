package com.hoisly.launcher.controlcenter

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

/** Non-null hanya saat gaya kaca "Cair" aktif. */
val LocalCcVitro = staticCompositionLocalOf<GlassBackdrop?> { null }

/** Satu angka setelan kaca; bisa digeser di pengaturan CC. */
class VitroKnob(val key: String, val label: String, val default: Float, val range: ClosedFloatingPointRange<Float>) {
    var value by mutableFloatStateOf(default)
}

/** Bawaan diarahkan ke Control Center iOS 26 (material gelap). */
object VitroTune {
    val blur = VitroKnob("blur", "Blur isi kaca", 10f, 0f..20f)
    val height = VitroKnob("height", "Tebal tepi", 14f, 0f..40f)
    val amount = VitroKnob("amount", "Kekuatan bias", 28f, 0f..80f)
    val veil = VitroKnob("veil", "Kuat material gelap", 0.8f, 0f..1f)
    val saturation = VitroKnob("saturation", "Kepekatan warna", 1.2f, 0.5f..2.5f)
    val dim = VitroKnob("dim", "Gelapkan", 0.15f, 0f..0.6f)
    val rim = VitroKnob("rim", "Kilau tepi", 0.7f, 0f..2f)
    val dispersion = VitroKnob("dispersion", "Pelangi tepi", 0f, 0f..1f)
    /** Latar CC minimal digelapkan segini, supaya wallpaper terang tidak menyilaukan. */
    const val MIN_SCRIM = 0.32f
    val knobs = listOf(blur, height, amount, veil, saturation, dim, rim, dispersion)

    private fun prefs(context: Context) = context.getSharedPreferences("vitro_cc_v2", Context.MODE_PRIVATE)
    fun load(context: Context) {
        val p = prefs(context)
        knobs.forEach { it.value = p.getFloat(it.key, it.default).coerceIn(it.range.start, it.range.endInclusive) }
    }
    fun set(context: Context, knob: VitroKnob, value: Float) {
        knob.value = value
        prefs(context).edit().putFloat(knob.key, value).apply()
    }
    fun reset(context: Context) = knobs.forEach { set(context, it, it.default) }

    fun glass(tint: Color): Glass = Glass.Regular.copy(
        // Latar CC sudah di-blur sekali di CPU; blur ulang per tile itu yang bikin berat.
        blurRadius = 0.dp,
        refractionHeight = height.value.dp,
        refractionAmount = amount.value.dp,
        brightness = veil.value,
        saturation = saturation.value,
        dimming = dim.value,
        highlightIntensity = rim.value,
        dispersion = dispersion.value,
        // Tetap material gelap, tidak berganti sendiri mengikuti latar.
        appearance = GlassAppearance.Dark,
        tint = tint,
        shadowRadius = 0.dp,
        shadowOffset = 0.dp,
        shadowOpacity = 0f,
    )
}

fun Modifier.vitroCcGlass(backdrop: GlassBackdrop, shape: CornerBasedShape, tint: Color): Modifier =
    this.glassEffect(backdrop, VitroTune.glass(tint), shape).clip(shape)
