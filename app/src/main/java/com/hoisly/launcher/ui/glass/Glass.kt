package com.hoisly.launcher.ui.glass

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.theme.Tokens

/** Blurred wallpaper shared by all glass surfaces. `null` means no access: a flat tint is drawn instead. */
val LocalGlassSource = compositionLocalOf<GlassSource?> { null }

/** Where this composition's window starts, in the main window's pixels. Non-zero only inside a Popup (a window of its own). */
val LocalGlassWindowOrigin = compositionLocalOf { Offset.Zero }

/**
 * User-adjustable look of glass surfaces: [tintAlpha] of the default white tint, the [edge]
 * highlight, the rendering [mode] and, for Liquid glass, the [refraction] strength (0..1).
 * [mode] is a request: Android 12 and a shader that failed to compile always get Frosted.
 */
data class GlassStyle(
    val tintAlpha: Float = Tokens.GlassTint.alpha,
    val edge: Boolean = true,
    /** false = tanpa bayangan di sekeliling kaca. */
    val shadow: Boolean = true,
    val mode: GlassMode = GlassMode.Frosted,
    val refraction: Float = SettingsState.DEFAULT_GLASS_REFRACTION,
    /** Explicit readable body when there is no sampled backdrop (e.g. a window over other apps). */
    val fallback: Color = Tokens.GlassFallback,
    /** 0 = sharp/clear body, 1 = maximum blurred body. Independent from tint opacity. */
    val blurStrength: Float = SettingsState.DEFAULT_GLASS_BLUR_STRENGTH,
    /** Multiplier of the edge highlight, 0..2. */
    val edgeStrength: Float = 1f,
    /** Garis hitam di sisi kiri-kanan, 0..2; 1 = sama dengan Control Center. */
    val darkEdge: Float = 1f,
    /** Kaca tebal premium: kilap hanya di dua sudut, bias warna tipis (ikon mode Clear). */
    val jewel: Boolean = false,
    /** Grafik Rendah: isian polos tembus, tanpa gambar buram dan tanpa lensa Cair. */
    val flat: Boolean = false,
)

val LocalGlassStyle = compositionLocalOf { GlassStyle() }

/** The glass look chosen in these settings; [tintAlpha] overrides the brightness while a slider is dragged. */
fun SettingsState.glassStyle(tintAlpha: Float = glassTint, refraction: Float = glassRefraction): GlassStyle =
    GlassStyle(
        tintAlpha = tintAlpha,
        edge = glassEdge,
        mode = effectiveGlassMode,
        refraction = refraction,
        blurStrength = if (blurEffect) glassBlurStrength else 0f,
        edgeStrength = glassEdgeStrength,
        darkEdge = glassDarkEdge,
        flat = performanceMode,
        fallback = if (performanceMode) Tokens.GlassFlat else Tokens.GlassFallback,
    )

/** Glass is always Frosted in Performance mode, whatever [SettingsState.glassMode] holds. */
val SettingsState.effectiveGlassMode: GlassMode
    get() = if (performanceMode) GlassMode.Frosted else glassMode

/** Direction of the light on Liquid glass; the default one never moves (light from the top). */
val LocalGlassLight = staticCompositionLocalOf { GlassLight() }

/**
 * Lens of a Liquid glass surface and whether it reacts to touch. Frosted glass ignores it.
 */
enum class GlassProfile(internal val touch: Boolean) {
    /** Dock, cards, sheets: a wide rim, no touch reaction (taps belong to the content). */
    Panel(touch = false),
    /** Capsule buttons and fields: the highlight flashes where touched and the glass gives a little. */
    Button(touch = true),
    /** Small round buttons: like [Button] with a thinner lens. */
    SmallButton(touch = true),
    /** Icon-sized tiles (folders): a thin rim, no touch reaction. */
    Tile(touch = false),
}

/**
 * Draws a glass background clipped to [shape] and the element's content on top of it.
 *
 * Frosted (and the fallback for Android 12 or a failed shader): the slice of the blurred
 * wallpaper right under this element, a light [tint] on top and a thin gradient [stroke]
 * that imitates the highlight on the glass edge.
 *
 * Liquid (Android 13+): a shader computes a thick lens from the wallpaper under the element:
 * the rim refracts it, the body is blurred and tinted, a Fresnel highlight in the [stroke]
 * color follows [LocalGlassLight], and [profile] sets the lens and the touch reaction.
 *
 * An unspecified [tint] follows [LocalGlassStyle] (and, when Liquid, the brightness of the
 * background); the edge is drawn only when the style enables it. Without wallpaper access
 * both modes draw the same flat tint. The element tracks its own window position, so it
 * stays correct while scrolling, with no state and no recomposition when it moves.
 */
fun Modifier.glass(
    shape: Shape,
    tint: Color = Color.Unspecified,
    stroke: Color = Tokens.GlassStroke,
    profile: GlassProfile = GlassProfile.Panel,
    /** True: [tint] is used exactly as given and is NOT scaled by the global glass-opacity setting (active white tiles). */
    solidTint: Boolean = false,
    /** Fixed window position of an element that is moved by a layer animation, so it isn't redrawn per frame. */
    pinnedPosition: Offset? = null,
): Modifier = this then GlassElement(shape, tint, stroke, profile, solidTint, pinnedPosition)

private data class GlassElement(
    val shape: Shape,
    val tint: Color,
    val stroke: Color,
    val profile: GlassProfile,
    val solidTint: Boolean,
    val pinnedPosition: Offset?,
) : ModifierNodeElement<GlassNode>() {
    override fun create(): GlassNode = GlassNode(shape, tint, stroke, profile, solidTint, pinnedPosition)

    override fun update(node: GlassNode) = node.update(shape, tint, stroke, profile, solidTint, pinnedPosition)

    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
        properties["shape"] = shape
        properties["tint"] = tint
        properties["stroke"] = stroke
        properties["profile"] = profile
        properties["solidTint"] = solidTint
    }
}

/**
 * Frosted glass: the blurred wallpaper painted with a positioned bitmap shader in a single
 * path fill, a tint color filter and a gradient edge. Caches rebuild only when the wallpaper,
 * the tint or the stroke change.
 */
internal class FrostedGlass {
    private var shaderImage: ImageBitmap? = null
    private var shader: Shader? = null
    private var shaderBrush: Brush? = null
    private var filterColor: Color = Color.Unspecified
    private var tintFilter: ColorFilter? = null
    private val matrix = android.graphics.Matrix()

    /** Fills [path] with the wallpaper under [windowPos] tinted by [color], or a flat tint without [source]. */
    fun DrawScope.drawBody(path: Path, source: GlassSource?, color: Color, windowPos: Offset, fallback: Color) {
        if (source == null) {
            drawPath(path, fallback)
            return
        }
        if (color != filterColor || tintFilter == null) {
            filterColor = color
            tintFilter = ColorFilter.tint(color, BlendMode.SrcOver)
        }
        if (source.image !== shaderImage) {
            shaderImage = source.image
            shader = ImageShader(source.image, TileMode.Clamp, TileMode.Clamp)
            shaderBrush = ShaderBrush(shader!!)
        }
        // The shader maps the downscaled wallpaper onto the screen, shifted to this element.
        val k = source.downscale.toFloat()
        matrix.setScale(k, k)
        matrix.postTranslate(-windowPos.x, -windowPos.y)
        shader!!.setLocalMatrix(matrix)
        drawPath(path, shaderBrush!!, colorFilter = tintFilter)
    }

    /** Garis tepi seperti Control Center: putih di atas-bawah, hitam di kiri-kanan. */
    fun DrawScope.drawEdge(path: Path, white: Float, dark: Float) {
        val w = Color.White.copy(alpha = GlassEdge.white(white))
        val b = Color.Black.copy(alpha = GlassEdge.black(dark))
        // Setengah garis terpotong clip, jadi yang terlihat 0,9dp.
        val line = Stroke(1.8f * density)
        clipPath(path) {
            drawPath(path, Brush.verticalGradient(0f to w, 0.2f to w, 0.4f to Color.Transparent, 0.6f to Color.Transparent, 0.8f to w, 1f to w), style = line)
            drawPath(path, Brush.horizontalGradient(0f to b, 0.12f to Color.Transparent, 0.88f to Color.Transparent, 1f to b), style = line)
        }
    }

    /** Tidak ada cache yang bergantung pada ukuran. */
    fun onResize() = Unit
}

/** Takaran garis tepi Control Center (CC_RIM_AGSL). */
internal object GlassEdge {
    fun white(strength: Float): Float = (0.85f * strength).coerceIn(0f, 1f)
    fun black(strength: Float): Float = (0.38f * strength).coerceIn(0f, 1f)
}
