package com.hoisly.launcher.ui.glass

import androidx.compose.ui.unit.dp
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min
import com.hoisly.launcher.ui.theme.LiquidGlassTokens
import com.hoisly.launcher.ui.theme.Tokens

/**
 * Node behind [glass]: tracks the window position, draws Liquid glass when the style asks
 * for it and it can be drawn, Frosted glass otherwise, then the content on top.
 *
 * Everything that changes while the element is on screen (position, light, touch) is read
 * in the draw phase; nothing here causes a recomposition.
 */
internal class GlassNode(
    private var shape: Shape,
    private var tint: Color,
    private var stroke: Color,
    private var profile: GlassProfile,
    private var solidTint: Boolean = false,
) : DelegatingNode(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    override val shouldAutoInvalidate: Boolean get() = false

    private var windowPos = Offset.Zero

    // Outline, rebuilt only when the size, direction or shape change.
    private var outlineSize = Size.Unspecified
    private var outlineDirection = LayoutDirection.Ltr
    private val path = Path()
    private var outlineValid = false

    private val frosted = FrostedGlass()

    // Liquid glass state: created on first use on Android 13+.
    private var liquid: LiquidGlassPainter? = null
    private val frame = LiquidGlassFrame()
    private var liquidDrawn = false

    // Background brightness under the element, recomputed when it moves or the wallpaper changes.
    private var toneValid = false
    private var toneSource: GlassSource? = null
    private var tonePos = Offset.Unspecified
    private var toneSize = Size.Unspecified
    private var toneAlpha = 0f
    private var luminance = 0.5f

    // Touch reaction of buttons, see [GlassPress]. Only touch profiles get a pointer node: on a
    // panel it would swallow touches meant for what lies under it (a swipe that starts on the
    // dock must still turn the page).
    private var touchNode: GlassTouchNode? = null
    private val press = GlassPress { coroutineScope }

    override fun onAttach() {
        syncTouchNode()
    }

    private fun tintScale(style: GlassStyle): Float =
        if (solidTint) 1f else (style.tintAlpha / Tokens.GlassTint.alpha).coerceIn(0f, 4.0f)

    fun update(shape: Shape, tint: Color, stroke: Color, profile: GlassProfile, solidTint: Boolean = false) {
        if (solidTint != this.solidTint) {
            this.solidTint = solidTint
            toneValid = false
        }
        if (shape != this.shape) {
            this.shape = shape
            outlineValid = false
        }
        if (tint != this.tint) {
            this.tint = tint
            toneValid = false
        }
        this.stroke = stroke
        if (profile != this.profile) {
            this.profile = profile
            if (isAttached) syncTouchNode()
        }
        invalidateDraw()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val pos = coordinates.positionInWindow() + currentValueOf(LocalGlassWindowOrigin)
        if (pos != windowPos) {
            windowPos = pos
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        if (!outlineValid || size != outlineSize || layoutDirection != outlineDirection) {
            path.reset()
            path.addOutline(shape.createOutline(size, layoutDirection, this))
            frame.outline = glassOutlineOf(shape, size, layoutDirection, this)
            outlineSize = size
            outlineDirection = layoutDirection
            outlineValid = true
            frosted.onResize()
        }
        // Read in the draw phase, so a new wallpaper, style or light redraws this node.
        val source = currentValueOf(LocalGlassSource)
        val style = currentValueOf(LocalGlassStyle)

        liquidDrawn = false
        when {
            style.mode != GlassMode.Liquid -> GlassStats.modeFrosted++
            source == null -> GlassStats.noSource++
            source.sharp == null -> GlassStats.noSharp++
            frame.outline == null -> GlassStats.noOutline++
        }
        if (style.mode == GlassMode.Liquid && source?.sharp != null && Build.VERSION.SDK_INT >= LIQUID_GLASS_MIN_SDK) {
            // A pressed button grows and follows the finger, content included; the hit area stays put.
            if (press.measure(size.width, size.height, LiquidGlassTokens.PressGrow.toPx(), LiquidGlassTokens.DragStretch.toPx())) {
                withTransform({
                    translate(press.translationX, press.translationY)
                    scale(press.scaleX, press.scaleY, center)
                }) {
                    liquidDrawn = drawLiquid(source, style)
                    if (liquidDrawn) this@draw.drawContent()
                }
            } else {
                liquidDrawn = drawLiquid(source, style)
                if (liquidDrawn) drawContent()
            }
            if (liquidDrawn) {
                GlassStats.liquidOk++
                return
            }
            GlassStats.painterFailed++
        }

        // Frosted, or the flat tint without a wallpaper.
        val color = if (tint.isSpecified) {
            val globalScale = tintScale(style)
            tint.copy(alpha = (tint.alpha * globalScale).coerceIn(0f, 1f))
        } else Color.White.copy(alpha = style.tintAlpha)
        with(frosted) {
            drawBody(path, source, color, windowPos, style.fallback)
            if (style.gloss) {
                // Light falling from the top left, then a bright rim fading toward the middle.
                drawPath(path, androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.22f), 0.45f to Color.Transparent, 1f to Color.White.copy(alpha = 0.08f)))
                drawPath(path, androidx.compose.ui.graphics.Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.75f), 0.4f to Color.White.copy(alpha = 0.08f),
                    0.7f to Color.White.copy(alpha = 0.08f), 1f to Color.White.copy(alpha = 0.45f)),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx()))
            }
            if (style.edge) drawEdge(path, stroke.copy(alpha = (stroke.alpha * style.edgeStrength).coerceIn(0f, 1f)))
        }
        drawContent()
    }

    @RequiresApi(LIQUID_GLASS_MIN_SDK)
    private fun DrawScope.drawLiquid(source: GlassSource, style: GlassStyle): Boolean {
        updateTone(source, style)
        val rimToken = when (profile) {
            GlassProfile.Panel -> LiquidGlassTokens.PanelRim
            GlassProfile.Button -> LiquidGlassTokens.ButtonRim
            GlassProfile.SmallButton -> LiquidGlassTokens.SmallButtonRim
            GlassProfile.Tile -> LiquidGlassTokens.TileRim
        }
        val rim = effectiveRim(rimToken.toPx(), size.width, size.height)
        frame.windowPos = windowPos
        frame.rim = rim
        // Never further than the middle: the sample would come out on the other side.
        frame.refraction = min(
            rim * LiquidGlassTokens.MaxRefraction * style.refraction.coerceIn(0f, 1f),
            min(size.width, size.height) / 2f,
        )
        frame.blurStrength = style.blurStrength.coerceIn(0f, 1f)
        frame.highlight = stroke.copy(alpha = (stroke.alpha * style.edgeStrength).coerceIn(0f, 1f))
        frame.edge = style.edge
        frame.jewel = style.jewel
        frame.shadow = style.shadow
        frame.lightAngle = currentValueOf(LocalGlassLight).angle
        val touch = press.touch
        frame.touchX = touch.x
        frame.touchY = touch.y
        frame.touchAmount = press.amount.coerceIn(0f, 1f)
        val painter = liquid ?: LiquidGlassPainter().also { liquid = it }
        return with(painter) { draw(frame, source) }
    }

    /** Recomputes the tint for the background brightness only when something it depends on changed. */
    private fun updateTone(source: GlassSource, style: GlassStyle) {
        if (toneValid && source === toneSource && windowPos == tonePos && outlineSize == toneSize && style.tintAlpha == toneAlpha) return
        toneValid = true
        toneSource = source
        tonePos = windowPos
        toneSize = outlineSize
        toneAlpha = style.tintAlpha
        val k = source.downscale.toFloat()
        luminance = source.luminance?.mean(
            windowPos.x / k, windowPos.y / k,
            (windowPos.x + outlineSize.width) / k, (windowPos.y + outlineSize.height) / k,
        ) ?: luminance
        if (tint.isSpecified) {
            // Per-surface hue/opacity remains available, but the global Hiosly glass-opacity
            // control scales every surface consistently instead of being bypassed by a tint.
            val globalScale = tintScale(style)
            fixedTone(tint.red, tint.green, tint.blue, (tint.alpha * globalScale).coerceIn(0f, 1f), luminance, frame.tone)
        } else {
            glassTone(luminance, style.tintAlpha, frame.tone)
        }
    }

    private fun syncTouchNode() {
        val node = touchNode
        if (profile.touch && node == null) {
            touchNode = delegate(GlassTouchNode(press, ::touchEnabled))
        } else if (!profile.touch && node != null) {
            undelegate(node)
            touchNode = null
        }
    }

    /** Frosted glass has nothing to light up: its buttons don't react. */
    private fun touchEnabled(): Boolean = liquidDrawn

    override fun onDetach() {
        press.reset()
    }
}
