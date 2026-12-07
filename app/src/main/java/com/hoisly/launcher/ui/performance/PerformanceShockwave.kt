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

/** Fallback position of the island (dp from the top edge) when the island overlay has not published its own. */
private const val SOURCE_TOP_DP = 30f

/**
 * Where the suction is at full strength and where it has faded out, as a share of the screen height,
 * measured from a line just above the top edge (see [GATHER_LINE]).
 */
private const val FULL_REACH = 0.30f
private const val END_REACH = 0.50f

/** The sucked content gathers on this line, a little above the top edge of the screen, so it leaves upwards. */
private const val GATHER_LINE = -0.03f

/**
 * AGSL of the effect, three independent parts that all work on "where does this pixel take its colour from":
 *
 *  1. Glass: the lower part of the big island is a glass bowl. What is behind it is magnified in the middle
 *     and squeezed towards the rim, starting at the line where the black of the island ends.
 *  2. Suction: the top of the screen (status bar, widgets, first icon row, a little of the second) is pulled
 *     straight UP and off the screen, not into the island. A row at height y shows the content that was at
 *     height rho, where (y - yc) = (rho - yc) * (1 - a * w(rho)) and w falls from 1 to 0 with the height. That mapping
 *     is monotonic, so it never folds over itself, and it is inverted by bisection. The content is averaged over
 *     the span of source rows each pixel covers, so the heavily squeezed area stays a smooth blur
 *     (no repeated copies). The same weight blurs and dims only that area, and a white bloom swells at the top.
 *  3. Shockwave: while the screen comes back, one wavy band travels down it. Inside the band the rows are
 *     only shifted vertically (squashed and stretched like water), the push is kept so small
 *     that the picture never folds over itself. No shading, no colour fringes, no copies.
 */
private const val PULL_AGSL: String = """
uniform shader content;
uniform float2 size;
uniform float yc;
uniform float r0;
uniform float r1;
uniform float pull;
uniform float blur;
uniform float bloom;
uniform float bloomR;
uniform float dim;
uniform float radius;
uniform float2 ringCenter;
uniform float ringWidth;
uniform float push;
uniform float4 blobBox;
uniform float blobRad;
uniform float lens;
uniform float glassY;

float wgt(float rho) {
    return 1.0 - smoothstep(r0, r1, rho);
}

float invertPull(float dist, float a) {
    float rho = dist;
    if (a > 0.001 && dist < r1) {
        float lo = dist;
        float hi = min(dist / (1.0 - a), r1);
        for (int i = 0; i < 14; i++) {
            float m = 0.5 * (lo + hi);
            float f = m * (1.0 - a * wgt(m));
            if (f < dist) { lo = m; } else { hi = m; }
        }
        rho = 0.5 * (lo + hi);
    }
    return rho;
}

half4 fetch(float2 q) {
    if (q.x < 0.0 || q.y < 0.0 || q.x > size.x || q.y > size.y) return half4(0.0);
    return content.eval(q);
}

half4 main(float2 p0) {
    float2 p = p0;
    float light = 0.0;

    // 1. glass bowl in the lower part of the big island
    if (lens > 0.001) {
        float2 bc = (blobBox.xy + blobBox.zw) * 0.5;
        float2 hs = (blobBox.zw - blobBox.xy) * 0.5;
        float2 pp = p - bc;
        float2 qd = abs(pp) - (hs - float2(blobRad));
        float sd = length(max(qd, float2(0.0))) + min(max(qd.x, qd.y), 0.0) - blobRad;
        float hh = hs.y * 2.0;
        if (sd < 0.0 && p.y > glassY - 0.07 * hh) {
            float g = smoothstep(glassY - 0.07 * hh, glassY + 0.06 * hh, p.y) * lens;
            float r = clamp(length(pp / hs), 0.0, 1.0);
            float mag = 0.62 + 0.90 * r * r * r;
            float2 gc = float2(bc.x, glassY + 0.12 * hh);
            p = mix(p, gc + (p - gc) * mag, g);
            light += g * (0.04 + 0.16 * smoothstep(0.80, 1.0, r));
        }
    }

    // 2. suction of the top of the screen, straight up
    float dist = max(p.y - yc, 0.001);
    float a = 0.88 * pull;
    float rho = invertPull(dist, a);
    float span = max(invertPull(dist + 1.0, a) - rho, 1.0);
    float2 src = float2(p.x, yc + rho);
    float wv = wgt(dist);

    // 3. water shockwave on the way back: rows are only shifted up / down
    if (radius > 0.0) {
        float2 dd = p - ringCenter;
        float rd = length(float2(dd.x * 0.35, dd.y));
        float x = (rd - radius) / ringWidth;
        float env = exp(-x * x * 0.30);
        src.y = src.y - sin(x * 5.2) * env * push;
    }

    // sampling: soft blur where the area is being sucked, averaged over the rows a squeezed pixel covers
    float br = blur * wv;
    float ry = min(br + 0.5 * span, 260.0);
    half4 c;
    if (br > 0.6 || span > 1.5) {
        half4 acc = half4(0.0);
        for (int i = 0; i < 16; i++) {
            float fi = float(i);
            float ang = fi * 2.39996;
            float rr = sqrt((fi + 0.5) / 16.0);
            acc += fetch(src + float2(cos(ang) * rr * br, sin(ang) * rr * ry));
        }
        c = acc * (1.0 / 16.0);
    } else {
        c = fetch(src);
    }

    // white bloom at the top of the screen and dimming of the pulled area
    float2 bd = float2((p0.x - size.x * 0.5) / (size.x * 0.75), p0.y / bloomR);
    float spot = clamp(1.0 - length(bd), 0.0, 1.0);
    light += bloom * (spot * spot * 0.95 + 0.10 * wv);
    float la = clamp(light, 0.0, 1.0);
    c.rgb = c.rgb * (1.0 - clamp(dim * wv, 0.0, 1.0)) + half3(la);
    c.a = clamp(c.a + la * (1.0 - c.a), 0.0, 1.0);
    c.rgb = min(c.rgb, half3(c.a));
    return c;
}
"""

/**
 * Wraps a whole screen. When Performance mode is switched on ([PerformanceFx.play]) the top of the screen is
 * pulled up into the island and thrown back down as a water shockwave, and the big island gets a liquid-glass
 * lens under it; the rest of the time the wrapper adds nothing but one idle [Box]. The island changing shape
 * and its rainbow are drawn by the island overlay and leave this screen untouched.
 */
@Composable
fun PerformanceShockwaveHost(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) newPullShader() else null }
    val box = remember { FloatArray(5) }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val ms = PerformanceFx.elapsedMs
                val pull = PerformanceTimeline.pull(ms)
                val lens = PerformanceTimeline.lens(ms)
                val active = pull > 0.001f || lens > 0.001f
                val e = PerformanceTimeline.intensity(ms)
                // Without runtime shaders (Android 12) the pulled screen slides up and fades instead.
                val fallback = shader == null && pull > 0.001f
                translationY = if (fallback) -size.height * 0.12f * pull else 0f
                alpha = if (fallback) 1f - 0.7f * pull else 1f
                transformOrigin = TransformOrigin(0.5f, (SOURCE_TOP_DP * density / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f))
                renderEffect = when {
                    !active -> null
                    shader == null -> blurOnly(e, density)
                    else -> pullEffect(shader, box, ms, pull, e, lens, size.width, size.height, density)
                }
            }
            .drawWithContent {
                drawContent()
                val ms = PerformanceFx.elapsedMs
                val flash = PerformanceTimeline.flash(ms)
                if (shader == null && flash > 0f) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.5f * flash), Color.Transparent),
                            center = Offset(size.width / 2f, SOURCE_TOP_DP * density),
                            radius = size.height * 0.35f,
                        ),
                    )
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

/** One frame of the effect: the shader does the lens, the suction with its blur / bloom and the shockwave in one pass. */
private fun pullEffect(
    shader: Any?,
    box: FloatArray,
    ms: Long,
    pull: Float,
    e: Float,
    lens: Float,
    width: Float,
    height: Float,
    density: Float,
): androidx.compose.ui.graphics.RenderEffect {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return RenderEffect.createOffsetEffect(0f, 0f).asComposeRenderEffect()
    return agslEffect(shader as RuntimeShader, box, ms, pull, e, lens, width, height, density).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun agslEffect(
    shader: RuntimeShader,
    box: FloatArray,
    ms: Long,
    pull: Float,
    e: Float,
    lens: Float,
    width: Float,
    height: Float,
    density: Float,
): RenderEffect {
    // The real island if the overlay has published it, otherwise a pill of a typical size at the top centre.
    val restL: Float
    val restT: Float
    val restR: Float
    val restB: Float
    if (PerformanceFx.hasRest) {
        restL = PerformanceFx.restLeft; restT = PerformanceFx.restTop
        restR = PerformanceFx.restRight; restB = PerformanceFx.restBottom
    } else {
        restL = width / 2f - 62f * density; restR = width / 2f + 62f * density
        restT = 11f * density; restB = restT + 36f * density
    }
    PerformanceTimeline.blobBox(restL, restT, restR, restB, PerformanceTimeline.blob(ms), box)
    val sourceX = (restL + restR) / 2f

    val ring = PerformanceTimeline.ring(ms)
    val flash = PerformanceTimeline.flash(ms)
    val ringWidth = height * 0.11f
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("yc", GATHER_LINE * height)
    shader.setFloatUniform("r0", FULL_REACH * height)
    shader.setFloatUniform("r1", END_REACH * height)
    shader.setFloatUniform("pull", pull)
    shader.setFloatUniform("blur", 14f * density * e)
    shader.setFloatUniform("bloom", flash)
    shader.setFloatUniform("bloomR", height * (0.12f + 0.16f * flash))
    shader.setFloatUniform("dim", 0.18f * e)
    shader.setFloatUniform("radius", if (ring < 0f) -1f else height * 1.15f * ring)
    shader.setFloatUniform("ringCenter", sourceX, 0f)
    shader.setFloatUniform("ringWidth", ringWidth)
    // 0.12 of the band width keeps the displacement far below the point where rows would cross each other.
    shader.setFloatUniform("push", if (ring < 0f) 0f else 0.12f * ringWidth * (1f - 0.5f * ring))
    shader.setFloatUniform("blobBox", box[0], box[1], box[2], box[3])
    shader.setFloatUniform("blobRad", box[4])
    shader.setFloatUniform("lens", lens)
    shader.setFloatUniform("glassY", box[1] + (box[3] - box[1]) * PerformanceTimeline.GLASS_LINE)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}
