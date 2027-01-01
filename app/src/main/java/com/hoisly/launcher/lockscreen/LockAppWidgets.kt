package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import kotlin.math.abs

internal const val APP_KIND = "app."

internal fun isAppKind(kind: String) = kind.startsWith(APP_KIND)

private val WidgetAppCandidates = listOf(
    "com.spotify.music", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.instagram.android",
    "com.whatsapp", "com.google.android.youtube", "com.facebook.katana", "org.telegram.messenger",
    "com.pinterest", "com.twitter.android", "com.snapchat.android", "com.discord",
    "com.netflix.mediaclient", "com.google.android.gm", "com.google.android.apps.maps", "com.android.chrome",
    "com.facebook.orca", "jp.naver.line.android", "com.shopee.id", "com.tokopedia.tkpd",
    "com.gojek.app", "com.google.android.apps.youtube.music", "com.instagram.barcelona", "com.mobile.legends",
)

private val BundledMarks = mapOf(
    "com.spotify.music" to R.drawable.lock_ic_spotify,
    "com.zhiliaoapp.musically" to R.drawable.lock_ic_tiktok,
    "com.ss.android.ugc.trill" to R.drawable.lock_ic_tiktok,
    "com.instagram.android" to R.drawable.lock_app_instagram,
    "com.google.android.youtube" to R.drawable.lock_app_youtube,
    "com.facebook.katana" to R.drawable.lock_app_facebook,
    "org.telegram.messenger" to R.drawable.lock_app_telegram,
    "com.facebook.orca" to R.drawable.lock_app_messenger,
    "com.twitter.android" to R.drawable.lock_app_x,
    "com.instagram.barcelona" to R.drawable.lock_app_threads,
    "com.discord" to R.drawable.lock_app_discord,
    "com.google.android.apps.youtube.music" to R.drawable.lock_app_ytmusic,
    "com.google.android.gm" to R.drawable.lock_app_gmail,
    "com.android.chrome" to R.drawable.lock_app_chrome,
    "com.reddit.frontpage" to R.drawable.lock_app_reddit,
    "com.google.android.apps.photos" to R.drawable.lock_app_photos,
    "com.google.android.apps.docs" to R.drawable.lock_app_drive,
    "com.google.android.apps.translate" to R.drawable.lock_app_translate,
    "com.google.android.apps.bard" to R.drawable.lock_app_gemini,
    "com.dropbox.android" to R.drawable.lock_app_dropbox,
)

/** Bundled logos are always offered; other apps only when installed. TikTok has two package names, so one is shown. */
internal fun installedWidgetApps(context: Context): List<String> {
    // Only these four are offered as app widgets: TikTok, Spotify, Twitter (X) and Discord. TikTok has two package names, so one is shown.
    fun has(p: String) = runCatching { context.packageManager.getApplicationInfo(p, 0) }.isSuccess
    val tiktok = if (has("com.ss.android.ugc.trill") && !has("com.zhiliaoapp.musically")) "com.ss.android.ugc.trill" else "com.zhiliaoapp.musically"
    return listOf(tiktok, "com.spotify.music", "com.twitter.android", "com.discord")
}

/** Halves the picture until close to [target] px, then scales the rest: smooth edges instead of jagged ones. */
private fun smoothScale(src: Bitmap, target: Int): Bitmap {
    var b = src
    while (b.width / 2 >= target && b.height / 2 >= 1) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
    return Bitmap.createScaledBitmap(b, target, (target * b.height / b.width).coerceAtLeast(1), true)
}

/**
 * Line-style marks (thin strokes, little fill) get one size and one stroke thickness, like the TikTok mark.
 * Solid logos are returned unchanged.
 */
private fun balanceLineMark(src: Bitmap): Bitmap {
    val w = src.width
    val h = src.height
    val px = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
    fun on(x: Int, y: Int) = x in 0 until w && y in 0 until h && (px[y * w + x] ushr 24) > 127
    var area = 0
    var edge = 0
    var l = w
    var t = h
    var r = -1
    var b = -1
    for (y in 0 until h) for (x in 0 until w) if (on(x, y)) {
        area++
        if (!on(x - 1, y) || !on(x + 1, y) || !on(x, y - 1) || !on(x, y + 1)) edge++
        l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
    }
    if (edge == 0) return src
    val bw = r - l + 1
    val bh = b - t + 1
    val d = maxOf(bw, bh).toFloat()
    val stroke = 2f * area / edge
    if (area > bw * bh * 0.5f || stroke > d * 0.24f) return src
    val size = (d / 0.92f).toInt()
    val grow = ((d * 0.2f - stroke) / 2f).coerceIn(0f, d * 0.05f)
    val scale = (d - 2f * grow) / d
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    val from = android.graphics.Rect(l, t, r + 1, b + 1)
    fun draw(dx: Float, dy: Float) {
        val tw = bw * scale
        val th = bh * scale
        val x = (size - tw) / 2f + dx
        val y = (size - th) / 2f + dy
        canvas.drawBitmap(src, from, android.graphics.RectF(x, y, x + tw, y + th), paint)
    }
    draw(0f, 0f)
    if (grow > 0.5f) for (i in 0 until 24) {
        val a = i * (Math.PI / 12)
        draw((grow * kotlin.math.cos(a)).toFloat(), (grow * kotlin.math.sin(a)).toFloat())
    }
    return out
}

private fun render(d: Drawable, size: Int, layer: Boolean): Bitmap {
    val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    // Adaptive layers are 108 units with only the middle 72 visible.
    val o = if (layer) size / 4 else 0
    d.setBounds(-o, -o, size + o, size + o)
    d.draw(Canvas(b))
    return b
}

/** The app's mark without its background: monochrome layer, else the foreground, else the background colour keyed out. */
private fun appMark(context: Context, pkg: String, size: Int = 144): Bitmap? = runCatching {
    val icon = context.packageManager.getApplicationIcon(pkg)
    val adaptive = icon as? AdaptiveIconDrawable
    if (Build.VERSION.SDK_INT >= 33) adaptive?.monochrome?.let { return@runCatching render(it, size, true) }
    adaptive?.foreground?.let { fg ->
        val b = render(fg, size, true)
        val px = IntArray(size * size).also { b.getPixels(it, 0, size, 0, 0, size, size) }
        val solid = px.count { (it ushr 24) > 128 }
        if (solid > px.size / 50 && solid < px.size * 6 / 10) return@runCatching b
    }
    val b = render(icon, size, false)
    val px = IntArray(size * size).also { b.getPixels(it, 0, size, 0, 0, size, size) }
    val bg = px[size * (size / 8) + size / 2]
    for (i in px.indices) {
        val c = px[i]
        val diff = abs((c shr 16 and 255) - (bg shr 16 and 255)) + abs((c shr 8 and 255) - (bg shr 8 and 255)) + abs((c and 255) - (bg and 255))
        val a = minOf(c ushr 24, ((diff - 40) * 3).coerceIn(0, 255))
        px[i] = (a shl 24) or 0xFFFFFF
    }
    b.setPixels(px, 0, size, 0, 0, size, size)
    b
}.getOrNull()

/** One app logo, one colour (the same white as the text widgets), no disc and no background. */
@Composable
internal fun LockAppGlyph(pkg: String) {
    val context = LocalContext.current
    val tint = ColorFilter.tint(com.hoisly.launcher.ui.icon.LockInk.color)
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        val asset = BundledMarks[pkg]
        val px = with(androidx.compose.ui.platform.LocalDensity.current) { 46.dp.roundToPx() }
        val mark = if (asset != null) remember(asset, px) { smoothScale(balanceLineMark(android.graphics.BitmapFactory.decodeResource(context.resources, asset)), px) }
        else remember(pkg, px) { appMark(context, pkg, 576)?.let { smoothScale(balanceLineMark(it), px) } }
        remember(context) { LockWidgetLook.init(context) }
        if (mark != null) {
            if (LockWidgetLook.style == 1) GlassMark(mark, widgetColor(), Modifier.size(52.dp))
            else Image(mark.asImageBitmap(), null, Modifier.size(46.dp), colorFilter = tint)
        }
    }
}

private val SilverPaint = Paint().apply {
    // Grey scale lifted into the bright range: every colour (emoji too) becomes one silver, details stay readable.
    val row = floatArrayOf(0f, 0f, 0f, 0f, 255f)
    colorFilter = ColorFilter.colorMatrix(ColorMatrix(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

internal fun Modifier.silverTone(): Modifier = drawWithContent {
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset(-size.width, -size.height), androidx.compose.ui.geometry.Size(size.width * 3, size.height * 3)), SilverPaint)
        drawContent()
        canvas.restore()
    }
}
