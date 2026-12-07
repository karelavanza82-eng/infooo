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

/** Fallback position of the island (px from the top edge, dp) when the island overlay has not published its own. */
private const val SOURCE_TOP_DP = 30f

/** Where the suction is at full strength and where it has faded out, as a share of the screen height (see the AGSL). */
private const val FULL_REACH = 0.28f
private const val END_REACH = 0.44f

/**
 * AGSL of the effect, three independent parts that all work on "where does this pixel take its colour from":
 *
 *  1. Liquid glass: a lens band under the big island shape that bends, disperses and highlights what is behind it.
 *  2. Suction: only the top of the screen is pulled into the island (status bar, widgets, the first icon row,
 *     a little of the second). A pixel at distance d shows the content that was at distance rho, where
 *     d = rho * (1 - a * w(rho)) and w falls from 1 to 0 with the distance. That mapping is monotonic, so it
 *     never folds over itself; it is inverted by bisection. The same weight blurs and dims only that area,
 *     and a white bloom swells around the island.
 *  3. Water shockwave: while the screen comes back, a damped ring travels down from the island. Inside it the
 *     content is shoved sideways, split into colour fringes and lit on the crest, so the icons visibly change
 *     shape when the wave passes over them.
 */
private const val PULL_AGSL: String = """
uniform shader content;
uniform float2 size;
uniform float2 center;
uniform float r0;
uniform float r1;
uniform float pull;
uniform float blur;
uniform float bloom;
uniform float bloomR;
uniform float dim;
uniform float radius;
uniform float ringWidth;
uniform float push;
uniform float4 blobBox;
uniform float blobRad;
uniform float lens;
uniform float lensBand;

float wgt(float rho, float k) {
    return 1.0 - smoothstep(r0, r1, rho * k);
}

half4 fetch(float2 q) {
    if (q.x < 0.0 || q.y < 0.0 || q.x > size.x || q.y > size.y) return half4(0.0);
    return content.eval(q);
}

half4 main(float2 p0) {
    float2 p = p0;
    float2 dispVec = float2(0.0);
    float light = 0.0;
    float shade = 0.0;

    // 1. liquid glass under the big island shape
    if (lens > 0.001) {
        float2 bc = (blobBox.xy + blobBox.zw) * 0.5;
        float2 hs = (blobBox.zw - blobBox.xy) * 0.5;
        float2 pp = p - bc;
        float2 qd = abs(pp) - (hs - float2(blobRad));
        float2 qm = max(qd, float2(0.0));
        float sd = length(qm) + min(max(qd.x, qd.y), 0.0) - blobRad;
        if (sd > 0.0 && sd < lensBand && p.y > bc.y) {
            float2 n;
            if (length(qm) > 0.0001) {
                n = normalize(qm) * sign(pp);
            } else if (qd.x > qd.y) {
                n = float2(sign(pp.x), 0.0);
            } else {
                n = float2(0.0, sign(pp.y));
            }
            float t = sd / lensBand;
            float prof = (1.0 - t) * (1.0 - t);
            p = p - n * (lens * 0.70 * lensBand * prof);
            dispVec = n * (lens * 0.10 * lensBand * prof);
            float rim = smoothstep(0.0, 0.10, t) * (1.0 - smoothstep(0.10, 0.45, t));
            light += lens * (0.30 * rim + 0.07 * (1.0 - t));
        }
    }

    // 2. suction of the top of the screen
    float2 d = p - center;
    float dist = max(length(d), 0.001);
    float2 dir = d / dist;
    float kdir = length(float2(dir.x * 0.5, dir.y));
    float a = 0.95 * pull;
    float rho = dist;
    if (a > 0.001 && dist * kdir < r1) {
        float lo = dist;
        float hi = min(dist / (1.0 - a), r1 / kdir);
        for (int i = 0; i < 14; i++) {
            float m = 0.5 * (lo + hi);
            float f = m * (1.0 - a * wgt(m, kdir));
            if (f < dist) { lo = m; } else { hi = m; }
        }
        rho = 0.5 * (lo + hi);
    }
    float2 src = center + dir * rho;
    float wv = wgt(dist, kdir);

    // 3. water shockwave on the way back
    if (radius > 0.0) {
        float x = (dist - radius) / ringWidth;
        float env = exp(-x * x * 0.30);
        float wave = sin(x * 5.2) * env;
        src = src - dir * (wave * push);
        dispVec += dir * (wave * push * 0.16);
        light += 0.26 * max(wave, 0.0) * max(wave, 0.0) + 0.10 * env * max(wave, 0.0);
        shade += 0.16 * max(-wave, 0.0);
    }

    // sampling: blur where the area is being sucked, colour fringes where glass or water bends the picture
    float br = blur * wv;
    half4 c;
    if (br > 0.6) {
        float h = br * 0.7071;
        float b2 = br * 0.5;
        c = fetch(src);
        c += fetch(src + float2(br, 0.0));
        c += fetch(src + float2(-br, 0.0));
        c += fetch(src + float2(0.0, br));
        c += fetch(src + float2(0.0, -br));
        c += fetch(src + float2(h, h));
        c += fetch(src + float2(-h, h));
        c += fetch(src + float2(h, -h));
        c += fetch(src + float2(-h, -h));
        c += fetch(src + float2(b2, 0.0));
        c += fetch(src + float2(-b2, 0.0));
        c += fetch(src + float2(0.0, b2));
        c += fetch(src + float2(0.0, -b2));
        c = c * (1.0 / 13.0);
    } else if (length(dispVec) > 0.3) {
        half4 g = fetch(src);
        half4 r = fetch(src + dispVec);
        half4 b = fetch(src - dispVec);
        c = half4(r.r, g.g, b.b, g.a);
    } else {
        c = fetch(src);
    }

    // white bloom around the island and dimming of the pulled area
    float spot = clamp(1.0 - dist / bloomR, 0.0, 1.0);
    light += bloom * (spot * spot * 0.95 + 0.10 * wv);
    float la = clamp(light, 0.0, 1.0);
    c.rgb = c.rgb * (1.0 - clamp(dim * wv + shade, 0.0, 1.0)) + half3(la);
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
                // Without runtime shaders (Android 12) the pulled screen shrinks into the island instead.
                val fallback = shader == null && pull > 0.001f
                scaleX = if (fallback) 1f - 0.94f * pull else 1f
                scaleY = scaleX
                alpha = if (fallback) 1f - 0.6f * pull else 1f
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
    val sourceY = (restT + restB) / 2f

    val reach = hypot(width / 2f, height) + height * 0.25f
    val ring = PerformanceTimeline.ring(ms)
    val flash = PerformanceTimeline.flash(ms)
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("center", sourceX, sourceY)
    shader.setFloatUniform("r0", FULL_REACH * height)
    shader.setFloatUniform("r1", END_REACH * height)
    shader.setFloatUniform("pull", pull)
    shader.setFloatUniform("blur", 20f * density * e)
    shader.setFloatUniform("bloom", flash)
    shader.setFloatUniform("bloomR", height * (0.20f + 0.14f * flash))
    shader.setFloatUniform("dim", 0.22f * e)
    shader.setFloatUniform("radius", if (ring < 0f) -1f else reach * ring * 1.05f)
    shader.setFloatUniform("ringWidth", height * 0.12f)
    shader.setFloatUniform("push", if (ring < 0f) 0f else 26f * density * (1f - 0.55f * ring))
    shader.setFloatUniform("blobBox", box[0], box[1], box[2], box[3])
    shader.setFloatUniform("blobRad", box[4])
    shader.setFloatUniform("lens", lens)
    shader.setFloatUniform("lensBand", 18f * density)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}
