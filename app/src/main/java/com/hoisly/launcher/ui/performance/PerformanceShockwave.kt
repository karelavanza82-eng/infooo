package com.hoisly.launcher.ui.performance

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

/** Length of the whole effect. The reference video runs about 1.4 s from first ripple to settled screen. */
private const val SHOCKWAVE_MS = 1500

/** Distance of the wave source (the island) from the top edge, dp. */
private const val SOURCE_TOP_DP = 30f

/**
 * AGSL of the shockwave: a ring leaves the island and sweeps the whole screen. Content under the
 * ring is pushed outwards and back (icons ripple one after another by their distance), and a soft
 * light blooms around the island while the screen dims slightly, as in the iOS AirDrop transition.
 */
private const val SHOCKWAVE_AGSL: String = """
uniform shader content;
uniform float2 size;
uniform float2 center;
uniform float radius;     // px, where the crest is now
uniform float ringWidth;  // px
uniform float push;       // px, how far content is shoved at the crest
uniform float glow;       // 0..1
uniform float dim;        // 0..1

half4 main(float2 p) {
    float2 d = p - center;
    float dist = max(length(d), 0.001);
    float2 dir = d / dist;
    float x = (dist - radius) / ringWidth;
    float env = exp(-x * x * 0.8);
    float wave = sin(x * 3.14159) * env;
    half4 c = content.eval(p - dir * wave * push);
    float spot = clamp(1.0 - dist / (size.y * 0.6), 0.0, 1.0);
    float light = glow * (spot * spot * 0.85 + env * 0.22);
    c.rgb = c.rgb * (1.0 - dim) + half3(light);
    c.a = clamp(c.a + light * (1.0 - c.a), 0.0, 1.0);
    return c;
}
"""

/** Strength of the effect over time: rises fast with the crest, falls away as the screen settles. */
private fun envelope(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return sin((x * PI).toFloat()).let { it * it * (1.35f - 0.35f * x) }.coerceIn(0f, 1f)
}

/**
 * Wraps a whole screen. When Performance mode is switched on ([PerformanceFx.play]) the screen
 * is hit by a full-screen shockwave from the island while the status bar steps aside; the rest
 * of the time the wrapper adds nothing but one idle [Box].
 */
@Composable
fun PerformanceShockwaveHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) newShockwaveShader() else null }

    LaunchedEffect(Unit) {
        PerformanceFx.plays.collect {
            PerformanceFx.setStatusBarHidden(true)
            try {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(SHOCKWAVE_MS, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)))
            } finally {
                withContext(NonCancellable) {
                    progress.snapTo(0f)
                    PerformanceFx.setStatusBarHidden(false)
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = progress.value
                renderEffect = if (t <= 0f || t >= 1f) null else shockwaveEffect(shader, t, size.width, size.height, density)
            }
            .drawWithContent {
                drawContent()
                val t = progress.value
                // Android 12 has no runtime shaders: a plain light bloom stands in for the refraction.
                if (shader == null && t > 0f && t < 1f) {
                    val e = envelope(t)
                    val center = Offset(size.width / 2f, SOURCE_TOP_DP * density)
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.5f * e), Color.Transparent),
                            center = center,
                            radius = size.height * 0.6f,
                        ),
                    )
                    drawRect(Color.Black.copy(alpha = 0.18f * e))
                }
            },
    ) {
        content()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun newShockwaveShader(): RuntimeShader = RuntimeShader(SHOCKWAVE_AGSL)

/** One frame of the effect: blur that swells and fades, with the ring shader on top (Android 13+). */
private fun shockwaveEffect(
    shader: Any?,
    t: Float,
    width: Float,
    height: Float,
    density: Float,
): androidx.compose.ui.graphics.RenderEffect {
    val e = envelope(t)
    val blurPx = 22f * density * e
    val blur = if (blurPx >= 1f) RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP) else null
    if (shader == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return (blur ?: RenderEffect.createOffsetEffect(0f, 0f)).asComposeRenderEffect()
    }
    return ringEffect(shader as RuntimeShader, blur, t, e, width, height, density).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun ringEffect(
    shader: RuntimeShader,
    blur: RenderEffect?,
    t: Float,
    e: Float,
    width: Float,
    height: Float,
    density: Float,
): RenderEffect {
    val reach = hypot(width / 2f, height) + height * 0.25f
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("center", width / 2f, SOURCE_TOP_DP * density)
    shader.setFloatUniform("radius", reach * t * 1.05f)
    shader.setFloatUniform("ringWidth", height * 0.16f)
    shader.setFloatUniform("push", 34f * density * e)
    shader.setFloatUniform("glow", 0.75f * e)
    shader.setFloatUniform("dim", 0.22f * e)
    val ring = RenderEffect.createRuntimeShaderEffect(shader, "content")
    return if (blur != null) RenderEffect.createChainEffect(ring, blur) else ring
}
