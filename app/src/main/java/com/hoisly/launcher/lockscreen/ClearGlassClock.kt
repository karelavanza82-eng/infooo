package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Build
import com.hoisly.launcher.ui.glass.LocalGlassLight
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.widgets.LOCK_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_H3_CLOCK_COLOR_ID
import com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin

private data class GlassKey(
    val text: String, val font: Int, val weight: Float, val stretch: Boolean, val w: Int, val h: Int, val frac: Float, val lite: Boolean, val gap: Float = ClockGlassParams.gap,
)

/** Height map terakhir dipakai bersama (lockscreen, panel notifikasi, widget), jadi tidak dihitung berulang. */
private val glassCache = android.util.LruCache<GlassKey, Pair<HoislyGlyphGlass?, Float>>(4)

/**
 * Jam kaca bening ala iOS: isi angka = wallpaper di belakangnya (dibiaskan di tepi) + garis pantulan tipis.
 * Android 13+: height map dihitung di CPU lalu disimpan di cache; di bawahnya hanya klip + bitmap.
 * Slider: 0 = bening total, penuh = kaca buram abu-abu.
 */
@Composable
internal fun ClearGlassClock(
    text: String,
    custom: Color?,
    modifier: Modifier,
    fontRes: Int,
    weight: Float,
    stretch: Boolean,
    squash: () -> Float,
    /** Saat ukuran jam ditarik: height map kasar supaya lancar; penuh lagi saat dilepas. */
    lite: Boolean = false,
    /** Setelan milik widget Home; null = ikut setelan jam lockscreen. */
    levelOverride: ClockGlassLevel? = null,
    refractionOverride: Boolean? = null,
    /** 0..1 kepekatan warna pilihan; null = aturan lockscreen. */
    tintStrength: Float? = null,
    /** > 0: draw a rounded card with this corner radius (px) in the clock's glass, instead of [text]. */
    panelCorner: Float = 0f,
) {
    // Android 12: jam hanya solid, tanpa kaca.
    if (Build.VERSION.SDK_INT < 33 && panelCorner <= 0f) {
        HoislySolidClock(text, custom ?: Color.White, modifier, fontRes, weight, stretch, squash = squash)
        return
    }
    val liteNow by rememberUpdatedState(lite)
    // Dibaca sesuai tempatnya: lock screen dan Notification Center bisa beda warna.
    val whiteChosen = com.hoisly.launcher.ui.widgets.lockInk(LOCK_CLOCK_COLOR_ID) == Color.White ||
        com.hoisly.launcher.ui.widgets.lockInk(LOCK_H3_CLOCK_COLOR_ID) == Color.White
    val source = LocalClockGlassSource.current ?: LocalGlassSource.current
    val windowOrigin = LocalGlassWindowOrigin.current
    // Koordinat disimpan, posisinya dibaca ulang setiap menggambar: geseran graphicsLayer tidak memanggil onGloballyPositioned.
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placed by remember { mutableStateOf(0) }
    val motion = LocalClockGlassMotion.current
    val bitmapPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val fill = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val mask = remember { Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) } }
    val rim = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val matrix = remember { Matrix() }
    // Mekanisme kaca sama dengan Hoisly, nilainya milik jam sendiri.
    val light = LocalGlassLight.current
    val params = remember { HoislyGlyphGlass.Params() }
    val liquidMode = Build.VERSION.SDK_INT >= 33 && isLiquidGlassReady()
    // [bentuk angka] -> shader kaca; height map hanya dibuat ulang saat bentuk angka berubah.
    val glassFor = remember { arrayOfNulls<Any>(3) }
    // [glyph, lebar tepi] -> pita tepi; dihitung ulang hanya saat bentuk angka berubah.
    val edge = remember { Path() }
    val edgeFor = remember { arrayOfNulls<Path>(1) }

    Box(modifier.onGloballyPositioned { coords[0] = it; placed++ }) {
        HoislySolidClock(text, Color.White, Modifier.matchParentSize(), fontRes, weight, stretch, paintGlyph = paint@{ textGlyph ->
            val glyph = if (panelCorner <= 0f) {
                val bounds = android.graphics.RectF().also { textGlyph.computeBounds(it, true) }
                (if (fontRes == com.hoisly.launcher.R.font.hoisly_lock_clock) MorphClockPath.build(text, bounds, weight) else null) ?: textGlyph
            } else android.graphics.Path().apply {
                addRoundRect(0f, 0f, size.width, size.height, panelCorner, panelCorner, android.graphics.Path.Direction.CW)
            }
            // Warna pilihan (selain gradasi bawaan & putih): isi warna penuh, efek kaca hanya di tepi.
            val pure = custom != null && custom != Color.White && panelCorner <= 0f
            val level = levelOverride ?: ClockGlassParams.level
            val bend = refractionOverride ?: ClockGlassParams.refraction
            // Dibaca di dalam draw: jam digambar ulang selama lembar lockscreen bergerak.
            motion()
            placed
            val position = (coords[0]?.takeIf { it.isAttached }?.positionInWindow() ?: Offset.Zero) + windowOrigin
            // Widget Home: 4 pilihan lama jadi 0/33/66/100%; jam lock screen pakai slider.
            val amount = (levelOverride?.let { it.ordinal / 3f } ?: ClockGlassParams.amount).coerceIn(0f, 1f)
            val frost = amount
            val bevel = 7f * density
            if (liquidMode && Build.VERSION.SDK_INT >= 33 && source?.sharp != null && source.body != null) {
                // Kunci dari isi, bukan objek Path: Path dibuat ulang tiap susun ulang, height map tidak boleh ikut.
                val frac = 0.028f
                val key = GlassKey(if (panelCorner > 0f) "panel$panelCorner" else text, fontRes, weight, stretch, size.width.toInt(), size.height.toInt(), frac, liteNow)
                if (glassFor[0] != key) {
                    val entry = glassCache.get(key) ?: run {
                        val hm = buildGlassHeight(
                            android.graphics.Path(glyph), key.w.coerceAtLeast(1), key.h.coerceAtLeast(1), frac, if (key.lite) 2 else 9, if (key.lite) 0.33f else 1f,
                        )
                        (runCatching { HoislyGlyphGlass(hm) }.getOrNull() to hm.bevel).also { glassCache.put(key, it) }
                    }
                    glassFor[0] = key
                    glassFor[1] = entry.first
                    glassFor[2] = entry.second
                }
                val glass = glassFor[1] as HoislyGlyphGlass?
                if (glass != null) {
                    val bevelPx = glassFor[2] as Float
                    params.style = if (panelCorner > 0f) 1 else 2
                    params.amount = amount
                    params.level = level
                    params.ios = false
                    params.blur = 0f
                    params.origin = position
                    val widget = levelOverride != null
                    // Jam lock screen / Notification Center punya slider sendiri; widget Home tetap seperti semula.
                    params.refractionPx = if (widget && !bend) 0f else bevelPx * 0.8f
                    params.bias = if (widget) amount * 0.1f else ClockGlassParams.bias
                    // Slider 0..100%: putih 100% = 2.5x kekuatan lama, hitam 100% = 2x kekuatan lama.
                    val whiteK = ClockGlassParams.edgeWhite * 2.5f
                    // Di atas kekuatan lama 1x alpha sudah mentok, jadi sisanya menebalkan garis.
                    val grow = 1f + 0.6f * (whiteK - 1f).coerceAtLeast(0f)
                    params.edgeWhite = if (widget) 1f else com.hoisly.launcher.ui.glass.GlassEdge.white(whiteK)
                    params.edgeBlack = if (widget) 0f else com.hoisly.launcher.ui.glass.GlassEdge.black(ClockGlassParams.edgeBlack * 2f)
                    params.lineIn = if (widget) 1f else 0.5f * grow
                    params.lineOut = if (widget) 1.6f else 0.9f * grow
                    params.darkIn = if (widget) 1f else 0.5f
                    params.darkOut = if (widget) 1.6f else 0.9f
                    // Hanya warna bawaan (swatch gradasi) yang dicerahkan.
                    params.lift = if (widget || custom != null || whiteChosen) 0f else CLOCK_LIFT
                    params.warm = if (params.lift > 0f) 1f else 0f
                    // Cahaya wallpaper memudarkan warna pilihan, jadi dimatikan untuk warna.
                    val vivid = !widget && custom != null && maxOf(custom.red, custom.green, custom.blue) - minOf(custom.red, custom.green, custom.blue) > 0.12f
                    params.wallLight = if (widget || vivid) 0f else 1f
                    val tint = custom ?: Color.White
                    params.tintR = tint.red; params.tintG = tint.green; params.tintB = tint.blue
                    // Putih / abu / hitam tidak dicampur; hanya warna yang jelas berwarna.
                    val colored = maxOf(tint.red, tint.green, tint.blue) - minOf(tint.red, tint.green, tint.blue) > 0.12f
                    params.tintA = when {
                        // Putih yang DIPILIH pengguna: sama putih susunya dengan widget jam Home (0.55).
                        custom == null && !widget && whiteChosen -> 0.80f
                        custom == null -> 0f
                        tintStrength != null -> tintStrength
                        // Lock screen / NC: warna pilihan penuh (gradasinya di shader).
                        !widget && custom != null -> 0.86f
                        colored -> 0.30f + 0.36f * amount
                        else -> 0f
                    }
                    params.rimStrength = 1f
                    params.liquid = if (widget && !pure) 0f else 1f
                    if (pure) params.tintA = 1f
                    params.lightAngle = light.angle
                    val canvas = drawContext.canvas.nativeCanvas
                    canvas.saveLayer(0f, 0f, size.width, size.height, null)
                    if (params.style == 2 && (amount > 0.01f || pure)) {
                        params.backPass = true
                        glass.draw(this, source, params)
                        params.backPass = false
                        // Lapisan kedua di atas tebal, dipotong bentuk angka.
                        canvas.saveLayer(0f, 0f, size.width, size.height, null)
                        glass.draw(this, source, params)
                        canvas.saveLayer(0f, 0f, size.width, size.height, mask)
                        fill.color = android.graphics.Color.WHITE
                        canvas.drawPath(glyph, fill)
                        canvas.restore()
                        canvas.restore()
                        canvas.restore()
                        return@paint
                    }
                    glass.draw(this, source, params)
                    canvas.saveLayer(0f, 0f, size.width, size.height, mask)
                    fill.color = android.graphics.Color.WHITE
                    canvas.drawPath(glyph, fill)
                    canvas.restore()
                    canvas.restore()
                    return@paint
                }
            }
            // Kaca tidak tersedia: tetap warna penuh dengan garis tepi tipis.
            if (pure && custom != null) {
                fill.color = custom.copy(alpha = 1f).toArgb()
                drawContext.canvas.nativeCanvas.drawPath(glyph, fill)
                rim.shader = null
                rim.color = Color.White.copy(alpha = 0.45f).toArgb()
                rim.strokeWidth = 1f * density
                drawContext.canvas.nativeCanvas.drawPath(glyph, rim)
                return@paint
            }
            if (edgeFor[0] !== glyph) {
                edge.reset()
                Paint().apply { style = Paint.Style.STROKE; strokeWidth = bevel * 2 }.getFillPath(glyph, edge)
                edgeFor[0] = glyph
            }
            drawIntoCanvas { c ->
                val canvas = c.nativeCanvas
                fun wallpaper(bitmap: Bitmap?, down: Int, zoom: Float, alpha: Float) {
                    if (bitmap == null) return
                    matrix.setScale(down.toFloat(), down.toFloat())
                    matrix.postTranslate(-position.x, -position.y)
                    matrix.postScale(zoom, zoom, size.width / 2f, size.height / 2f)
                    bitmapPaint.alpha = (alpha * 255).toInt()
                    canvas.drawBitmap(bitmap, matrix, bitmapPaint)
                }
                val sharp = source?.sharp?.asAndroidBitmap()
                canvas.save()
                canvas.clipPath(glyph)
                if (source != null && sharp != null) {
                    wallpaper(sharp, source.sharpDownscale, 1.03f, 1f)
                    canvas.save()
                    canvas.clipPath(edge)
                    wallpaper(sharp, source.sharpDownscale, 1.14f, 1f)
                    canvas.restore()
                    if (frost > 0f) wallpaper(source.body?.asAndroidBitmap(), source.downscale, 1.03f, frost)
                }
                // Abu-abu susu mengikuti slider; tanpa slider hanya selubung sangat tipis.
                fill.color = Color(if (frost > 0f) 0xFFF2F4F7 else 0xFFB8B8BE).copy(alpha = 0.04f + 0.46f * frost).toArgb()
                canvas.drawPaint(fill)
                if (custom != null) {
                    fill.color = custom.copy(alpha = tintStrength ?: 0.35f).toArgb()
                    canvas.drawPaint(fill)
                }
                rim.shader = null
                rim.color = Color.White.copy(alpha = 0.14f).toArgb()
                rim.strokeWidth = bevel
                canvas.drawPath(glyph, rim)
                canvas.restore()
                // Pantulan tipis di tepi: terang di kiri atas dan kanan bawah. Juga menghaluskan tepi klip.
                rim.color = android.graphics.Color.WHITE
                rim.shader = LinearGradient(
                    0f, 0f, size.width, size.height,
                    intArrayOf(0xF2FFFFFF.toInt(), 0x40FFFFFF, 0xB3FFFFFF.toInt()), null, Shader.TileMode.CLAMP,
                )
                rim.strokeWidth = 1.3f * density
                canvas.drawPath(glyph, rim)
            }
        }, squash = squash)
    }
}

/** Kecerahan jam kaca warna bawaan. */
private const val CLOCK_LIFT = 0.5f
