package io.github.neoruaa.glasmio.glass.render.highlight

import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import android.os.Build
import androidx.compose.ui.graphics.nativeCanvas

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import io.github.neoruaa.glasmio.glass.LiquidContactShape
import io.github.neoruaa.glasmio.glass.render.RuntimeShader
import io.github.neoruaa.glasmio.glass.render.RuntimeShaderCacheImpl
import io.github.neoruaa.glasmio.glass.render.asComposeShader
import io.github.neoruaa.glasmio.glass.render.isRuntimeShaderSupported
import io.github.neoruaa.glasmio.glass.render.internal.ShapeProvider

internal data class HighlightElement(
    val shapeProvider: ShapeProvider,
    val highlight: () -> Highlight?,
) : ModifierNodeElement<HighlightNode>() {
    override fun create() = HighlightNode(shapeProvider, highlight)

    override fun update(node: HighlightNode) {
        node.shapeProvider = shapeProvider
        node.highlight = highlight
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glassHighlight"
        properties["highlight"] = highlight
    }
}

internal class HighlightNode(
    var shapeProvider: ShapeProvider,
    var highlight: () -> Highlight?,
) : Modifier.Node(), DrawModifierNode {
    private val cache = RuntimeShaderCacheImpl()
    private val paint = Paint()
    private val path = Path()
    private var geometry: Geometry? = null
    private var style: HighlightStyle? = null
    private var shader: RuntimeShader? = null
    private var lastWidth = Float.NaN
    private var nativeBlender: NativeVibrantColorMatrixBlender? = null

    override fun ContentDrawScope.draw() {
        drawContent()
        val effect = highlight() ?: return
        if (size.minDimension <= 0f || effect.alpha <= 0f || effect.width.value <= 0f) return
        // Semua sorotan memakai garis tepi Control Center, apa pun gayanya.
        path.rewind()
        when (val outline = shapeProvider.shape.createOutline(size, layoutDirection, this)) {
            is Outline.Rectangle -> path.addRect(outline.rect)
            is Outline.Rounded -> path.addRoundRect(outline.roundRect)
            is Outline.Generic -> path.addPath(outline.path)
        }
        val strength = effect.alpha.coerceIn(0f, 1f)
        val w = Color.White.copy(alpha = GlassEdgeLevels.white * strength)
        val k = Color.Black.copy(alpha = GlassEdgeLevels.black * strength)
        val line = Stroke(1.8f * density)
        clipPath(path) {
            drawPath(path, Brush.verticalGradient(0f to w, 0.2f to w, 0.4f to Color.Transparent, 0.6f to Color.Transparent, 0.8f to w, 1f to w), style = line)
            drawPath(path, Brush.horizontalGradient(0f to k, 0.12f to Color.Transparent, 0.88f to Color.Transparent, 1f to k), style = line)
        }
    }

    override fun onDetach() {
        cache.clear()
        paint.shader = null
        shader = null
        style = null
        geometry = null
        nativeBlender = null
    }

    private data class Geometry(
        val shape: Shape,
        val size: Size,
        val direction: LayoutDirection,
        val density: Float,
        val fontScale: Float,
    )
}
