package com.hoisly.launcher.ui.performance

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.hypot

/** Distance of the island (the source of the suction and of the wave) from the top edge, dp. */
private const val SOURCE_TOP_DP = 30f

/** How much later the far side of the screen follows the near side, both when sucked in and when thrown back. */
private const val STAGGER = 0.55f

/**
 * AGSL of the effect. [pull] 0..1 shrinks the screen towards the island; the pull of a pixel is delayed
 * by its distance, so the far icons trail behind on the way in and the near ones come back first, which
 * reads as a wave travelling away from the island. The pull always grows with the distance, so the
 * mapping never folds over itself. While the screen comes back a ring crest also shoves the content outwards.
 */
private const val PULL_AGSL: String = """
uniform shader content;
uniform float2 size;
uniform float2 center;
uniform float maxDist;
uniform float pull;
uniform float lag;
uniform float radius;     // px, where the returning wave crest is; <= 0 when there is none
uniform float ringWidth;  // px
uniform float push;       // px, how far content is shoved at the crest
uniform float glow;       // 0..1
uniform float dim;        // 0..1

half4 main(float2 p) {
    float2 d = p - center;
    float dist = max(length(d), 0.001);
    float2 dir = d / dist;
    float dn = clamp(dist / maxDist, 0.0, 1.0);
    float u = clamp(pull * (1.0 + lag) - lag * (1.0 - dn), 0.0, 1.0);
    u = u * u * (3.0 - 2.0 * u);
    float s = 1.0 - 0.94 * u;
    float x = (dist - radius) / ringWidth;
    float env = radius > 0.0 ? exp(-x * x * 0.8) : 0.0;
    float wave = sin(x * 3.14159) * env;
    float2 q = center + d / s - dir * wave * push;
    half4 c = half4(0.0);
    if (q.x >= 0.0 && q.y >= 0.0 && q.x <= size.x && q.y <= size.y) {
        c = content.eval(q);
    }
    c = c * (1.0 - 0.5 * u);
    float spot = clamp(1.0 - dist / (size.y * 0.6), 0.0, 1.0);
    float light = glow * (spot * spot * 0.85 + env * 0.22);
    c.rgb = c.rgb * (1.0 - dim) + half3(light);
    c.a = clamp(c.a + light * (1.0 - c.a), 0.0, 1.0);
    return c;
}
"""

/**
 * Wraps a whole screen. When Performance mode is switched on ([PerformanceFx.play]) everything on the
 * screen is pulled up into the island and then thrown back down as a wave; the rest of the time the
 * wrapper adds nothing but one idle [Box]. The first part of the effect (the island changing shape) is
 * drawn by the island overlay and leaves this screen untouched.
 */
@Composable
fun PerformanceShockwaveHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) newPullShader() else null }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val ms = PerformanceFx.elapsedMs
                val pull = PerformanceTimeline.pull(ms)
                val active = pull > 0.001f
                val e = PerformanceTimeline.intensity(ms)
                // Without runtime shaders (Android 12) the whole screen shrinks into the island instead.
                val fallback = shader == null && active
                scaleX = if (fallback) 1f - 0.94f * pull else 1f
                scaleY = scaleX
                alpha = if (fallback) 1f - 0.6f * pull else 1f
                transformOrigin = TransformOrigin(0.5f, (SOURCE_TOP_DP * density / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f))
                renderEffect = when {
                    !active -> null
                    shader == null -> blurOnly(e, density)
                    else -> pullEffect(shader, ms, pull, e, size.width, size.height, density)
                }
            }
            .drawWithContent {
                drawContent()
                val ms = PerformanceFx.elapsedMs
                val e = PerformanceTimeline.intensity(ms)
                if (shader == null && e > 0f) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.5f * e), Color.Transparent),
                            center = Offset(size.width / 2f, SOURCE_TOP_DP * density),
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
private fun newPullShader(): RuntimeShader = RuntimeShader(PULL_AGSL)

private fun blurOnly(e: Float, density: Float): androidx.compose.ui.graphics.RenderEffect? {
    val blurPx = 22f * density * e
    if (blurPx < 1f) return null
    return RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
}

/** One frame of the effect: blur that swells and fades, with the pull / wave shader on top (Android 13+). */
private fun pullEffect(
    shader: Any?,
    ms: Long,
    pull: Float,
    e: Float,
    width: Float,
    height: Float,
    density: Float,
): androidx.compose.ui.graphics.RenderEffect {
    val blurPx = 22f * density * e
    val blur = if (blurPx >= 1f) RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP) else null
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return (blur ?: RenderEffect.createOffsetEffect(0f, 0f)).asComposeRenderEffect()
    return agslEffect(shader as RuntimeShader, blur, ms, pull, e, width, height, density).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun agslEffect(
    shader: RuntimeShader,
    blur: RenderEffect?,
    ms: Long,
    pull: Float,
    e: Float,
    width: Float,
    height: Float,
    density: Float,
): RenderEffect {
    val reach = hypot(width / 2f, height) + height * 0.25f
    val ring = PerformanceTimeline.ring(ms)
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("center", width / 2f, SOURCE_TOP_DP * density)
    shader.setFloatUniform("maxDist", hypot(width / 2f, height))
    shader.setFloatUniform("pull", pull)
    shader.setFloatUniform("lag", STAGGER)
    shader.setFloatUniform("radius", if (ring < 0f) -1f else reach * ring * 1.05f)
    shader.setFloatUniform("ringWidth", height * 0.16f)
    shader.setFloatUniform("push", if (ring < 0f) 0f else 34f * density * (1f - ring))
    shader.setFloatUniform("glow", 0.8f * e)
    shader.setFloatUniform("dim", 0.18f * e)
    val warp = RenderEffect.createRuntimeShaderEffect(shader, "content")
    return if (blur != null) RenderEffect.createChainEffect(warp, blur) else warp
}
