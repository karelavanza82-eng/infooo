package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.Choreographer
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Wallpaper "mengalir" saat buka kunci, dipakai bersama lock screen dan Home. Fase 0 dan 1 = gambar asli,
 * di tengahnya garis-garis meliuk. Saat ditarik fase ikut jari (sampai 0,5), setelah dilepas jalan sendiri.
 * Butuh Android 13+; di bawah itu hanya warna yang melebur. Hanya dipanggil dari UI thread.
 */
object WallGlide {
    private const val DURATION_NS = 800_000_000f

    var enabled by mutableStateOf(true)
        private set
    private fun prefs(c: Context) = c.getSharedPreferences("wall_glide", Context.MODE_PRIVATE)
    fun load(c: Context) { enabled = prefs(c).getBoolean("slide", true) }
    fun choose(c: Context, on: Boolean) { enabled = on; prefs(c).edit().putBoolean("slide", on).apply() }

    private val committedState = mutableStateOf(false)
    private val phaseState = mutableFloatStateOf(0f)
    val committed: Boolean get() = committedState.value

    private var progress = 0f
    private var session = 0
    private var releaseWanted = false

    /** Fase selama ditarik; [ramp] 0..1 mengikuti jari. ([pull] tidak dipakai.) */
    fun dragging(pull: Float, ramp: Float): Float {
        progress = 0.5f * ramp.coerceIn(0f, 1f)
        return if (enabled) progress else 0f
    }

    fun offset(): Float = if (enabled && committedState.value) phaseState.floatValue else 0f

    fun commit() {
        if (committedState.value) return
        val id = ++session
        val p0 = progress
        var start = -1L
        releaseWanted = false
        phaseState.floatValue = p0
        committedState.value = true
        val frame = object : Choreographer.FrameCallback {
            override fun doFrame(now: Long) {
                if (id != session) return
                if (start < 0L) start = now
                val t = ((now - start) / DURATION_NS).coerceIn(0f, 1f)
                val e = 1f - (1f - t) * (1f - t)
                phaseState.floatValue = p0 + (1f - p0) * e
                if (t < 1f) Choreographer.getInstance().postFrameCallback(this)
                else if (releaseWanted) reset()
            }
        }
        Choreographer.getInstance().postFrameCallback(frame)
    }

    fun release() {
        if (phaseState.floatValue >= 1f) reset() else releaseWanted = true
    }

    fun reset() {
        session++
        progress = 0f
        releaseWanted = false
        phaseState.floatValue = 0f
        committedState.value = false
    }
}

// Liukan nol di tepi layar; geseran samping memantulkan tepi. Zoom hanya selama transisi; di awal dan akhir 1x.
private const val LIQUID = """
uniform shader image;
uniform float2 size;
uniform float p;
half4 main(float2 c) {
    float2 uv = c / size;
    float a = sin(p * 3.14159);
    float2 d;
    d.x = a * 0.08 * sin(uv.x * 3.14159) * sin(uv.y * 6.0 + p * 4.0);
    d.y = a * sin(uv.y * 3.14159) * (0.045 * sin(uv.x * 4.0 + p * 5.0) + 0.035);
    vec2 q = uv + d;
    q = (q - 0.5) / (1.0 + 0.22 * a) + 0.5;            // zoom in di tengah, kembali 1x
    q.x += 0.12 * sin(p * 6.28318);                 // geser kiri lalu kanan, berakhir di tempat semula
    q.x = 1.0 - abs(1.0 - abs(q.x));                // tepi dipantulkan, tidak ada celah
    return image.eval(q * size);
}
"""

@RequiresApi(33)
private class Liquid {
    private val shader = RuntimeShader(LIQUID)
    fun effect(w: Float, h: Float, p: Float): androidx.compose.ui.graphics.RenderEffect {
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("p", p)
        return RenderEffect.createRuntimeShaderEffect(shader, "image").asComposeRenderEffect()
    }
}

/** Meliukkan isi sesuai fase. */
fun Modifier.glideShift(phase: (width: Float, height: Float) -> Float): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    val liquid = Liquid()
    return graphicsLayer {
        val p = phase(size.width, size.height)
        renderEffect = if (p > 0.001f && p < 0.999f) liquid.effect(size.width, size.height, p) else null
    }
}
