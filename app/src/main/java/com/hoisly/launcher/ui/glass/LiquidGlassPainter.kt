package com.hoisly.launcher.ui.glass

import androidx.compose.ui.unit.dp
import android.graphics.Paint
import androidx.annotation.RequiresApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.hoisly.launcher.ui.shape.CONTINUOUS_LIMIT_RATIO
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import com.hoisly.launcher.ui.shape.IconShape
import com.hoisly.launcher.ui.theme.LiquidGlassTokens
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The shader's view of [shape] at [size], or null for shapes it can't describe (those
 * elements stay Frosted). Continuous corners become superellipses, see [GlassOutline].
 */
internal fun glassOutlineOf(shape: Shape, size: Size, layoutDirection: LayoutDirection, density: Density): GlassOutline? {
    val w = size.width
    val h = size.height
    return when (shape) {
        is ContinuousRoundedShape -> GlassOutline.continuous(w, h, shape.cornerRadius(size, density))
        is com.hoisly.launcher.ui.shape.IosShape -> {
            val half = min(w, h) / 2f
            val r = shape.topStart.toPx(size, density).coerceAtMost(half)
            // Kapsul (dock, pil Search): sisi melengkung sama dengan path IosShape.
            if (r >= half * 0.98f && kotlin.math.abs(w - h) >= 1f) {
                GlassOutline(w, h, half, half, half, half, GlassOutline.rounded(w, h, r, r, r, r).exponent, 1f, 1f, com.hoisly.launcher.ui.shape.CAPSULE_FAT)
            } else {
                GlassOutline.rounded(w, h, r, r, r, r)
            }
        }
        is com.hoisly.launcher.ui.shape.DockShape -> shape.glass(size, density)
        is IconShape -> {
            val side = min(w, h)
            if (shape.cornerRatio <= CONTINUOUS_LIMIT_RATIO) {
                GlassOutline.continuous(w, h, side * shape.cornerRatio)
            } else {
                val r = side * shape.cornerRatio.coerceAtMost(0.5f)
                GlassOutline.rounded(w, h, r, r, r, r)
            }
        }
        is RoundedCornerShape -> {
            val start = shape.topStart.toPx(size, density)
            val end = shape.topEnd.toPx(size, density)
            val bottomEnd = shape.bottomEnd.toPx(size, density)
            val bottomStart = shape.bottomStart.toPx(size, density)
            if (layoutDirection == LayoutDirection.Ltr) {
                GlassOutline.rounded(w, h, start, end, bottomEnd, bottomStart)
            } else {
                GlassOutline.rounded(w, h, end, start, bottomStart, bottomEnd)
            }
        }
        RectangleShape -> GlassOutline.rounded(w, h, 0f, 0f, 0f, 0f)
        else -> null
    }
}

/** Per-draw input of [LiquidGlassPainter]; owned and refilled by the node, never reallocated. */
internal class LiquidGlassFrame {
    var outline: GlassOutline? = null
    var windowPos: Offset = Offset.Zero
    var rim: Float = 0f
    var refraction: Float = 0f
    var blurStrength: Float = 0.65f
    val tone: GlassTone = GlassTone()
    var highlight: Color = Tokens.GlassStroke
    var edge: Boolean = true
    var shadow: Boolean = true
    var jewel: Boolean = false
    var edgeStrength: Float = 1f
    var darkEdge: Float = 1f
    /** Tilt of the light from its base direction, radians. */
    var lightAngle: Float = 0f
    var touchX: Float = 0f
    var touchY: Float = 0f
    var touchAmount: Float = 0f
}

/** Draws one Liquid Glass element with the shared [LiquidGlassShader]. */
@RequiresApi(LIQUID_GLASS_MIN_SDK)
internal class LiquidGlassPainter {
    private val paint = Paint()

    /** Returns false (nothing drawn) when the shader is unavailable; the caller then draws Frosted. */
    fun DrawScope.draw(frame: LiquidGlassFrame, source: GlassSource): Boolean {
        val outline = frame.outline ?: return false
        val sharp = source.sharp ?: return false
        val body = source.body ?: return false
        val shader = LiquidGlassShader.get() ?: return false
        LiquidGlassShader.bind(shader, sharp, body, 1f / source.sharpDownscale)
        LiquidGlassShader.setConstants(shader, this)

        if (frame.jewel) {
            // lebar kilap, pantulan sisi seberang, cahaya rata (hampir nol = bukan garis), ketajaman
            shader.setFloatUniform("specular", 3.dp.toPx(), 0.8f, 0.06f, 3f)
            // bias warna, kejernihan tepi, saturasi, cahaya di dalam bevel
            shader.setFloatUniform("optics", 0f, 1f, 1.1f, 0.55f)
        }
        val tone = frame.tone
        shader.setFloatUniform("size", outline.width, outline.height)
        shader.setFloatUniform("origin", frame.windowPos.x, frame.windowPos.y)
        shader.setFloatUniform("corners", outline.topLeft, outline.topRight, outline.bottomRight, outline.bottomLeft)
        shader.setFloatUniform("exponent", outline.exponent)
        shader.setFloatUniform("stretch", outline.stretchX, outline.stretchY)
        shader.setFloatUniform("bulge", outline.bulge)
        shader.setFloatUniform("lens", frame.rim, frame.refraction)
        // Ikon Clear: lensa lebih lebar dan pembiasan jauh lebih kuat.
        if (frame.jewel) shader.setFloatUniform("lens", frame.rim * 1.35f, frame.refraction * 1.4f)
        shader.setFloatUniform("blurStrength", frame.blurStrength.coerceIn(0f, 1f))
        shader.setFloatUniform("tint", tone.red, tone.green, tone.blue, tone.alpha)
        // The stroke color of the call site colors the rim; its alpha is relative to the default stroke.
        val hl = frame.highlight
        val lines = frame.edge && hl.alpha > 0f
        shader.setFloatUniform("rimColor", 1f, 1f, 1f, if (lines) GlassEdge.white(frame.edgeStrength) else 0f)
        shader.setFloatUniform("darkLine", if (lines) GlassEdge.black(frame.darkEdge) else 0f)
        shader.setFloatUniform("tilt", cos(frame.lightAngle), sin(frame.lightAngle))
        // Angle 0 = light from the top of the screen (y grows downwards), negative = from the left.
        val angle = LIGHT_BASE + frame.lightAngle
        shader.setFloatUniform("lightDir", sin(angle), -cos(angle))
        shader.setFloatUniform("shadowOpacity", if (frame.shadow) LiquidGlassTokens.ShadowOpacity * tone.shadow else 0f)
        shader.setFloatUniform(
            "touch",
            frame.touchX, frame.touchY, frame.touchAmount,
            min(outline.width, outline.height) * LiquidGlassTokens.TouchGlowRadius,
        )

        paint.shader = shader
        // The shadow reaches past the element; the glass itself is anti-aliased by the shader.
        val m = LiquidGlassTokens.ShadowRadius.toPx() + LiquidGlassTokens.ShadowOffsetY.toPx()
        drawIntoCanvas { it.nativeCanvas.drawRect(-m, -m, outline.width + m, outline.height + m, paint) }
        return true
    }

    private companion object {
        val LIGHT_BASE: Float = Math.toRadians(LiquidGlassTokens.LightBaseDegrees.toDouble()).toFloat()
    }
}
