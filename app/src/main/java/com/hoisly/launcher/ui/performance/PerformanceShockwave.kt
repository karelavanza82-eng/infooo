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
// Limited to the widget area: the suction fades out before the first row of app icons (the icons and dock stay still).
private const val FULL_REACH = 0.12f
private const val END_REACH = 0.285f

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
uniform float ell;

float wgt(float rho) {
    return 1.0 - smoothstep(r0, r1, rho);
}

float invertPull(float dist, float a) {
    // a > 0: the area is sucked up (squeezed). a < 0: it is thrown down past rest (stretched). Both maps are
    // monotonic, so rows never cross and a pixel never shows two places at once (no duplicated icons).
    float rho = dist;
    if (abs(a) > 0.001 && dist < r1) {
        float lo = a > 0.0 ? dist : dist / (1.0 - a);
        float hi = a > 0.0 ? min(dist / (1.0 - a), r1) : dist;
        for (int i = 0; i < 11; i++) {
            float m = 0.5 * (lo + hi);
            float f = m * (1.0 - a * wgt(m));
            if (f < dist) { lo = m; } else { hi = m; }
        }
        rho = 0.5 * (lo + hi);
    }
    return rho;
}

// d rho / d dist of the pull map, in closed form: replaces a second bisection per pixel (half the work).
float pullSpan(float rho, float a) {
    if (abs(a) < 0.001 || rho >= r1) return 1.0;
    float t = clamp((rho - r0) / (r1 - r0), 0.0, 1.0);
    float dw = -6.0 * t * (1.0 - t) / (r1 - r0);
    float fp = 1.0 - a * wgt(rho) - a * rho * dw;
    return max(1.0 / max(fp, 0.04), 1.0);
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
        float sdE = (length(pp / hs) - 1.0) * min(hs.x, hs.y);
        sd = mix(sd, sdE, ell);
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
    float a = pull >= 0.0 ? 0.80 * pull : 0.90 * pull;
    float rho = invertPull(dist, a);
    float span = pullSpan(rho, a);
    float2 src = float2(p.x, yc + rho);
    float wv = wgt(dist);

    // 3. the wave on the way back is TRANSPARENT: nothing is drawn, no line, no light. A single smooth lens-like
    //    band travels away from the island; what is inside it is magnified a little (icons swell gradually as the
    //    band passes and settle back). src moves by push * x * exp(-x^2): one lobe, no oscillation, and its slope
    //    stays far below 1, so the picture never folds over itself.
    if (radius > 0.0) {
        float2 dd = p - ringCenter;
        float rd = length(dd);
        float x = (rd - radius) / ringWidth;
        float2 dir = dd / max(rd, 1.0);
        src -= dir * (x * exp(-x * x) * push);
    }

    // sampling: a real soft blur where the area is being sucked. Many samples with gaussian weights and a
    // per-pixel rotation: the squeezed rows melt into a smooth haze instead of showing separate ghost copies
    // (the old 16 samples left repeated, shadowy copies of text and icons).
    float br = blur * wv;
    float ry = min(br + 0.5 * span, 140.0);
    half4 c;
    if (br > 0.6 || span > 1.5) {
        // 20 taps (was 40), stratified along the squeeze with a per-pixel jitter: a smooth haze, no ghost copies,
        // and half the texture reads per frame.
        float n = fract(52.9829189 * fract(dot(p0, float2(0.06711056, 0.00583715))));
        half4 acc = half4(0.0);
        float wsum = 0.0;
        for (int i = 0; i < 20; i++) {
            float u = (float(i) + n) / 20.0 * 2.0 - 1.0;
            float w2 = exp(-2.0 * u * u);
            float xo = sin(float(i) * 2.39996 + n * 6.2831853) * br * 0.9 * (1.0 - 0.3 * abs(u));
            acc += fetch(src + float2(xo, u * ry)) * w2;
            wsum += w2;
        }
        c = acc * (1.0 / wsum);
    } else {
        c = fetch(src);
    }

    // white bloom at the top of the screen and dimming of the pulled area
    float2 bd = float2((p0.x - size.x * 0.5) / (size.x * 0.75), p0.y / bloomR);
    float spot = clamp(1.0 - length(bd), 0.0, 1.0);
    light += bloom * (spot * spot * 1.10 + 0.20 * wv);
    // a little RGB in the haze: soft cyan / magenta / orange around the white core, never separate strips
    float3 fringe = float3(0.0);
    if (bloom > 0.01 && spot > 0.0) {
        float ang = atan(bd.y, bd.x) / 6.2831853;
        float3 chroma = 0.5 + 0.5 * cos(6.2831853 * (ang + float3(0.0, 0.33, 0.67)));
        fringe = chroma * (0.20 * bloom * spot * (1.0 - spot) * 4.0);
    }
    float la = clamp(light, 0.0, 1.0);
    c.rgb = c.rgb * (1.0 - clamp(dim * wv, 0.0, 1.0)) + half3(la) + half3(fringe);
    c.a = clamp(c.a + (la + max(fringe.r, max(fringe.g, fringe.b))) * (1.0 - c.a), 0.0, 1.0);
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
    // While the effect runs, ask the system for the highest refresh rate of the display (120 Hz where it exists).
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.LaunchedEffect(view) {
        androidx.compose.runtime.snapshotFlow { PerformanceFx.running }.collect { PerformanceFrameRate.request(view, it) }
    }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val ms = PerformanceFx.elapsedMs
                val pull = PerformanceTimeline.snap(ms)
                val lens = PerformanceTimeline.lens(ms)
                val active = kotlin.math.abs(pull) > 0.001f || lens > 0.001f || PerformanceTimeline.ring(ms) >= 0f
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
    val ringWidth = height * 0.22f
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("yc", GATHER_LINE * height)
    shader.setFloatUniform("r0", FULL_REACH * height)
    shader.setFloatUniform("r1", END_REACH * height)
    shader.setFloatUniform("pull", pull)
    shader.setFloatUniform("blur", 20f * density * e)
    shader.setFloatUniform("bloom", flash)
    shader.setFloatUniform("bloomR", height * (0.14f + 0.34f * flash))
    shader.setFloatUniform("dim", 0.18f * e)
    shader.setFloatUniform("radius", if (ring < 0f) -1f else height * 1.15f * ring)
    shader.setFloatUniform("ringCenter", sourceX, (restT + restB) / 2f)
    shader.setFloatUniform("ringWidth", ringWidth)
    // 0.12 of the band width keeps the displacement far below the point where rows would cross each other.
    // 0.22 of the band width: icons swell by about 28% at the crest and the mapping stays monotonic (no folding).
    val fade = 1f - ring * ring * (3f - 2f * ring)
    shader.setFloatUniform("push", if (ring < 0f) 0f else 0.22f * ringWidth * fade)
    shader.setFloatUniform("ell", PerformanceTimeline.oval(ms))
    shader.setFloatUniform("blobBox", box[0], box[1], box[2], box[3])
    shader.setFloatUniform("blobRad", box[4])
    shader.setFloatUniform("lens", lens)
    shader.setFloatUniform("glassY", box[1] + (box[3] - box[1]) * PerformanceTimeline.GLASS_LINE)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}
