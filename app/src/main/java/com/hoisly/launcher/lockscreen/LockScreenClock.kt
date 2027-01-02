package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RuntimeShader
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.BlendMode
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.glass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.hoisly.launcher.R
import kotlin.math.min
import android.content.Context
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.nio.ByteBuffer

/** SF Pro Rounded Semibold — the date / label font of the "PRESET V11 iOS GLASS" KLCK preset. */
val LockRoundedFont: FontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.Tann

/** Glass source reserved for the lock-screen clock digits; when set it wins over [com.hoisly.launcher.ui.glass.LocalGlassSource] (see HOISLY-CLOCK-STICKY-GLASS). */
/** Nilai gerak lembar lockscreen; berubah = jam kaca menggambar ulang dari posisi barunya. */
internal val LocalClockGlassMotion = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 0f } }

internal val LocalClockGlassSource = androidx.compose.runtime.staticCompositionLocalOf<com.hoisly.launcher.ui.glass.GlassSource?> { null }

/**
 * The fixed big iOS-Glass clock: the preset's own tall, narrow "MyFontlarge" digits, filling the
 * given box (as large as fits, centred horizontally, hanging from the top).
 *
 * The digits are RAISED glass, like the iOS lock screen: a bevel lit from the top-left (bright inner
 * edge), shaded on the bottom-right, a thin specular rim and a soft cast shadow around them. The body
 * follows the global glass mode of Hoisly:
 *  - Frosted: the blurred wallpaper under the digits with a milky tint and a wide, soft bevel;
 *  - Liquid: clear glass (the sharp wallpaper, no blur, almost no tint) with a crisper bevel.
 *
 * The digits are drawn from their real outlines (Paint.getTextPath) so the ink — not the font's
 * line box — fills the box. [brightness] adjusts the tint and the strength of the bevel.
 */
@Composable
fun GlassClock(
    text: String,
    brightness: Float,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_clock,
    tint: Color = Color.White,
    aod: Boolean = false,
    /** Hoisly 3: flat, solid fill in this colour (no glass, no relief). Unspecified = the normal glass clock. */
    solid: Color = Color.Unspecified,
    /** -1 = thinnest .. 0 = the font as it is .. 1 = boldest. Same typeface, only the outline is grown / eroded. */
    weight: Float = 0f,
    /** True: the digits fill the box exactly (width and height stretched independently) instead of keeping the font's proportions. */
    stretch: Boolean = false,
    /** true = polished silver body; false = see-through frosted glass like the "Liquid Fake" preset. */
    silver: Boolean = true,
    /** true = Prismal liquid glass (AGSL lens refraction at the digit edges, API 33+). Falls back to the old silver/glass body below API 33. */
    prismal: Boolean = true,
    /** true = the KLCK preset look (iOS 26 beta2 by Alan): pastel gradient colour + blur + a bright edge highlight. Only the lock-screen big clock sets this. */
    klck: Boolean = false,
    /** v134: while the finger resizes the clock, draw only a cheap flat glass fill (no relief / height-map rebuild per frame) so the drag is smooth. The full glass returns on release. */
    lite: Boolean = false,
    /** 0 = tinggi penuh .. 1 = paling pendek. Lebar tidak berubah (dipakai saat notifikasi digeser). */
    squash: () -> Float = { 0f },
) {
    // Jam lockscreen & NC: liquid glass seperti widget Home. AOD tetap memakai gambarnya sendiri.
    val paramsContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { ClockGlassParams.load(paramsContext) }
    val kaca = !aod && ClockGlassParams.liquid && Build.VERSION.SDK_INT >= 33
    @Suppress("NAME_SHADOWING") val solid = if (kaca) Color.Unspecified else solid
    // Kaca memakai satu jalur render untuk SEMUA font, supaya slider selalu berpengaruh.
    @Suppress("NAME_SHADOWING") val klck = klck || kaca
    @Suppress("NAME_SHADOWING") val silver = silver && !kaca
    if (!aod && !kaca) {
        val color = if (solid.isSpecified && solid != Color.Black) solid else if (solid == Color.Black) Color.Black else tint
        HoislySolidClock(text, color.copy(alpha = 1f), modifier, fontRes, weight, stretch, squash = squash)
        return
    }
    if (kaca) {
        ClearGlassClock(text, tint.takeIf { it.isSpecified && it != Color.White }, modifier, fontRes, weight, stretch, squash, lite)
        return
    }
    // v190: jam Hoisly digambar persis oleh kode jam versi "fixed" (folder fixedclock).
    if (fontRes == R.font.hoisly_lock_clock && !isVariableClockFont(fontRes) && !solid.isSpecified && !kaca) {
        com.hoisly.launcher.lockscreen.fixedclock.FixedGlassClock(
            text = text, brightness = brightness, modifier = modifier, fontRes = fontRes, tint = tint, aod = aod,
            weight = weight, stretch = stretch, silver = silver, prismal = prismal, klck = klck,
        )
        return
    }
    // Two looks again: [silver] = polished silver relief, otherwise the clear liquid glass (glassV2 below).
    val latestSquash by androidx.compose.runtime.rememberUpdatedState(squash)
    val squashStep = remember { androidx.compose.runtime.derivedStateOf { Math.round(latestSquash() * 100f) / 100f } }
    val solidOn = solid.isSpecified
    val prismalOn = (prismal || klck) && !aod && !solidOn && Build.VERSION.SDK_INT >= 33
    val glassLayer = rememberGraphicsLayer()
    val typeface = rememberClockTypeface(fontRes)
    val morphContext = LocalContext.current
    // The default lock-screen font is replaced by the newest clock (own glyph paths + silver glass relief);
    // the other fonts the user can pick keep their own digits.
    // Every font gets the SAME silver glass renderer as the default Hoisly clock (before, other fonts only got a faint
    // see-through outline). The digit shapes still come from each font; only the look is shared.
    val newClock = true
    // Digit shapes: the old font digits (hoisly_lock_clock.otf) or the new own glyph paths. The new glass style stays either way.
    val ownGlyphs = newClock && CLOCK_OWN_GLYPHS
    // v132: the default clock font is SF Pro VARIABLE (like jam-tarik-sfpro.html): pulling the clock changes wght / wdth, see [fitVariableClock].
    val variableClock = isVariableClockFont(fontRes)
    val defaultVariation = if (variableClock) varSettings(VF_WGHT_DEFAULT, VF_WDTH_DEFAULT) else null
    val outline = remember(text, typeface, weight, ownGlyphs, defaultVariation) {
        if (variableClock) SfVar.outline(morphContext, text, weight, 0f, 0f, isTallClockFont(fontRes)) else clockOutline(typeface, text, weight, ownGlyphs, defaultVariation)
    }
    val b = brightness.coerceIn(0f, 1f)
    // The same decision the rest of Hoisly uses: Liquid only when asked for AND supported, else Frosted.
    val globalStyle = LocalGlassStyle.current
    // Glass source, light and window origin of the Hoisly glass renderer: the digits are drawn with the same shader maths (HoislyGlyphGlass).
    // HOISLY-CLOCK-STICKY-GLASS: the clock must never drop back to the old shader look. Its glass source can be null for a moment
    // (wallpaper reloading after screen on/off, blur slider rebuilding the body, Notification Center before the wallpaper arrived).
    // So it prefers the clock's own source (LocalClockGlassSource, always provided by the Notification Center) and otherwise keeps
    // the LAST complete source it ever saw instead of flipping to the old look for a few frames.
    val liveGlassSource = LocalClockGlassSource.current ?: com.hoisly.launcher.ui.glass.LocalGlassSource.current
    val lastGoodSource = remember { arrayOfNulls<com.hoisly.launcher.ui.glass.GlassSource>(1) }
    val liveComplete = liveGlassSource?.takeIf { it.sharp != null && it.body != null }
    if (liveComplete != null) lastGoodSource[0] = liveComplete
    val glassSource = liveComplete ?: lastGoodSource[0] ?: liveGlassSource
    val glassLight = com.hoisly.launcher.ui.glass.LocalGlassLight.current
    val windowOrigin = com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin.current
    val winPos = remember { mutableStateOf(Offset.Zero) }
    val glyphTone = remember { com.hoisly.launcher.ui.glass.GlassTone() }
    val glyphParams = remember { HoislyGlyphGlass.Params() }
    // The digits are glass of the shared Hoisly renderer (always Liquid here) and use the GLOBAL blur strength of the
    // glass settings, like every other glass surface. The relief below only adds the bevel along the digit outline.
    val style = globalStyle.copy(mode = GlassMode.Liquid, edge = false, refraction = 0f, flat = false)
    val liquid = resolveGlassMode(GlassMode.Liquid, Build.VERSION.SDK_INT, isLiquidGlassReady()) == GlassMode.Liquid
    // Plain white = the default look: polished SILVER. Any other tint is a colour the user picked: it dominates
    // the body, the silver stays faintly visible underneath, and the relief (blur, bevel, shadow) is untouched.
    val custom = tint.takeIf { it.isSpecified && it != Color.White }
    val cache = remember { ClockReliefCache() }
    // Antonio / Bebas Neue: pulling the clock taller must not thicken the horizontal strokes (see [keepBarThickness]).
    val glassContext = LocalContext.current
    val strokeFix = stretch && isUniformStrokeFont(fontRes)
    val barUnits = remember(typeface) { barThickness(typeface) }
    val silverLook = silver
    // New clear-glass look (SDF bevel + refraction + lighting in one AGSL pass). Only the Kaca look of the KLCK clock, API 33+.
    // Two looks again, chosen in the editor (clockLook): "glass" = the clear liquid glass that follows the font (this SDF pass),
    // "silver" = the polished silver relief (Prismal lens + ClockGlassRelief).
    val glassV2 = klck && !silver && !aod && !solidOn && Build.VERSION.SDK_INT >= 33
    // Clear-glass look on a device that can draw Hoisly Liquid glass: the digits use the Hoisly glass maths and the GLOBAL blur.
    val useHoisly = glassV2 && glassSource?.sharp != null && glassSource.body != null
    LaunchedEffect(Unit) { ClockGlassParams.load(glassContext) }
    // The glass renderer's rim/lens belongs to the BOX around the digits. Where the ink touches the box it would
    // show up as a hard line on the numerals, so inside the clock the rim and refraction are switched off;
    // the bevel below is drawn along the real digit outline instead.
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f, blurStrength = style.blurStrength)) {
        Spacer(
            modifier
                .onGloballyPositioned { winPos.value = it.positionInWindow() + windowOrigin }
                .drawWithCache {
                    // Dibaca di fase gambar, jadi geser notifikasi tidak menyusun ulang layar.
                    val q = if (variableClock && stretch) squashStep.value.coerceIn(0f, 1f) else 0f
                    val minH = minOf(size.height, size.width * SfVar.minHeight(isTallClockFont(fontRes)) / SfVar.BOX_W)
                    val live = if (variableClock && stretch && size.width > 0f && size.height > 0f)
                        SfVar.outline(morphContext, text, weight, size.width, size.height - (size.height - minH) * q, isTallClockFont(fontRes)) else outline
                    val liveBars = barUnits
                    val liveWeight = weight
                    val bounds = live.second
                    if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                        return@drawWithCache onDrawWithContent { drawContent() }
                    }
                    val scaleX: Float
                    val scaleY: Float
                    if (stretch && !variableClock) {
                        scaleX = size.width / bounds.width()
                        scaleY = size.height / bounds.height()
                    } else {
                        val uniform = min(size.width / bounds.width(), size.height / bounds.height())
                        scaleX = uniform
                        scaleY = uniform
                    }
                    val dx = if (stretch && !variableClock) -bounds.left * scaleX else (size.width - bounds.width() * scaleX) / 2f - bounds.left * scaleX
                    val dy = -bounds.top * scaleY
                    if ((lite || solidOn || q > 0.001f) && !aod) {
                        val litePath = Path(live.first).apply { transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) }) }.asComposePath()
                        val liteInk = (custom ?: Color.White).copy(alpha = if (silver) 0.90f else kacaAlpha(custom != null) + 0.08f)
                        if (solidOn) {
                            // Warna solid tidak butuh relief sama sekali, jadi tidak ada bitmap yang dibuat tiap frame.
                            val brush = if (solid == Hoisly3Layout.SILVER) Brush.verticalGradient(
                                0f to SilverTop, 0.5f to SilverMid, 1f to SilverBottom, startY = 0f, endY = size.height,
                            ) else androidx.compose.ui.graphics.SolidColor(solid)
                            return@drawWithCache onDrawWithContent { drawPath(litePath, brush) }
                        }
                        return@drawWithCache onDrawWithContent { drawPath(litePath, liteInk) }
                    }
                    val pad = 18.dp.toPx().toInt()
                    val w = size.width.toInt().coerceAtLeast(1)
                    val h = size.height.toInt().coerceAtLeast(1)
                    val bevelWidth = 2.2.dp.toPx()
                    // The glyph path and the relief bitmap do not depend on the colour, so dragging a colour slider
                    // (which redraws this every frame) only repaints the cheap fill below and never rebuilds them.
                    val key = ReliefKey(live.first, w, h, scaleX, scaleY, dx, dy, liquid, b, aod || solidOn, prismalOn, klck, newClock, strokeFix, glassV2, custom == null, useHoisly)
                    if (cache.key != key) {
                        val glyphScaled = Path(live.first).apply {
                            transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                        }
                        val glyph = if (strokeFix) keepBarThickness(glyphScaled, liveBars, scaleX, scaleY, liveWeight) else glyphScaled
                        cache.clip = glyph.asComposePath()
                        // Everything outside the digits: a big rectangle with the digits cut out (even-odd fill).
                        cache.inverse = androidx.compose.ui.graphics.Path().apply {
                            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                            addRect(androidx.compose.ui.geometry.Rect(-pad.toFloat(), -pad.toFloat(), size.width + pad, size.height + pad))
                            addPath(cache.clip!!)
                        }
                        cache.relief = (when {
                            glassV2 -> klckEdgeOverlay(glyph, w, h, pad, 1.4.dp.toPx())
                            klck && !aod && !solidOn && newClock -> {
                                // The relief (rim, shadow, glints) is sized in the new glyphs' design units (digit height 637).
                                // The font digits are shorter (~450), so rescale to keep the glass look exactly the same.
                                val unit = if (ownGlyphs) 1f else bounds.height() / CLOCK_DESIGN_HEIGHT
                                ClockGlassRelief.render(glyph, w, h, pad, (scaleX + scaleY) / 2f * unit, tinted = custom == null)
                            }
                            klck && !aod && !solidOn -> klckEdgeOverlay(glyph, w, h, pad, 1.4.dp.toPx())
                            else -> bevelOverlay(glyph, w, h, pad, bevelWidth, liquid, b)
                        }).asImageBitmap()
                        cache.height = if (glassV2) buildGlassHeight(glyph, w, h, if (useHoisly) HoislyGlyphGlass.BEVEL_DP.dp.toPx() / w else LiquidClock.BEVEL_FRAC) else null
                        cache.glyph = null
                        cache.v2Key = null
                        cache.effect = if (prismalOn && !glassV2) {
                            runCatching {
                                prismalGlyphEffect(
                                    lensMask(glyph, w, h, 6.dp.toPx()),
                                    amount = (if (klck) 18 else 11).dp.toPx(), dispersion = 0.14f, saturation = if (klck) 1.15f else 1.45f,
                                )
                            }.getOrNull()
                        } else null
                        cache.key = key
                    }
                    if (glassV2) {
                        val hm = cache.height
                        if (hm != null) {
                            if (useHoisly && cache.glyph == null) {
                                cache.glyph = runCatching { HoislyGlyphGlass(hm) }
                                    .onFailure { android.util.Log.e("HoislyGlyphGlass", "digit glass shader failed", it) }.getOrNull()
                            }
                            val refrPx = if (ClockGlassParams.refraction) LiquidClock.REFRACTION_DP.dp.toPx() else 0f
                            // A picked colour reaches the glass ONLY through this veil, so with the default Transparansi (0.40) it was washed out by
                            // the wallpaper and looked unchanged. With a colour picked the veil gets a floor, so the colour is clearly visible.
                            // HOISLY-CLOCK-PICKED-COLOUR: the veil of a picked colour was capped at 0.70, so white (and red at the light end of the slider)
                            // only reached ~70 % of itself over the dark glass body and looked silver. Light colours now reach 100 %.
                            val veilA = kacaAlpha(custom != null)
                            val gain = LiquidClock.edgeGainFor(ClockGlassParams.rim)
                            val tintArgb = custom?.toArgb() ?: 0
                            val frostPx = 0f // blur comes only from the global Hoisly glass setting, no second blur on top
                            val liquidKey = listOf(refrPx, veilA, gain, tintArgb, frostPx)
                            if (cache.v2Key != liquidKey || cache.effect == null) {
                                // Warm white veil by default; a colour picked by the user replaces it.
                                val rgb = if (custom != null) floatArrayOf(custom.red, custom.green, custom.blue) else floatArrayOf(1f, 0.96f, 0.94f)
                                cache.effect = runCatching { LiquidClock.effect(hm, refrPx, frostPx, veilA, rgb, gain) }
                                    .onFailure { android.util.Log.e("LiquidClock", "glass shader failed", it) }.getOrNull()
                                cache.v2Key = liquidKey
                            }
                        }
                    }
                    val clip = cache.clip!!
                    val inverse = cache.inverse!!
                    val relief = cache.relief!!
                    val silverBrush = Brush.verticalGradient(
                        0f to SilverTop, 0.5f to SilverMid, 1f to SilverBottom,
                        startY = 0f, endY = size.height,
                    )
                    val silverAlpha = lerp(0.74f, 0.86f, b)
                    val bodyBrush = if (custom != null) Brush.verticalGradient(
                        0f to colorLerp(custom, Color.White, 0.20f).copy(alpha = 0.97f),
                        0.5f to custom.copy(alpha = 0.97f),
                        1f to colorLerp(custom, Color.Black, 0.16f).copy(alpha = 0.97f),
                        startY = 0f, endY = size.height,
                    ) else silverBrush
                    val fbAlpha = kacaAlpha(custom != null)
                    val fbColor = custom ?: Color(1f, 0.96f, 0.94f)
                    onDrawWithContent {
                        // AOD uses a solid white digit fill; the original relief bitmap remains on top,
                        // preserving the clock typeface's crisp raised outline without sampling wallpaper.
                        val effect = cache.effect
                        if (solidOn) {
                            // Hoisly 3: solid digit fill (silver gradient or the picked colour). Nothing else is drawn (no relief bitmap).
                            // Default Hoisly 3 colour = the polished Hoisly silver; a colour picked in the editor is drawn flat.
                            if (solid == Hoisly3Layout.SILVER) drawPath(clip, silverBrush) else drawPath(clip, solid)
                            return@onDrawWithContent
                        }
                        if (aod) {
                            drawPath(clip, Color.White)
                        } else if (klck) {
                            // Clear HD glass: nothing is blurred or resampled. The wallpaper behind stays at full
                            // resolution; the digits are a thin see-through fill on an anti-aliased path (no clipPath,
                            // which would leave jagged edges) plus the edge reflections from the relief bitmap.
                            val strength = lerp(0.85f, 1.15f, b)
                            // Clear glass: the wallpaper shows through, the edges carry the shape.
                            val top = if (silver) 0.20f else 0.12f
                            val mid = if (silver) 0.09f else 0.05f
                            val low = if (silver) 0.14f else 0.08f
                            val ink = custom ?: Color.White
                            val glyphGlass = cache.glyph
                            val src = glassSource
                            if (useHoisly && glyphGlass != null && src != null) {
                                // Hoisly Liquid glass on the digits: global blur, Hoisly tone, rim and refraction.
                                aaClip(clip) {
                                    val k = src.downscale.toFloat()
                                    val pos = winPos.value
                                    val lum = src.luminance?.mean(pos.x / k, pos.y / k, (pos.x + size.width) / k, (pos.y + size.height) / k) ?: 0.5f
                                    if (custom != null) {
                                        com.hoisly.launcher.ui.glass.fixedTone(custom.red, custom.green, custom.blue, kacaAlpha(true), lum, glyphTone)
                                    } else {
                                        com.hoisly.launcher.ui.glass.glassTone(lum, globalStyle.tintAlpha, glyphTone)
                                        // Kaca: a faint white veil only, so the wallpaper stays visible through the digits.
                                        glyphTone.red = 1f; glyphTone.green = 1f; glyphTone.blue = 1f
                                        glyphTone.alpha = 0.25f + 0.75f * kacaAlpha(false) // putih susu seperti kaca iOS; slider tetap berpengaruh
                                    }
                                    val gp = glyphParams
                                    gp.blur = globalStyle.blurStrength
                                    gp.origin = pos
                                    gp.refractionPx = if (ClockGlassParams.refraction)
                                        minOf(hmBevel(cache) * com.hoisly.launcher.ui.theme.LiquidGlassTokens.MaxRefraction * globalStyle.refraction.coerceIn(0f, 1f), hmBevel(cache) * 1.5f)
                                    else 0f
                                    gp.tintR = glyphTone.red; gp.tintG = glyphTone.green; gp.tintB = glyphTone.blue; gp.tintA = glyphTone.alpha
                                    // HOISLY-CLOCK-BRIGHT-REFLECTION: the same edge reflection, ~2.6x brighter and not forced off by the "edge" glass switch,
                                    // so it stays clear on the digits (it was a faint hairline).
                                    gp.rimStrength = (com.hoisly.launcher.ui.theme.LiquidGlassTokens.HighlightStrength * glyphTone.highlight *
                                        LiquidClock.edgeGainFor(ClockGlassParams.rim) * 1.4f).coerceAtMost(1.6f)
                                    gp.lightAngle = glassLight.angle
                                    gp.ios = true
                                    if (gp.ios) {
                                        val frost = 1f - ClockGlassParams.clarity.coerceIn(0f, 1f)
                                        gp.blur = frost
                                        if (custom == null) gp.tintA = 0.02f + 0.50f * frost
                                        gp.rimStrength = 0.8f
                                    }
                                    glyphGlass.draw(this, src, gp)
                                }
                            } else
                            // Lens: the unblurred wallpaper, bent along the inside of every digit.
                            if (prismalOn && effect != null) aaClip(clip) {
                                glassLayer.renderEffect = effect.asComposeRenderEffect()
                                glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(glassLayer)
                            } else aaClip(clip) {
                                this@onDrawWithContent.drawContent()
                                // Shader unavailable / failed: still show the veil and the picked colour, so the colour never silently does nothing.
                                if (glassV2 || kaca) drawRect(fbColor, alpha = fbAlpha)
                            }
                            if (!newClock) drawPath(
                                clip,
                                Brush.verticalGradient(
                                    0f to ink.copy(alpha = (top * strength).coerceAtMost(1f)),
                                    0.55f to ink.copy(alpha = (mid * strength).coerceAtMost(1f)),
                                    1f to ink.copy(alpha = (low * strength).coerceAtMost(1f)),
                                    startY = 0f, endY = size.height,
                                ),
                            )
                        } else if (prismalOn && effect != null) {
                            // Prismal liquid glass: the sharp wallpaper seen through the digits is bent at the edges by the
                            // AGSL lens (arc-lift refraction + slight dispersion) and given Prismal's vibrancy; a faint veil
                            // and the picked colour (if any) sit on top. The raised bevel/specular below is unchanged.
                            aaClip(clip) {
                                glassLayer.renderEffect = effect.asComposeRenderEffect()
                                glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(glassLayer)
                                drawRect(Color.White, alpha = lerp(0.07f, 0.16f, b))
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        } else {
                            aaClip(clip) {
                                this@onDrawWithContent.drawContent()
                                // Silver: almost opaque polished silver. Glass: only a faint white veil, the wallpaper shows through.
                                if (silverLook) drawRect(silverBrush, alpha = silverAlpha) else drawRect(Color.White, alpha = 0.10f)
                                // ... and a picked colour on top of it: it dominates, the silver only shows through faintly.
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        }
                        // A picked colour is the BODY of the digits (solid, bright), the relief (rim, glints, shadow) sits on top of it.
                        // Before it was a 50 % overlay on the translucent silver, so every colour ended up looking silver.
                        if (klck && !aod && !glassV2 && !kaca && custom != null) drawPath(clip, bodyBrush)
                        if (glassV2) {
                            // Liquid glass: veil, tint, bevel light and the Tepi gain are all inside the AGSL pass (LiquidGlassClock.kt).
                        } else drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
                        // New clock: a picked colour tints the silver glass (cheap overlay, so the colour slider never rebuilds the relief).
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them. Only a thin
                // silver tint here (the colour is painted above, so it never depends on the glass renderer).
                .then(
                    // The KLCK clock now blurs the backdrop seen through the digits (frosted glass), like the other glass.
                    if (aod || solidOn || lite) Modifier
                    else Modifier.glass(RoundedCornerShape(1.dp), tint = if (klck) Color.White.copy(alpha = 0.05f) else if (prismalOn) Color.White.copy(alpha = 0.06f) else if (silver) SilverMid.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.24f)),
                ),
        )
    }
}

/** Membulatkan halus sudut ujung angka (dikikis [r] lalu dikembangkan lagi dengan sambungan bulat). */
internal fun softenCorners(path: Path, r: Float): Path {
    val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = r * 2f
        strokeJoin = Paint.Join.ROUND
    }
    val ring = Path()
    stroker.getFillPath(path, ring)
    val core = Path()
    if (!core.op(path, ring, Path.Op.DIFFERENCE) || core.isEmpty) return path
    val grow = Path()
    stroker.getFillPath(core, grow)
    val out = Path()
    return if (out.op(core, grow, Path.Op.UNION)) out else path
}

/**
 * Clips [block] to the digits with an ANTI-ALIASED edge. Canvas.clipPath is hard (1-bit), which is what made the diagonal and
 * curved parts (the flag of the "1") stair-stepped. The glass is drawn into a layer, then EVERYTHING OUTSIDE the digits is erased
 * with [outside] (the digits' path inverted, blend Clear). Edge pixels lose only their uncovered share, so they keep smooth
 * sub-pixel coverage. No outline is added and nothing outside the digits stays visible.
 */
private inline fun DrawScope.aaClip(glyph: androidx.compose.ui.graphics.Path, crossinline block: DrawScope.() -> Unit) {
    // v134c: the digits of the variable font are drawn from OVERLAPPING contours (nonzero winding = fine). The old version erased "everything
    // outside" with an EVEN-ODD path, so every overlap (winding 2) counted as outside and was erased: notches, slits and holes in many digits.
    // Now the glass is drawn into a layer and multiplied (DstIn) by a second layer holding the digits filled with the NONZERO rule.
    val scope = this
    drawIntoCanvas { canvas ->
        val r = androidx.compose.ui.geometry.Rect(0f, 0f, scope.size.width, scope.size.height)
        canvas.saveLayer(r, androidx.compose.ui.graphics.Paint())
        scope.block()
        canvas.saveLayer(r, androidx.compose.ui.graphics.Paint().apply { blendMode = BlendMode.DstIn })
        scope.drawPath(glyph, Color.White)
        canvas.restore()
        canvas.restore()
    }
}

/**
 * Edge reflections of the HD clock: a thin crisp line round every digit so the shape stays sharp, a brighter
 * catch of light top-left and bottom-right only (never the whole outline) and a faint glow just inside.
 */
private fun klckEdgeOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    fun argb(a: Float) = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255)
    fun diagonal(a: Float, b: Float, m: Float, d: Float, e: Float) = LinearGradient(
        0f, 0f, w.toFloat(), h.toFloat(),
        intArrayOf(argb(a), argb(b), argb(m), argb(d), argb(e)), floatArrayOf(0f, 0.3f, 0.52f, 0.74f, 1f),
        Shader.TileMode.CLAMP,
    )
    // Soft inner rim. Masked with an anti-aliased fill: clipPath would leave jagged edges.
    c.saveLayer(null, null)
    p.strokeWidth = bw * 6f
    p.maskFilter = BlurMaskFilter(bw * 1.4f, BlurMaskFilter.Blur.NORMAL)
    p.shader = diagonal(0.55f, 0.18f, 0.06f, 0.14f, 0.42f)
    c.drawPath(glyph, p)
    val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) }
    val inside = Path().apply { addPath(glyph) }
    c.saveLayer(null, mask)
    c.drawPath(inside, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    c.restore()
    c.restore()
    p.maskFilter = null
    // dark hairline just outside, so the edge stays firm on bright wallpaper
    p.shader = null
    p.strokeWidth = bw * 1.6f
    p.color = android.graphics.Color.argb(60, 0, 0, 0)
    c.drawPath(glyph, p)
    // thin definition line
    p.shader = null
    p.strokeWidth = bw * 0.8f
    p.color = argb(0.75f)
    c.drawPath(glyph, p)
    // light caught on the edge
    p.strokeWidth = bw
    p.color = argb(1f)
    p.shader = diagonal(1f, 0.55f, 0.06f, 0.30f, 0.85f)
    c.drawPath(glyph, p)
    return bmp
}

private val SilverTop = Color(0xFFF3F4F6)
private val SilverMid = Color(0xFFCDCFD4)
private val SilverBottom = Color(0xFF9EA1A8)

/** How strongly a picked colour covers the silver body (the rest of the silver stays faintly visible). */
private const val CUSTOM_INK_ALPHA = 0.68f

private data class ReliefKey(
    val outline: Path, val w: Int, val h: Int, val sx: Float, val sy: Float, val dx: Float, val dy: Float,
    val liquid: Boolean, val b: Float, val aod: Boolean, val prismal: Boolean = false, val klck: Boolean = false,
    val newClock: Boolean = false, val strokeFix: Boolean = false, val glassV2: Boolean = false, val tinted: Boolean = true, val hoisly: Boolean = false,
)

private fun hmBevel(cache: ClockReliefCache): Float = cache.height?.bevel ?: 0f

private class ClockReliefCache {
    var key: ReliefKey? = null
    var clip: androidx.compose.ui.graphics.Path? = null
    var inverse: androidx.compose.ui.graphics.Path? = null
    var relief: ImageBitmap? = null
    var effect: android.graphics.RenderEffect? = null
    var blur: android.graphics.RenderEffect? = null
    var height: GlassHeight? = null
    var v2Key: Any? = null
    var glyph: HoislyGlyphGlass? = null
}

/** Soft white copy of the digits: ~0.5 on the outline, 1 deep inside. The lens shader reads its gradient as the edge normal. */
private fun lensMask(glyph: Path, w: Int, h: Int, blur: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blur.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
    }
    Canvas(bmp).drawPath(glyph, p)
    return bmp
}

/** Prismal's rect_refraction_dispersion recipe, re-targeted from a rounded-rect SDF to the digit outline. */
private const val PRISMAL_GLYPH_AGSL = """
uniform shader content;
uniform shader mask;
uniform float amount;
uniform float dispersion;

half4 main(float2 coord) {
    float m = mask.eval(coord).a;
    float e = 1.5;
    float gx = mask.eval(coord + float2(e, 0.0)).a - mask.eval(coord - float2(e, 0.0)).a;
    float gy = mask.eval(coord + float2(0.0, e)).a - mask.eval(coord - float2(0.0, e)).a;
    float2 g = float2(gx, gy);
    float glen = length(g);
    if (glen < 0.0005) { return content.eval(coord); }
    float2 outward = -g / glen;
    float x = clamp(1.0 - smoothstep(0.50, 0.98, m), 0.0, 1.0);
    float d = amount * (1.0 - sqrt(max(1.0 - x * x, 0.0)));
    float2 base = d * outward;
    half4 r = content.eval(coord + base * (1.0 + dispersion));
    half4 gc = content.eval(coord + base);
    half4 b = content.eval(coord + base * (1.0 - dispersion));
    return half4(r.r, gc.g, b.b, gc.a);
}
"""

@androidx.annotation.RequiresApi(33)
private fun prismalGlyphEffect(mask: Bitmap, amount: Float, dispersion: Float, saturation: Float): android.graphics.RenderEffect {
    val shader = RuntimeShader(PRISMAL_GLYPH_AGSL)
    shader.setInputShader("mask", BitmapShader(mask, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
    shader.setFloatUniform("amount", amount)
    shader.setFloatUniform("dispersion", dispersion)
    val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    val vibrancy = android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }),
    )
    return android.graphics.RenderEffect.createChainEffect(vibrancy, lens)
}

@Composable
internal fun rememberClockTypeface(fontRes: Int): android.graphics.Typeface {
    val context = LocalContext.current
    return remember(fontRes) {
        (if (fontRes < 0) CustomClockFont.typeface(context) else runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull())
            ?: android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
    }
}

/**
 * Outline of [text] in [typeface] at 1000 px, with its ink bounds. [weight] only changes the thickness of the strokes:
 * above 0 the outline is grown by a stroked copy of itself (union), below 0 it is eroded (difference), so the SAME
 * font is used and nothing but the boldness changes.
 */
internal fun clockOutline(typeface: android.graphics.Typeface, text: String, weight: Float, newClock: Boolean = false, variation: String? = null, boxW: Float = 0f, boxH: Float = 0f): Pair<Path, RectF> {
    if (newClock) return ClockGlassRelief.outline(text, weight)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 1000f
        if (variation != null) fontVariationSettings = variation
    }
    val path = Path()
    paint.getTextPath(text, 0, text.length, 0f, 0f, path)
    val w = weight.coerceIn(-1f, 1f)
    if (kotlin.math.abs(w) > 0.01f) {
        val half = if (w > 0f) w * CLOCK_BOLD_HALF_STROKE else -w * CLOCK_THIN_HALF_STROKE
        val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = half * 2f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val ring = Path()
        stroker.getFillPath(path, ring)
        path.op(ring, if (w > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
    }
    val bounds = RectF()
    @Suppress("DEPRECATION")
    path.computeBounds(bounds, true)
    return path to bounds
}

/**
 * false = the default lock clock keeps the old digits from the font file (hoisly_lock_clock.otf) but still gets the new silver glass look.
 * true = the new own glyph paths (ClockGlyph).
 */
private const val CLOCK_OWN_GLYPHS = false

/** Digit height of the new own glyphs in design units (ClockGlyph.DIGIT_HEIGHT). */
private const val CLOCK_DESIGN_HEIGHT = 637f

/** Half stroke (px at 1000 px text size) added / removed at full weight. The digit stems are about 22 px thick. */
private const val CLOCK_BOLD_HALF_STROKE = 13f
private const val CLOCK_THIN_HALF_STROKE = 8f

// ---------------------------------------------------------------------------------------------------------------
// v132 — SF Pro VARIABLE clock, ported 1:1 from jam-tarik-sfpro.html.
// Box width stays W; pulling the box taller (h: 130 -> 480 in the html) makes the digits taller AND
//   wght = round(760 - 480 * t^0.8)   with t = (h - 130) / (480 - 130)     (thinner while pulled, so stems stay even)
//   wdth = the widest value in 30..150 whose ink still fits the box width (binary search); if even that is too wide the ink is squeezed.
// Here h is taken as 130 * (box aspect / default-instance aspect), so the default 1 x 1 box = t 0.
// ---------------------------------------------------------------------------------------------------------------
internal const val VF_WGHT_DEFAULT = 604
internal const val VF_WDTH_DEFAULT = 100f
private const val VF_H0 = 130f
private const val VF_H1 = 480f
private const val VF_FIT = 520f / 528f // html: W - 8 of W 528

// v105: the default lock clock is drawn from the vector digits in SfVar (sharp edges, shortest size fitted to the iOS reference).
internal fun isTallClockFont(fontRes: Int): Boolean = fontRes == R.font.hoisly_lock_tall

internal fun isVariableClockFont(fontRes: Int): Boolean = fontRes == R.font.hoisly_lock_clock || isTallClockFont(fontRes)

/**
 * v136: text used for everything that must NOT change while the time changes: the clock box, the pull limit and the wght curve.
 * Every digit becomes "0" (the widest digit), so "11:11" and "08:08" give the same box height, the same limit and the same wght at a given
 * pull. Before, the limit came from the digits of the current minute, so the clock jumped taller / shorter every time the time changed.
 */
internal fun stableClockText(text: String): String = buildString(text.length) { for (c in text) append(if (c.isDigit()) '0' else c) }

internal fun varSettings(wght: Int, wdth: Float): String =
    String.format(Locale.US, "'wght' %d, 'wdth' %.1f", wght, wdth)

private fun varInk(p: Paint, text: String, wght: Int, wdth: Float): android.graphics.Rect {
    p.fontVariationSettings = varSettings(wght, wdth)
    val r = android.graphics.Rect()
    p.getTextBounds(text, 0, text.length, r)
    return r
}

/** Height / width of the ink of [text] in the default instance (wght 760, wdth 100): the "1 x 1" box shape. */
internal fun variableRefAspect(typeface: android.graphics.Typeface, text: String): Float = SfClock.DEFAULT_RATIO

/** The tallest box (boxH / boxW) that still fits without squeezing: the pull stops there. */
internal fun variableMaxRatio(typeface: android.graphics.Typeface, text: String, a0: Float): Float = SfClock.MAX_RATIO

@Composable
fun rememberVariableMaxRatio(text: String, fontRes: Int): Float {
    val typeface = rememberClockTypeface(fontRes)
    return remember(text, typeface, fontRes) {
        if (!isVariableClockFont(fontRes)) Float.MAX_VALUE
        else variableMaxRatio(typeface, text, variableRefAspect(typeface, text))
    }
}

/** Remembers the last outline built for a box size, so a colour slider or a redraw never rebuilds it. */
internal class VarOutlineCache {
    private var key: List<Any>? = null
    private var value: Pair<Path, RectF>? = null
    fun get(typeface: android.graphics.Typeface, text: String, weight: Float, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val k = listOf(text, weight, Math.round(boxW), Math.round(boxH))
        val v = value
        if (k == key && v != null) return v
        val out = sfOutline(text, weight, boxH / boxW)
        key = k; value = out
        return out
    }
}

/** [SfClock] outline; the thickness slider picks thinner / bolder masters. */
private fun sfOutline(text: String, weight: Float, ratio: Float): Pair<Path, RectF> = SfClock.outline(text, ratio, weight)

/** Fonts whose strokes keep the same thickness when the clock is stretched (the two condensed "tall" fonts). */
internal fun isUniformStrokeFont(fontRes: Int): Boolean =
    fontRes == R.font.lock_antonio || fontRes == R.font.lock_bebas ||
    // SF UI Display Bold / iOS SF Bold: static fonts without a height axis, so bars are kept at the font's own thickness when stretched.
    fontRes == R.font.lock_sf_ui || fontRes == R.font.ios_sf_bold

/** Thickness of the horizontal strokes (px at 1000 px text size) of [typeface], measured on its hyphen. */
internal fun barThickness(typeface: android.graphics.Typeface): Float {
    val paint = Paint().apply { this.typeface = typeface; textSize = 1000f }
    val r = android.graphics.Rect()
    paint.getTextBounds("-", 0, 1, r)
    return r.height().toFloat().coerceIn(40f, 260f)
}

/**
 * The digits were scaled by ([scaleX], [scaleY]) px per font unit. Scaling taller than wide makes the horizontal strokes
 * (bars of 2, 5, 7, the arcs of 0 and 8) thicker than the vertical stems, which is what makes a stretched font look "molor".
 * This takes that extra thickness away again, only in the vertical direction: the outline is eroded by a vertical segment
 * (intersection of two copies shifted up and down), or grown by it (union) when the clock is squashed. Stems stay as they
 * are, bars end up as thick as they are at the font's own proportions, and the result is scaled back to the same box.
 */
internal fun keepBarThickness(scaled: Path, thickness: Float, scaleX: Float, scaleY: Float, weight: Float): Path {
    val w = weight.coerceIn(-1f, 1f)
    val bars = (thickness + if (w >= 0f) w * 2f * CLOCK_BOLD_HALF_STROKE else w * 2f * CLOCK_THIN_HALF_STROKE).coerceAtLeast(20f)
    val delta = bars * (scaleY - scaleX)
    if (kotlin.math.abs(delta) < 1f) return scaled
    val e = kotlin.math.abs(delta) / 2f
    return runCatching {
        val before = RectF()
        @Suppress("DEPRECATION")
        scaled.computeBounds(before, true)
        val out = Path(scaled).apply { offset(0f, -e) }
        val other = Path(scaled).apply { offset(0f, e) }
        if (!out.op(other, if (delta > 0f) Path.Op.INTERSECT else Path.Op.UNION)) return@runCatching scaled
        val after = RectF()
        @Suppress("DEPRECATION")
        out.computeBounds(after, true)
        if (after.width() <= 1f || after.height() <= 1f) return@runCatching scaled
        out.transform(Matrix().apply { setRectToRect(after, before, Matrix.ScaleToFit.FILL) })
        out
    }.getOrDefault(scaled)
}

/** Width and height (px at 1000 px text size) of the ink of [text]; the lock screen sizes the clock box from it. */
@Composable
fun rememberClockInk(text: String, fontRes: Int, weight: Float): Pair<Float, Float> {
    val typeface = rememberClockTypeface(fontRes)
    val ownGlyphs = fontRes == R.font.hoisly_lock_clock && CLOCK_OWN_GLYPHS
    val morphContext = LocalContext.current
    val variation = if (isVariableClockFont(fontRes)) varSettings(VF_WGHT_DEFAULT, VF_WDTH_DEFAULT) else null
    return remember(text, typeface, weight, ownGlyphs, variation) {
        if (variation != null) SfVar.smallInk(isTallClockFont(fontRes)) else clockOutline(typeface, text, weight, ownGlyphs, variation).second.let { it.width() to it.height() }
    }
}

/**
 * The relief of the digits as one transparent bitmap ([pad] px larger than the box on every side, so the
 * cast shadow is not cut). It is deliberately CRISP, like the clock of the iOS lock screen: a tight shadow and
 * a dark hairline just outside the digits, then — clipped to the digits — a top-lit sheen, a thin sharp bevel
 * (light on the top-left inner edge, shade on the bottom-right) and a clean specular rim. Nothing is blurred
 * more than a pixel or two, so the numerals read as hard-edged glass and not as soft "bubble" lettering.
 * Drawn with android.graphics so the blur filters run once instead of every frame.
 */
private fun bevelOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float, liquid: Boolean, b: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun argb(a: Float, v: Int = 255) = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), v, v, v)
    val bevel = if (liquid) bw else bw * 1.1f
    val depth = lerp(0.85f, 1f, b)

    // 1) Tight cast shadow around the digits only (clipped OUT of the glyph, so the glass is not darkened).
    c.save()
    c.clipOutPath(glyph)
    p.style = Paint.Style.FILL
    p.maskFilter = BlurMaskFilter(bevel * 0.55f, BlurMaskFilter.Blur.NORMAL)
    p.color = argb(if (liquid) 0.20f else 0.24f, 0)
    c.translate(bevel * 0.10f, bevel * 0.35f)
    c.drawPath(glyph, p)
    c.restore()
    p.maskFilter = null

    c.save()
    c.clipPath(glyph)
    // 2) Top-lit sheen over the whole digit, so it has a body of its own on any wallpaper.
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), argb((if (liquid) 0.10f else 0.12f) * depth), argb(0.0f), Shader.TileMode.CLAMP)
    c.drawPath(glyph, p)
    p.shader = null
    // 3) Bevel: the part of the digit that its copy shifted down-right does not cover is the lit top-left
    //    edge; shifted up-left, the shaded bottom-right edge. Only a pixel of blur, so the edge stays sharp.
    val d = bevel * 0.9f
    val lit = Path().apply { op(glyph, Path(glyph).apply { offset(d, d) }, Path.Op.DIFFERENCE) }
    val shade = Path().apply { op(glyph, Path(glyph).apply { offset(-d, -d) }, Path.Op.DIFFERENCE) }
    p.maskFilter = BlurMaskFilter(bevel * 0.18f, BlurMaskFilter.Blur.NORMAL)
    p.color = argb(0.95f * depth)
    c.drawPath(lit, p)
    p.color = argb(if (liquid) 0.38f else 0.42f, 0)
    c.drawPath(shade, p)
    p.maskFilter = null
    c.restore()
    return bmp
}


/** Derive a wallpaper-aware clock ink: use a harmonious hue from the wallpaper and
 * choose a dark/light luminance opposite to the sampled background for legibility. */
fun adaptiveLockClockTint(wallpaper: ImageBitmap?): Color {
    if (wallpaper == null || wallpaper.width <= 0 || wallpaper.height <= 0) return Color.White
    return runCatching {
        val pixels = wallpaper.toPixelMap()
        var red = 0.0; var green = 0.0; var blue = 0.0; var count = 0
        val stepX = (wallpaper.width / 24).coerceAtLeast(1)
        val stepY = (wallpaper.height / 32).coerceAtLeast(1)
        for (y in stepY until wallpaper.height step stepY) {
            for (x in stepX until wallpaper.width step stepX) {
                val c = pixels[x, y]
                red += c.red; green += c.green; blue += c.blue; count++
            }
        }
        val r = (red / count).toFloat(); val g = (green / count).toFloat(); val b = (blue / count).toFloat()
        val luminance = .2126f * r + .7152f * g + .0722f * b
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt(), hsv)
        hsv[1] = hsv[1].coerceIn(.28f, .58f)
        hsv[2] = if (luminance > .52f) .24f else .94f
        Color(android.graphics.Color.HSVToColor(hsv))
    }.getOrDefault(Color.White)
}

fun lockClockTint(id: String): Color = when (id) {
    "black" -> Color(0xFF08090B)
    "ice" -> Color(0xFFFFD85F)
    "mint" -> Color(0xFFE86FB7)
    "blue" -> Color(0xFF9FCBFF)
    "violet" -> Color(0xFFE991B9)
    "amber" -> Color(0xFFF4B9A5)
    "pink" -> Color(0xFFFFA8C8)
    "rose" -> Color(0xFFE98AC5)
    "rainbow" -> Color(0xFFB5A4FF)
    else -> Color.White
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/** "Senin, 2 Nov" above the clock, SF Pro Rounded, white at 74 % like the preset. */
@Composable
fun LockDate(
    text: String,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.ios_bold_tann,
    lockColor: Boolean = true,
    /** Which stored colour the edit mode of the lock screen changes (Hoisly 3 has its own). */
    colorId: String = com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID,
    defaultColor: Color = Color.White.copy(alpha = 0.74f),
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = 20.sp,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember(ctx) { LockWidgetLook.init(ctx) }
    val selectedFont = remember(fontRes, fontWeight) { FontFamily(Font(fontRes, fontWeight ?: androidx.compose.ui.text.font.FontWeight.Normal)) }
    // The colour picked in the lock-screen edit mode (shared by the lock screen and the Notification Center).
    val picked = if (lockColor) com.hoisly.launcher.ui.widgets.lockInk(colorId) else null
    // HOISLY-DATE-TIGHT: the row has a FIXED height taken from the font size. An emoji / sticker falls back to another font with a
    // taller line box, which used to push the whole clock down. Now the line is trimmed and centred in the fixed row, so the
    // gap between date and clock is the same with or without stickers.
    val rowHeight = with(androidx.compose.ui.platform.LocalDensity.current) { (fontSize.toDp().value * 1.25f).dp }
    androidx.compose.foundation.layout.Box(modifier.height(rowHeight), contentAlignment = androidx.compose.ui.Alignment.Center) {
        androidx.compose.material3.Text(
            text,
            modifier = Modifier.wrapContentHeight(align = androidx.compose.ui.Alignment.CenterVertically, unbounded = true),
            // Warna pilihan sendiri tidak ditimpa setelan "Warna teks Hoisly".
            color = picked ?: defaultColor.let {
                if (com.hoisly.launcher.ui.icon.LockInk.dark && it.red > 0.85f && it.green > 0.85f && it.blue > 0.85f)
                    Color.Black.copy(alpha = it.alpha) else it
            },
            style = TextStyle(
                fontFamily = selectedFont, fontSize = fontSize, fontWeight = fontWeight, textAlign = TextAlign.Center,
                lineHeight = fontSize * 1.2f,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Clear-glass clock (Kaca): signed-distance bevel + refraction + lighting in ONE AGSL pass (API 33+).
// Own implementation of a common technique: the digit outline becomes a height map (0 outside, 0.5 on the outline,
// 1 deep inside); its slope is the inward direction, the bevel normal comes from a circular profile, the wallpaper
// seen through the digit is pulled from further inside near the rim (refraction) and lit from the top-left.
// ---------------------------------------------------------------------------------------------

/** Batas slider lebar: di 68 px kotak jam sudah selebar layar. */
internal const val MAX_WIDEN_PX = 100f

/** Settings of the Kaca clock (editor sliders "Transparansi" and "Tepi", switch "Refraksi"). Persisted, shared by every clock. */
internal object ClockGlassParams {
    private const val FILE = "hoisly_clock_glass_v6"
    /** 1 = fully clear glass, 0 = milky / strongly tinted. */
    var clarity by mutableFloatStateOf(0.75f)
    /** Extra crisp rim line round the digits (0 = none, the look of the reference). */
    var rim by mutableFloatStateOf(0f)
    var refraction by mutableStateOf(true)
    /** Blur khusus jam kaca (0 = jernih .. 1 = buram penuh), terpisah dari slider blur Hoisly. */
    var blur by mutableFloatStateOf(0.35f)
    /** Takaran jam kaca: bening, blur ringan, sedang, kuat. */
    var level by mutableStateOf(ClockGlassLevel.Clear)
    /** Slider jam kaca: 0 = transparan, 1 = blur tebal. */
    var amount by mutableFloatStateOf(0.27f)
    /** Pembiasan tepi 0..1; tepi putih / hitam 0..1 (putih 1 = 2.5x, hitam 1 = 2x Control Center). */
    var bias by mutableFloatStateOf(0.2f)
    var edgeWhite by mutableFloatStateOf(0.8f)
    var edgeBlack by mutableFloatStateOf(0.2f)
    /** Pilihan "Kaca" (bening) atau "Padat". */
    var liquid by mutableStateOf(false)
    /** Jarak antar angka (satuan desain jam), 0 = rapat asli. */
    var gap by mutableFloatStateOf(24f)
    /** Font tinggi: tambahan lebar per sisi, dalam px pada layar selebar 1080. */
    var widen by mutableFloatStateOf(40f)
    /** Terang kaca perak 0..1 (Ringan .. Blur kuat). */
    var bright by mutableFloatStateOf(0.2f)
    private var loaded = false

    /** Baca ulang dari penyimpanan (setelah ganti preset). */
    fun reload(c: Context) { loaded = false; load(c) }

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        val sp = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        clarity = sp.getFloat("clarity", 0.75f)
        blur = sp.getFloat("blur", 0.35f)
        // Pilihan lama "Blur" menjadi Sedang.
        level = ClockGlassLevel.entries.getOrElse(sp.getInt("level", if (sp.getBoolean("clear", true)) 0 else 2)) { ClockGlassLevel.Clear }
        amount = sp.getFloat("amount", level.ordinal / 3f)
        rim = sp.getFloat("rim", 0f)
        refraction = sp.getBoolean("refraction", true)
        bias = sp.getFloat("bias", 0.2f)
        edgeWhite = sp.getFloat("edge_white2", 0.8f)
        edgeBlack = sp.getFloat("edge_black2", 0.2f)
        liquid = sp.getBoolean("liquid", true)
        gap = sp.getFloat("gap", 24f).coerceIn(-14f, 62f)
        // v40: sekali saja, semua pengguna dipindah ke Kaca Transparan.
        if (!sp.getBoolean("v40", false)) {
            liquid = true
            level = ClockGlassLevel.Clear
            sp.edit().putBoolean("v40", true).putBoolean("liquid", true).putBoolean("clear", true).apply()
        }
        // v201: sekali saja, pindah ke tampilan bawaan baru.
        if (!sp.getBoolean("v201", false)) {
            liquid = true
            amount = 0.27f
            bias = 1f
            sp.edit().putBoolean("v201", true).putBoolean("liquid", true).putFloat("amount", amount).putFloat("bias", bias).apply()
        }
        // v203: skala pembiasan berubah (20% sekarang = 100% lama); dipasang sekali.
        if (!sp.getBoolean("v203", false)) {
            bias = 0.2f
            sp.edit().putBoolean("v203", true).putFloat("bias", bias).apply()
        }
        // Takaran kaca jam lock screen / NC diatur slider (bawaan: Transparan, sama dengan widget).
        amount = sp.getFloat("glass_amount", 0f).coerceIn(0f, 1f)
        bias = 0.23f
        edgeWhite = 0f
        edgeBlack = 0.2f
        widen = sp.getFloat("widen_px", 40f).coerceIn(0f, MAX_WIDEN_PX)
        bright = sp.getFloat("bright", 0.2f).coerceIn(0f, 1f)
        // Android 13+: pilihan Kaca / Solid (lock screen & NC). Android 12 ke bawah selalu solid.
        liquid = !sp.getBoolean("clock_solid", false)
    }

    fun save(c: Context) {
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putFloat("clarity", clarity).putFloat("blur", blur).putInt("level", level.ordinal).putFloat("rim", rim).putFloat("amount", amount).putFloat("glass_amount", amount).putFloat("widen_px", widen).putFloat("bright", bright).putBoolean("clock_solid", !liquid).putBoolean("refraction", refraction).putBoolean("liquid", liquid).putFloat("gap", gap)
            .putFloat("bias", bias).putFloat("edge_white2", edgeWhite).putFloat("edge_black2", edgeBlack).apply()
    }
}

/** Height map of the digits as an ALPHA_8 bitmap at [ds] scale with [pad] px of empty border (bitmap px -> box px: (x - pad) / ds). */
internal class GlassHeight(val bitmap: Bitmap, val ds: Float, val pad: Int, val bevel: Float = 0f)

/** Felzenszwalb 1D squared euclidean distance transform of [f] (n values) into [d]. */
private fun edt1d(f: FloatArray, n: Int, d: FloatArray, v: IntArray, z: FloatArray) {
    val big = 1e9f
    fun inter(q: Int, p: Int): Float = ((f[q] + q.toFloat() * q) - (f[p] + p.toFloat() * p)) / (2f * q - 2f * p)
    var k = 0
    v[0] = 0; z[0] = -big; z[1] = big
    for (q in 1 until n) {
        var s = inter(q, v[k])
        while (s <= z[k]) { k--; s = inter(q, v[k]) }
        k++; v[k] = q; z[k] = s; z[k + 1] = big
    }
    k = 0
    for (q in 0 until n) {
        while (z[k + 1] < q) k++
        val dq = (q - v[k]).toFloat()
        d[q] = dq * dq + f[v[k]]
    }
}

/** Builds the height map of [glyph] (box pixel coordinates, [w] x [h]). Bevel width = fixed 0.63 % of the clock width (flat face). */
internal fun buildGlassHeight(glyph: Path, w: Int, h: Int, bevelFrac: Float = 0.0063f, smoothPasses: Int = 5, maxScale: Float = 1f, maskImage: Bitmap? = null): GlassHeight {
    // HOISLY-CLOCK-CRISP-EDGE: the height map used to be 0.5x of the box, so the rim light followed 2-px stairs along curves and
    // diagonals (jagged edge). Full resolution (0.75x for a very large box) makes the steps sub-pixel; no outline is added.
    val ds = minOf(if (w.toLong() * h <= 1_300_000L) 1.0f else 0.75f, maxScale)
    val pad = 3
    val bw = (w * ds).roundToInt().coerceAtLeast(2) + 2 * pad
    val bh = (h * ds).roundToInt().coerceAtLeast(2) + 2 * pad
    val maskBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8)
    Canvas(maskBmp).apply {
        translate(pad.toFloat(), pad.toFloat())
        scale(ds, ds)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        if (maskImage != null) drawBitmap(maskImage, 0f, 0f, fill) else drawPath(glyph, fill)
    }
    val rb = maskBmp.rowBytes
    val raw = ByteBuffer.allocate(rb * bh).also { maskBmp.copyPixelsToBuffer(it) }.array()
    val inf = 1e6f
    val g = FloatArray(bw * bh) { i -> if ((raw[(i / bw) * rb + i % bw].toInt() and 0xFF) >= 128) inf else 0f }
    val n = maxOf(bw, bh)
    val f = FloatArray(n); val d = FloatArray(n); val v = IntArray(n); val z = FloatArray(n + 1)
    for (x in 0 until bw) {
        for (y in 0 until bh) f[y] = g[y * bw + x]
        edt1d(f, bh, d, v, z)
        for (y in 0 until bh) g[y * bw + x] = d[y]
    }
    for (y in 0 until bh) {
        for (x in 0 until bw) f[x] = g[y * bw + x]
        edt1d(f, bw, d, v, z)
        for (x in 0 until bw) g[y * bw + x] = d[x]
    }
    var dmax2 = 0f
    for (i in g.indices) if (g[i] < inf * 0.5f && g[i] > dmax2) dmax2 = g[i]
    // Fixed, narrow bevel (0.63 % of the clock width): the middle of every stroke stays FLAT. A bevel relative to the
    // thickest part (the colon dots) was wider than the thin strokes and left a pointed ridge down their centre.
    val maxDepth = ((kotlin.math.sqrt(dmax2) - 0.5f) / ds).coerceAtLeast(2f)
    val bevel = (w * bevelFrac).coerceIn(2f, maxDepth * 0.9f)
    val hb = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8)
    val hrb = hb.rowBytes
    val out = ByteArray(hrb * bh)
    // Height as floats first, then softened: the raw distance field has creases along the stroke centre line.
    val hf = FloatArray(bw * bh)
    for (i in hf.indices) {
        val d2 = g[i]
        if (d2 > 0f) {
            var dBox = (kotlin.math.sqrt(d2) - 0.5f) / ds
            // First ring inside the mask: the exact sub-pixel edge position from the anti-aliased coverage, not from the pixel grid.
            if (d2 <= 2f) {
                val cov = (raw[(i / bw) * rb + i % bw].toInt() and 0xFF) / 255f
                dBox = ((cov - 0.5f).coerceAtLeast(0f) + (kotlin.math.sqrt(d2) - 1f)) / ds
            }
            hf[i] = 0.5f + 0.5f * min(dBox, bevel) / bevel
        }
    }
    repeat(smoothPasses) { boxBlur1(hf, bw, bh) } // dihaluskan supaya sorot tepi tidak bergerigi
    for (y in 0 until bh) for (x in 0 until bw) {
        out[y * hrb + x] = (hf[y * bw + x] * 255f).roundToInt().coerceIn(0, 255).toByte()
    }
    hb.copyPixelsFromBuffer(ByteBuffer.wrap(out))
    maskBmp.recycle()
    return GlassHeight(hb, ds, pad, bevel)
}

/** One 3x3-style box blur pass (radius 1, separable) on a [w] x [h] float image, in place. */
private fun boxBlur1(a: FloatArray, w: Int, h: Int) {
    val t = FloatArray(a.size)
    for (y in 0 until h) for (x in 0 until w) {
        val l = a[y * w + (x - 1).coerceAtLeast(0)]; val c = a[y * w + x]; val rr = a[y * w + (x + 1).coerceAtMost(w - 1)]
        t[y * w + x] = (l + c + rr) / 3f
    }
    for (y in 0 until h) for (x in 0 until w) {
        val u = t[(y - 1).coerceAtLeast(0) * w + x]; val c = t[y * w + x]; val d = t[(y + 1).coerceAtMost(h - 1) * w + x]
        a[y * w + x] = (u + c + d) / 3f
    }
}

private const val CLOCK_GLASS_AGSL = """
uniform shader content;
uniform shader heightMap;
uniform float refraction;   // max offset at the rim, pixels
uniform float lightGain;
uniform float slopeStep;    // slope sample distance, pixels
uniform float chroma;       // 0..1 share of the offset used for the colour split

// Light from the top-left, slightly in front (screen y grows downward).
const float3 LIGHT = float3(-0.4467, -0.7444, 0.4963);
const float3 HALF_VEC = float3(-0.2582, -0.4303, 0.8650);
const float SHADE = 0.10;      // bevel brighten (lit side) / darken (far side)
const float SPECULAR = 0.35;   // glossy highlight strength
const float SHININESS = 14.0;  // highlight tightness
const float FRESNEL = 0.18;    // rim glow strength

float heightAt(float2 p) { return heightMap.eval(p).a; }

half4 lit(half4 color, float3 n, float edge) {
    float3 rgb = float3(color.rgb);
    float facing = dot(n, LIGHT) - LIGHT.z;
    rgb *= 1.0 + SHADE * lightGain * facing;
    float spec = pow(max(dot(n, HALF_VEC), 0.0), SHININESS) * SPECULAR;
    float fres = edge * edge * edge * FRESNEL;
    rgb += (spec + fres) * lightGain * float(color.a);
    return half4(half3(clamp(rgb, 0.0, 1.0)), color.a);
}

half4 main(float2 coord) {
    float c = heightAt(coord);
    if (c < 0.01) { return content.eval(coord); }
    // 0 deep inside .. 1 on the outline (alpha 0.5 there)
    float edge = clamp(2.0 * (1.0 - c), 0.0, 1.0);
    if (edge <= 0.0) {
        half4 face = content.eval(coord);
        float gloss = pow(HALF_VEC.z, SHININESS) * SPECULAR * lightGain;
        return half4(half3(clamp(float3(face.rgb) + gloss * float(face.a), 0.0, 1.0)), face.a);
    }
    float s = slopeStep;
    float2 slope = float2(
        heightAt(coord + float2(s, 0.0)) - heightAt(coord - float2(s, 0.0)),
        heightAt(coord + float2(0.0, s)) - heightAt(coord - float2(0.0, s)));
    float len = length(slope);
    if (len < 0.0005) { return lit(content.eval(coord), float3(0.0, 0.0, 1.0), edge); }
    float2 inward = slope / len;
    // Circular bevel: the surface tilts outward more and more toward the outline.
    float rise = sqrt(max(0.0, 1.0 - edge * edge));
    float3 normal = normalize(float3(-inward * edge, rise));
    // Refraction: the wallpaper is pulled from further inside near the rim, split slightly per colour channel.
    float bend = (1.0 - rise) * refraction;
    float2 base = coord + inward * bend;
    half4 mid = content.eval(base);
    if (chroma > 0.0) {
        float2 split = inward * bend * chroma;
        mid.r = content.eval(base + split).r;
        mid.b = content.eval(base - split).b;
    }
    return lit(mid, normal, edge);
}
"""

@androidx.annotation.RequiresApi(33)
internal fun clockGlassEffect(hm: GlassHeight, refractionPx: Float): android.graphics.RenderEffect {
    val shader = RuntimeShader(CLOCK_GLASS_AGSL)
    val bs = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    bs.filterMode = BitmapShader.FILTER_MODE_LINEAR
    bs.setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
    shader.setInputShader("heightMap", bs)
    shader.setFloatUniform("refraction", refractionPx)
    shader.setFloatUniform("lightGain", 1f)
    shader.setFloatUniform("slopeStep", 2.5f)
    shader.setFloatUniform("chroma", 0.18f)
    return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
}


/** Opacity of the Kaca digits, from the Transparansi slider (clarity 1 = clearest). A picked colour is a bit denser so it can be seen. */
private fun kacaAlpha(coloured: Boolean): Float {
    val c = ClockGlassParams.clarity.coerceIn(0f, 1f)
    return if (coloured) 0.20f + 0.60f * (1f - c) else 0.04f + 0.50f * (1f - c)
}
