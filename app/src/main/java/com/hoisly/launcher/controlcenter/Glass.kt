package com.hoisly.launcher.controlcenter

import androidx.compose.runtime.collectAsState
import com.hoisly.launcher.ui.shape.IosShape
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.glass.glass as hoislyGlass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.compositeOver

import android.app.NotificationManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/** Colours of the frosted-glass look: translucent white over a dark, blurred backdrop. */
object G {
    val fill = Color(0x38FFFFFF)
    val fillDeep = Color(0x4DFFFFFF)
    val rimTop = Color(0x70FFFFFF)
    val rimBottom = Color(0x12FFFFFF)

    val white = Color(0xF7FFFFFF)
    val blue = Color(0xFF0A84FF)
    val green = Color(0xFF30D158)
    val orange = Color(0xFFFF9F0A)
    val yellow = Color(0xFFFFD60A)
    val purple = Color(0xFF6E5CE6)
    val cyan = Color(0xFF4FC3F7)
    val red = Color(0xFFF0707A)
    val ink = Color(0xFF1C1C1E)
    val dim = Color(0x99FFFFFF)
}

/** Frosted surface: translucent fill with a soft top-lit rim, clipped to [shape]. */
/**
 * Control Center surfaces deliberately use the same Hoisly glass renderer as the launcher,
 * rather than maintaining a second, visually divergent glass implementation.
 */
fun Modifier.glass(
    shape: Shape,
    fill: Color = G.fill,
    profile: com.hoisly.launcher.ui.glass.GlassProfile = com.hoisly.launcher.ui.glass.GlassProfile.Panel,
    press: Boolean = true,
): Modifier = (if (press) this.liquidPress() else this).glassBody(shape, fill, profile).ccEffects(shape)

/** Efek tambahan pilihan pengguna: kabut, timbul, bias warna, dan kilau tepi. */
private fun Modifier.ccEffects(shape: Shape): Modifier = this.composed {
    val p by ControlCenterPreferences.state.collectAsState()
    // Kaca lensa sudah menggambar tepinya sendiri: jangan ditumpuk garis putih kedua.
    val lensDraws = LocalCcLiquidBackdrop.current != null && android.os.Build.VERSION.SDK_INT >= 33
    Modifier.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        fun line(w: Float) = androidx.compose.ui.graphics.drawscope.Stroke(width = w.dp.toPx())
        fun diagonal(a: Color, b: Color) = Brush.linearGradient(0f to a, 0.5f to Color.Transparent, 1f to b)
        val emboss = diagonal(Color.White.copy(alpha = 0.7f * p.lgEmboss), Color.Black.copy(alpha = 0.65f * p.lgEmboss))
        val warm = diagonal(Color(0xFFFF3B6B).copy(alpha = p.lgDispersion), Color.Transparent)
        val cool = diagonal(Color.Transparent, Color(0xFF32D7FF).copy(alpha = p.lgDispersion))
        val clip = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }
        // Kedalaman: bayangan dalam di bawah dan cahaya lembut di atas, berlapis supaya halus.
        val shade = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.10f * p.lgDepth),
            0.45f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.22f * p.lgDepth),
        )
        onDrawWithContent {
            if (p.lgMilk > 0f) drawOutline(outline, Color.White.copy(alpha = 0.3f * p.lgMilk))
            drawContent()
            if (p.lgDepth > 0f) clipPath(clip) {
                for (w in 1..4) drawOutline(outline, shade, style = line(w * 5f))
            }
            if (p.lgEmboss > 0f) drawOutline(outline, emboss, style = line(1.5f + 1.5f * p.lgEmboss))
            if (p.lgDispersion > 0f) {
                drawOutline(outline, warm, style = line(2.5f))
                drawOutline(outline, cool, style = line(2.5f))
            }
        }
    }
}

/** Pantulan putih tegas dan tipis di tepi kiri-atas dan kanan-bawah, di semua mode kaca. */
private fun Modifier.edgeShine(shape: Shape, strength: Float, width: Float): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val brush = Brush.linearGradient(
        0f to Color.White,
        0.22f to Color.White.copy(alpha = 0.9f),
        0.34f to Color.Transparent,
        0.5f to Color.Transparent,
        0.66f to Color.Transparent,
        0.78f to Color.White.copy(alpha = 0.9f),
        1f to Color.White.copy(alpha = 0.85f),
    )
    // Separuh garis terpotong oleh clip kaca, jadi yang terlihat sekitar 1dp.
    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = width.dp.toPx())
    onDrawWithContent {
        drawContent()
        if (strength > 0f && width > 0f) drawOutline(outline, brush, alpha = strength, style = stroke)
    }
}

private fun Modifier.glassBody(
    shape: Shape,
    fill: Color,
    profile: com.hoisly.launcher.ui.glass.GlassProfile,
): Modifier = this.composed {
    // Pure Hoisly glass: the shader (Liquid) or the blurred slice (Frosted) from ui/glass draws the body, the rim and the
    // refraction. Blur follows the global glass-blur setting. Nothing of our own is layered on top.
    // An ACTIVE white tile stays solid white; every other tile uses the default Hoisly tone (no extra veil of our own).
    val active = isActiveWhite(fill)
    // Kaca bias di tepi: dipakai bila gambar latar sudah ada (Android 13+).
    if (LocalCcLiquidBackdrop.current != null) {
        if (active || (fill != Color.Unspecified && fill.alpha > 0.99f)) {
            return@composed Modifier.clip(shape).background(if (active) LgFillActive else fill)
        }
        val body = if (fill == G.fill || fill == G.fillDeep) Color(0xFF17161C).copy(alpha = 0.30f) else fill
        return@composed Modifier.liquidLensGlass(shape, body)
    }
    if (com.hoisly.launcher.ui.glass.LocalGlassStyle.current.mode == com.hoisly.launcher.ui.glass.GlassMode.Liquid &&
        com.hoisly.launcher.ui.glass.LocalGlassSource.current?.sharp != null
    ) {
        // Tile aktif dan warna pekat (Wi-Fi, pesawat) tetap solid seperti iOS.
        if (active || (fill != Color.Unspecified && fill.alpha > 0.99f)) return@composed Modifier.clip(shape).background(fill)
        // clip: ujung kapsul iOS tetap terpotong sesuai bentuknya.
        return@composed Modifier.clip(shape).hoislyGlass(
            shape = shape,
            tint = if (fill == G.fill) Color.White.copy(alpha = 0.08f) else fill,
            stroke = Color.White.copy(alpha = 0.55f),
            profile = profile,
            solidTint = true,
        )
    }
    // Frosted global: pakai renderer buram Hoisly, sama seperti launcher dan lock screen.
    if (com.hoisly.launcher.ui.glass.LocalGlassStyle.current.mode == com.hoisly.launcher.ui.glass.GlassMode.Frosted &&
        com.hoisly.launcher.ui.glass.LocalGlassSource.current != null
    ) {
        if (active || (fill != Color.Unspecified && fill.alpha > 0.99f)) {
            return@composed Modifier.clip(shape).background(if (active) LgFillActive else fill)
        }
        return@composed Modifier.clip(shape).hoislyGlass(
            shape = shape,
            tint = if (fill == G.fill) Color.White.copy(alpha = 0.16f) else fill,
            stroke = Color.White.copy(alpha = 0.55f),
            profile = profile,
            solidTint = true,
        )
    }
    // Liquid Glass: bias optik dari potret layar. Tanpa potret (atau < Android 13) jatuh ke isian bening di bawah.
    if (LocalCcVitro.current == null && LocalCcLiquid.current && LocalCcLiquidBackdrop.current != null) {
        if (active) return@composed Modifier.clip(shape).background(LgFillActive).ccRim(shape)
        val veil = 0.08f + (LocalCcLook.current.opacity - 0.45f).coerceIn(0f, 0.55f) * 0.3f
        val body = when (fill) {
            G.fill -> Color.White.copy(alpha = veil)
            G.fillDeep -> Color.White.copy(alpha = 0.18f)
            else -> fill.copy(alpha = fill.alpha.coerceAtMost(0.88f))
        }
        return@composed Modifier.liquidLensGlass(shape, body)
    }
    // Kaca "Abu halus": abu netral bening + garis cahaya kiri-atas & kanan-bawah, sama di semua mode latar.
    // Slider Transparansi panel mengatur ketebalan abunya; blur & gelap dari latar.
    // Vitro jadi renderer utama; kapsul datar hanya cadangan kalau Vitro tidak tersedia.
    if (LocalCcVitro.current == null || shape !is androidx.compose.foundation.shape.CornerBasedShape) {
        val a = 0.13f + (LocalCcLook.current.opacity - 0.45f).coerceIn(0f, 0.55f) * 0.3f
        // Bening netral (tanpa abu) supaya warna di belakang tembus; yang aktif putih solid ala iOS.
        val body = when {
            active -> Color.White.copy(alpha = 0.96f)
            fill == G.fill -> Color.White.copy(alpha = a)
            fill == G.fillDeep -> Color.White.copy(alpha = 0.18f)
            else -> fill
        }
        return@composed Modifier.clip(shape).background(body).ccRim(shape)
    }
    val vitro = LocalCcVitro.current
    if (LocalCcNative.current && vitro == null) {
        // Di atas blur bawaan: isi bening tipis + pantulan lembut hanya di tepi atas dan bawah.
        val body = when {
            active || fill == G.fill -> Color(0x24FFFFFF) // on or off, the capsule stays see-through
            fill == G.fillDeep -> Color(0x38FFFFFF)
            else -> fill
        }
        return@composed Modifier.clip(shape).background(body)
            .ccRim(shape)
    }
    if (vitro != null && shape is androidx.compose.foundation.shape.CornerBasedShape) {
        // Tile aktif: putih pekat seperti iOS, bukan kaca.
        if (active) return@composed Modifier.clip(shape).background(Color.White.copy(alpha = 0.95f))
        // Warna aktif iOS (Wi-Fi biru, pesawat oranye, seluler hijau) solid, bukan kaca.
        if (fill != Color.Unspecified && fill.alpha > 0.99f) return@composed Modifier.clip(shape).background(fill)
        val tint = when (fill) {
            G.fill -> Color.White.copy(alpha = 0.14f) // bening: warnanya ikut wallpaper
            G.fillDeep -> Color.White.copy(alpha = 0.16f)
            else -> fill.copy(alpha = fill.alpha.coerceAtMost(0.7f))
        }
        return@composed Modifier.vitroCcGlass(vitro, shape, tint, LocalCcLook.current.shift)
    }
    // Liquid Glass berdiri sendiri: warna, blur, bias, dan kilaunya tidak membaca setelan Hoisly.
    if (LocalCcLiquid.current) {
        val body = when {
            active -> LgFillActive
            fill == G.fill -> LgFill
            fill == G.fillDeep -> LgFillPressed
            else -> fill.copy(alpha = fill.alpha.coerceAtMost(0.88f)).compositeOver(LgFill)
        }
        return@composed Modifier.liquidLensGlass(shape, body)
    }
    val look = LocalCcLook.current
    // Highlighted rows inside a zoomed tile (translucent white) keep their tint, so "on" stays visible.
    val on = fill == Color.White.copy(alpha = 0.24f)
    Modifier.hoislyGlass(
        shape = shape,
        tint = when {
            active -> shadeGlassTint(fill)
            on -> fill
            fill == G.fillDeep -> Color.White.copy(alpha = 0.14f) // buttons inside a panel
            else -> CC_SMOKE
        },
        // Brighter rim than the launcher: the thin lit edge is what reads as iOS glass on a dark shade.
        stroke = Color.White.copy(alpha = 0.55f),
        profile = profile,
        solidTint = true,
    ).then(
        when {
            active || look.shift == 0f -> Modifier
            look.shift > 0f -> Modifier.background(Color.White.copy(alpha = look.shift * 0.35f), shape)
            else -> Modifier.background(Color.Black.copy(alpha = -look.shift * 0.5f), shape)
        },
    )
}

/**
 * Control Center glass is NOT see-through: the body is the fully blurred backdrop (Liquid: deep-frosted body, Frosted:
 * blurred copy) with a light white veil, like the iOS 26 photo. Nothing behind a tile (other tiles, the app) can be
 * recognised inside it. Only the EDGE is crisp: Liquid mode adds its refracting lens rim, Frosted mode its gradient
 * edge, and [glassShine] adds the white glass sparkle on top of both.
 */
/** Light smoke over the glass. First byte = darkness: 0x3D lighter, 0x66 darker. Keep low or it reads as frosted. */
private val CC_SMOKE = Color(0x4D18181C)

/** The fill of an active tile (G.white), tolerant of float round-off at the end of the colour animation. */
private fun isActiveWhite(fill: Color): Boolean =
    fill != Color.Unspecified && fill.red > 0.99f && fill.green > 0.99f && fill.blue > 0.99f && fill.alpha > 0.9f

private fun shadeGlassTint(fill: Color): Color {
    if (fill == Color.Unspecified) return fill
    return when {
        isActiveWhite(fill) -> Color.White.copy(alpha = 0.94f)          // active: always white glass (never greyed by the opacity slider)
        fill == G.fillDeep -> Color.White.copy(alpha = 0.32f)       // buttons inside a panel
        fill == G.fill -> Color.White.copy(alpha = 0.24f)           // idle tile: frosted veil over the blur
        else -> fill.copy(alpha = fill.alpha.coerceAtLeast(0.18f))
    }
}

/**
 * Kept only so existing call sites compile: the rim and highlight now come from the Hoisly glass renderer itself.
 */
fun Modifier.glassShine(shape: Shape, strength: Float = 1f): Modifier = this

/** True inside the Control Center shade: surfaces are frosted (no Liquid lens, no wallpaper sampling). */
val LocalCcFrost = staticCompositionLocalOf { false }

/** True = latar CC memakai blur bawaan Android. */
val LocalCcNative = staticCompositionLocalOf { false }

/** Garis cahaya: terang di atas dan bawah, sisi kiri-kanan kosong. Tinggi pantulan dibatasi 30dp. */
@Composable
private fun nativeRim(): Brush {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { 30.dp.toPx() }
    return remember(px) {
        object : androidx.compose.ui.graphics.ShaderBrush() {
            override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader {
                val h = size.height.coerceAtLeast(1f)
                val edge = minOf(0.34f, px / h)
                val w = size.width.coerceAtLeast(1f)
                return androidx.compose.ui.graphics.LinearGradientShader(
                    from = androidx.compose.ui.geometry.Offset.Zero,
                    to = androidx.compose.ui.geometry.Offset(w, h), // lit top-left and bottom-right
                    colors = listOf(Color(0xF2FFFFFF), Color(0x00FFFFFF), Color(0x00FFFFFF), Color(0xCCFFFFFF)),
                    colorStops = listOf(0f, edge, 1f - edge, 1f),
                )
            }
        }
    }
}

/** Setelan kaca di dalam Control Center. [shift] = geser kecerahan (-0.5..0.5). */
data class CcLook(val shift: Float = 0f, val opacity: Float = 0.7f)
val LocalCcLook = androidx.compose.runtime.compositionLocalOf { CcLook() }

/** The grey glass of the shade is near-black over the blur, like the reference; other fills pass through. */
internal fun frostFill(fill: Color): Color = when (fill) {
    G.fill -> Color(0x6B1B1B1D)
    G.fillDeep -> Color(0x40FFFFFF)
    else -> fill
}

private val frostRim = Brush.verticalGradient(listOf(Color(0x3DFFFFFF), Color(0x0FFFFFFF)))

private fun frostedSurface(shape: Shape, body: Color): Modifier =
    Modifier.clip(shape).background(body).border(0.75.dp, frostRim, shape)

/** The shared Hoisly renderer already draws its optical edge; do not add a second rim. */
fun Modifier.rim(shape: Shape): Modifier = this

/** Absolute placement in "reference dp": x, y, width and height measured on the 360dp reference screen. */
@Composable
fun Modifier.at(x: Float, y: Float, w: Float, h: Float): Modifier = this.offset(x.u, y.u).size(w.u, h.u)

/** A glass button with press-scale and a colour that animates between states. */
@Composable
fun GlassButton(
    modifier: Modifier,
    shape: Shape,
    fill: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    zoom: TileZoomSpec? = null,
    /** Shortcuts stay blurred (never Liquid) but keep the shiny white glass edge. */
    forceFrosted: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val zoomHost = LocalTileZoom.current
    val outerStyle = com.hoisly.launcher.ui.glass.LocalGlassStyle.current
    val style = if (forceFrosted && outerStyle.mode != com.hoisly.launcher.ui.glass.GlassMode.Frosted)
        outerStyle.copy(mode = com.hoisly.launcher.ui.glass.GlassMode.Frosted) else outerStyle
    CompositionLocalProvider(com.hoisly.launcher.ui.glass.LocalGlassStyle provides style) {
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // Press: dips quickly. Release: springs back with a small bounce, so a tap feels alive.
    val scale by animateFloatAsState(
        if (pressed) 0.90f else 1f,
        if (pressed) spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 700f)
        else spring(dampingRatio = 0.42f, stiffness = 380f),
        label = "press",
    )
    // A soft white flash over the tile while it is held, fading out on release.
    val flash = animateFloatAsState(
        if (pressed) 1f else 0f,
        tween(if (pressed) 70 else 320),
        label = "pressFlash",
    )
    val bg by animateColorAsState(fill, tween(260, easing = Op.ColorEasing), label = "glassFill")
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glass(shape, bg, com.hoisly.launcher.ui.glass.GlassProfile.Button)
            .glassShine(shape, if (style.mode == com.hoisly.launcher.ui.glass.GlassMode.Frosted) 1.15f else 1.0f)
            .drawWithContent {
                drawContent()
                val f = flash.value
                if (f > 0.01f) {
                    val flashColor = Color.White.copy(alpha = 0.20f * f)
                    when (val o = shape.createOutline(size, layoutDirection, this)) {
                        is androidx.compose.ui.graphics.Outline.Rectangle ->
                            drawRect(flashColor, topLeft = o.rect.topLeft, size = o.rect.size)
                        is androidx.compose.ui.graphics.Outline.Rounded ->
                            drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(o.roundRect) }, flashColor)
                        is androidx.compose.ui.graphics.Outline.Generic ->
                            drawPath(o.path, flashColor)
                    }
                }
            }
            .combinedClickable(
                source, indication = null, onClick = onClick,
                onLongClick = { if (zoom != null && zoomHost != null) zoomHost.open(zoom, bounds) else onLongClick() },
            ),
        contentAlignment = Alignment.Center,
        content = content,
    )
    }
}

/** The 62dp round tiles of the two bottom rows: grey glass when off, solid white when on. */
@Composable
fun GlassCircleTile(tile: TileUi, size: Dp, onClick: () -> Unit, onLongClick: () -> Unit) {
    val on = tile.active && !tile.stateless
    val factor = LocalTileSizes.current[tile.id] ?: 1f
    val actualSize = size * factor
    GlassButton(Modifier.size(actualSize), CircleShape, if (on) G.white else G.fill, onClick, onLongClick = onLongClick, zoom = TileZoomSpec(tile, onClick, onLongClick)) {
        val bmp = tile.bitmap
        if (bmp != null) {
            Image(bmp, null, modifier = Modifier.size(actualSize * 0.55f).clip(CircleShape))
        } else {
            Icon(tileIcon(tile), null, tint = if (on) connAccent(tile.id) else Color.White, modifier = Modifier.size(actualSize * 0.46f))
        }
    }
}

/**
 * The two wide pills (Low Power Mode, Do Not Disturb): an icon on the left, a label in up to two
 * lines and, for most tiles, an On / Off line under it.
 */
@Composable
fun WidePill(ui: TileUi, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier) {
    IosPill(ui, onClick, onLongClick, modifier)
}

// region status row

@Composable
fun IosStatusRow(modifier: Modifier) {
    val ctx = LocalContext.current
    var st by remember { mutableStateOf(StatusIcons.read(ctx)) }
    var rotationLocked by remember { mutableStateOf(false) }
    var dnd by remember { mutableStateOf(false) }
    var carrier by remember { mutableStateOf("") }
    // Mode pesawat dibaca lebih sering supaya animasinya langsung jalan saat tombol ditekan.
    var airplane by remember { mutableStateOf(st.airplane) }
    LaunchedEffect(Unit) {
        while (true) {
            airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
            delay(150)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            st = StatusIcons.read(ctx)
            rotationLocked = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0
            dnd = ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter >
                NotificationManager.INTERRUPTION_FILTER_ALL
            carrier = if (Demo.enabled(ctx)) Demo.CARRIER
            else ctx.getSystemService(TelephonyManager::class.java)?.let { t ->
                // Mode pesawat mengosongkan nama jaringan: pakai nama dari kartu SIM.
                if (t.simState == TelephonyManager.SIM_STATE_ABSENT) ""
                else t.networkOperatorName.orEmpty().ifBlank { t.simOperatorName.orEmpty() }.ifBlank { "SIM" }
            }.orEmpty()
            delay(1500)
        }
    }
    Row(modifier.padding(horizontal = 6.u), verticalAlignment = Alignment.CenterVertically) {
        // Pesawat meluncur masuk dari kiri; operator memudar. Saat mati, pesawat terbang keluar ke kanan.
        androidx.compose.animation.AnimatedVisibility(
            visible = airplane,
            enter = androidx.compose.animation.slideInHorizontally(spring(0.7f, 260f)) { -it * 2 } +
                androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.expandHorizontally(spring(1f, 300f), clip = false),
            exit = androidx.compose.animation.slideOutHorizontally(tween(320)) { it * 2 } +
                androidx.compose.animation.fadeOut(tween(300)) + androidx.compose.animation.shrinkHorizontally(tween(320, delayMillis = 80), clip = false),
        ) {
            Canvas(Modifier.padding(end = 5.u).size(17.u)) {
                val k = size.width / 24f
                // Pesawat "Hiosly 2": sama dengan yang di status bar.
                val plane = androidx.compose.ui.graphics.vector.PathParser().parsePathString(
                    "M23.2,12C23.2,11.2 21.8,10.4 20.2,10.3L15.6,10.3L10.4,3.6C10.2,3.3 9.9,3.2 9.6,3.2L8.2,3.2C7.9,3.2 7.8,3.5 7.9,3.7L10.7,10.3L5.6,10.3L3.9,7.6C3.8,7.4 3.6,7.3 3.4,7.3L2.3,7.3C2,7.3 1.9,7.5 2,7.8L3.3,12L2,16.2C1.9,16.5 2,16.7 2.3,16.7L3.4,16.7C3.6,16.7 3.8,16.6 3.9,16.4L5.6,13.7L10.7,13.7L7.9,20.3C7.8,20.5 7.9,20.8 8.2,20.8L9.6,20.8C9.9,20.8 10.2,20.7 10.4,20.4L15.6,13.7L20.2,13.7C21.8,13.6 23.2,12.8 23.2,12Z",
                ).toPath()
                drawContext.transform.scale(k, k, Offset.Zero)
                drawPath(plane, Color.White)
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = true,
            enter = androidx.compose.animation.fadeIn(tween(350, delayMillis = 200)) + androidx.compose.animation.expandHorizontally(tween(350), clip = false),
            exit = androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.shrinkHorizontally(tween(260), clip = false),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val bars = st.mobileLevel ?: 0
                if (!airplane) Canvas(Modifier.padding(end = 5.u).size(17.u, 11.u)) {
                    val w = size.width / 5.5f
                    for (i in 0..3) {
                        val h = size.height * (0.4f + 0.2f * i)
                        drawRoundRect(
                            Color.White.copy(alpha = if (i < bars) 1f else 0.38f),
                            topLeft = Offset(i * w * 1.5f, size.height - h), size = Size(w, h),
                            cornerRadius = CornerRadius(w * 0.25f),
                        )
                    }
                }
                Text(
                    carrier.ifBlank { "Tidak ada SIM" },
                    color = Color.White, fontSize = 15.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium, maxLines = 1,
                )
            }
        }
        androidx.compose.animation.AnimatedVisibility(visible = st.wifiLevel != null) {
            Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.padding(start = 5.u).size(17.u))
        }
        Spacer(Modifier.weight(1f))
        androidx.compose.animation.AnimatedVisibility(
            visible = rotationLocked,
            enter = androidx.compose.animation.scaleIn(spring(0.55f, 380f)) + androidx.compose.animation.fadeIn() + androidx.compose.animation.expandHorizontally(clip = false),
            exit = androidx.compose.animation.scaleOut(tween(180)) + androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.shrinkHorizontally(tween(240), clip = false),
        ) {
            Icon(IosIcons.RotationLock, null, tint = Color.White, modifier = Modifier.padding(end = 8.u).size(17.u))
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = dnd,
            enter = androidx.compose.animation.scaleIn(spring(0.55f, 380f)) + androidx.compose.animation.fadeIn() + androidx.compose.animation.expandHorizontally(clip = false),
            exit = androidx.compose.animation.scaleOut(tween(180)) + androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.shrinkHorizontally(tween(240), clip = false),
        ) {
            Icon(Icons.Rounded.DarkMode, null, tint = Color.White, modifier = Modifier.padding(end = 8.u).size(16.u))
        }
        Text(
            "${st.battery}%", color = Color.White, fontSize = 14.us, fontFamily = Op.Body, fontWeight = FontWeight.Medium,
            maxLines = 1, modifier = Modifier.padding(end = 5.u),
        )
        BatteryGlyph(st)
    }
}

@Composable
private fun BatteryGlyph(s: StatusState) {
    val fill = when {
        s.charging -> Color(0xFF34C759)
        s.powerSave -> Color(0xFFFFC233)
        s.battery <= 15 -> Color(0xFFFF5449)
        else -> Color.White
    }
    Canvas(Modifier.size(27.u, 13.u)) {
        val bodyW = size.width - 2.dp.toPx()
        val h = size.height
        val r = CornerRadius(4.dp.toPx())
        drawRoundRect(Color.White.copy(alpha = 0.38f), size = Size(bodyW, h), cornerRadius = r)
        val pad = 1.6.dp.toPx()
        val inner = (bodyW - pad * 2f) * (s.battery.coerceIn(0, 100) / 100f)
        if (inner > 0f) {
            drawRoundRect(
                fill, topLeft = Offset(pad, pad), size = Size(inner.coerceAtLeast(h - pad * 2f), h - pad * 2f),
                cornerRadius = CornerRadius(2.6.dp.toPx()),
            )
        }
        drawRoundRect(
            Color.White.copy(alpha = 0.45f), topLeft = Offset(bodyW + 0.6.dp.toPx(), h * 0.32f),
            size = Size(1.3.dp.toPx(), h * 0.36f), cornerRadius = CornerRadius(0.7.dp.toPx()),
        )
    }
}

// endregion

// region media card

/**
 * The wide music card: artwork on the left; title, artist and an output button on top;
 * previous / play / next in the middle; a flat seek bar with elapsed and remaining time below.
 * With no player it shows "Not Playing" and dims the buttons.
 */
@Composable
fun IosMediaCard(item: MediaItem?, host: ShadeService?, modifier: Modifier) {
    val shape = IosShape(LocalPanelRadius.current.u)
    val enabled = item != null
    val zoomHost = LocalTileZoom.current
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Box(
        modifier.onGloballyPositioned { bounds = it.boundsInRoot() }.glass(shape, G.fill).glassShine(shape)
            .combinedClickable(
                enabled = true, indication = null, interactionSource = remember { MutableInteractionSource() },
                onClick = {}, onLongClick = { zoomHost?.openMedia(item, host, bounds) },
            ),
    ) {
        Row(Modifier.fillMaxSize().padding(12.u)) {
            Box(
                // Clipped, so the cover itself has the curved corners (a glass shape alone does not clip the picture).
                Modifier.size(114.u).clip(iosCorner(22.u)).background(Color(0x33FFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                val art = item?.art
                if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Rounded.MusicNote, null, tint = G.dim, modifier = Modifier.size(44.u))
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 12.u), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 1.u)) {
                        Text(
                            item?.title ?: "Not Playing", color = Color.White.copy(alpha = 0.92f), fontSize = 15.us, lineHeight = 20.us,
                            fontFamily = Op.Display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            item?.artist.orEmpty(), color = Color.White.copy(alpha = 0.5f), fontSize = 15.us, lineHeight = 20.us,
                            fontFamily = Op.Display, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        Modifier
                            .size(36.u)
                            .clip(CircleShape)
                            .background(Color(0x26FFFFFF))
                            .combinedClickable(enabled = enabled, onClick = { item?.let { host?.openOutputSwitcher(it.pkg, it.token) } }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(IosIcons.AirPlay, null, tint = Color.White.copy(alpha = if (enabled) 0.9f else 0.4f), modifier = Modifier.size(23.u))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TransportButton(IosIcons.Backward, 36.u, 26.u, enabled && item!!.has(PlaybackState.ACTION_SKIP_TO_PREVIOUS)) {
                        item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.PREV) }
                    }
                    TransportButton(
                        if (item?.playing == true) IosIcons.Pause else IosIcons.Play, 36.u, 30.u, enabled,
                    ) {
                        item?.let { MediaRepo.command(it.token, if (it.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) }
                    }
                    TransportButton(IosIcons.Forward, 36.u, 26.u, enabled && item!!.has(PlaybackState.ACTION_SKIP_TO_NEXT)) {
                        item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.NEXT) }
                    }
                }
                SeekWithTimes(item)
            }
        }
    }
}

@Composable
internal fun TransportButton(icon: ImageVector, box: Dp, iconSize: Dp, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(box).clip(CircleShape).combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(iconSize))
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

@Composable
private fun SeekWithTimes(item: MediaItem?) {
    val canSeek = item != null && item.duration > 0 && item.has(PlaybackState.ACTION_SEEK_TO)
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item?.playing, item?.positionTime) {
        while (item?.playing == true) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
        now = SystemClock.elapsedRealtime()
    }
    var drag by remember { mutableFloatStateOf(-1f) }
    val current by rememberUpdatedState(item)
    val duration = item?.duration ?: 0L
    val elapsed = when {
        item == null -> 0L
        drag >= 0f -> (drag * duration).toLong()
        else -> item.positionAt(now)
    }
    val fraction = if (duration > 0) (elapsed.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val seekTo: (Long) -> Unit = { ms -> current?.let { MediaRepo.controller(it.token)?.transportControls?.seekTo(ms) } }

    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(16.u)
                .then(
                    if (!canSeek) Modifier else Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { o -> seekTo(((o.x / size.width) * (current?.duration ?: 0L)).toLong()) }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                                onDragEnd = { seekTo((drag * (current?.duration ?: 0L)).toLong()); drag = -1f },
                                onDragCancel = { drag = -1f },
                            ) { ch, _ -> ch.consume(); drag = (ch.position.x / size.width).coerceIn(0f, 1f) }
                        },
                ),
        ) {
            val h = (if (drag >= 0f) 8.dp else 6.dp).toPx()
            val top = (size.height - h) / 2f
            val r = CornerRadius(h / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.32f), Offset(0f, top), Size(size.width, h), r)
            val w = size.width * fraction
            if (w > 0f) drawRoundRect(Color.White.copy(alpha = 0.92f), Offset(0f, top), Size(w.coerceAtLeast(h), h), r)
        }
        Row(Modifier.fillMaxWidth()) {
            Text(fmt(elapsed), color = G.dim, fontSize = 13.us, fontFamily = Op.Body, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text("-" + fmt((duration - elapsed).coerceAtLeast(0)), color = G.dim, fontSize = 13.us, fontFamily = Op.Body, maxLines = 1)
        }
    }
}

// endregion

/**
 * Compact square music card of the iOS layout: artwork and output button on top, title and artist,
 * then previous / play-pause / next. "Not Playing" and dimmed buttons with no player.
 */
@Composable
fun IosMediaCompact(item: MediaItem?, host: ShadeService?, modifier: Modifier) {
    val enabled = item != null
    // Long-press on this tile (the square music tile on the front page) zooms into the big music tile.
    val zoomHost = LocalTileZoom.current
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Box(
        modifier.onGloballyPositioned { bounds = it.boundsInRoot() }
            .glass(IosShape(LocalPanelRadius.current.u), G.fill)
            .glassShine(IosShape(LocalPanelRadius.current.u))
            .combinedClickable(
                enabled = true, indication = null, interactionSource = remember { MutableInteractionSource() },
                onClick = {}, onLongClick = { zoomHost?.openMedia(item, host, bounds) },
            ),
    ) {
        Column(Modifier.fillMaxSize().padding(start = 12.u, end = 12.u, top = 12.u, bottom = 10.u)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(46.u).clip(iosCorner(10.u)).background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = item?.art
                    if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Rounded.MusicNote, null, tint = G.dim, modifier = Modifier.size(22.u))
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(30.u)
                        .clip(CircleShape)
                        .background(Color(0x33FFFFFF))
                        .combinedClickable(enabled = enabled, onClick = { item?.let { host?.openOutputSwitcher(it.pkg, it.token) } }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(IosIcons.AirPlay, null, tint = Color.White.copy(alpha = if (enabled) 0.9f else 0.4f), modifier = Modifier.size(18.u))
                }
            }
            Spacer(Modifier.height(8.u))
            Text(
                item?.title ?: "Not Playing", color = Color.White, fontSize = 14.5.us, lineHeight = 17.us,
                fontFamily = Op.Display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                item?.artist.orEmpty(), color = Color.White.copy(alpha = 0.5f), fontSize = 14.5.us, lineHeight = 17.us,
                fontFamily = Op.Display, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                CompactTransport(IosIcons.Backward, enabled && item!!.has(PlaybackState.ACTION_SKIP_TO_PREVIOUS)) {
                    item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.PREV) }
                }
                CompactTransport(if (item?.playing == true) IosIcons.Pause else IosIcons.Play, enabled, big = true) {
                    item?.let { MediaRepo.command(it.token, if (it.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) }
                }
                CompactTransport(IosIcons.Forward, enabled && item!!.has(PlaybackState.ACTION_SKIP_TO_NEXT)) {
                    item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.NEXT) }
                }
            }
        }
    }
}

@Composable
private fun CompactTransport(icon: ImageVector, enabled: Boolean, big: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(34.u).clip(CircleShape).combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(if (big) 28.u else 26.u))
    }
}
