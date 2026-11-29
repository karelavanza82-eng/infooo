package com.hoisly.launcher.ui.icon

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import com.hoisly.launcher.R

/**
 * The bundled iOS 26 icon pack: always on, nothing to install or pick. The PNGs live in
 * `res/drawable-nodpi/ios26_*` and are matched by Android package name. Apps without an entry
 * keep their own icon ([IconLoader] falls back), so a wrong icon is never shown.
 *
 * The artwork is already shaped and shaded, so it is only scaled (aspect ratio kept); it is
 * not re-masked, restyled or given an edge highlight.
 */
object IosIconPack {
    /** Android package name to the pack's drawable. Only exact, known matches are listed. */
    private val byPackage: Map<String, Int> = mapOf(
        "com.google.android.dialer" to R.drawable.ios26_com_apple_mobilephone,
        "com.android.dialer" to R.drawable.ios26_com_apple_mobilephone,
        "com.samsung.android.dialer" to R.drawable.ios26_com_apple_mobilephone,
        "com.android.phone" to R.drawable.ios26_com_apple_mobilephone,
        "com.google.android.contacts" to R.drawable.ios26_com_apple_mobileaddressbook,
        "com.android.contacts" to R.drawable.ios26_com_apple_mobileaddressbook,
        "com.samsung.android.app.contacts" to R.drawable.ios26_com_apple_mobileaddressbook,
        "com.google.android.apps.messaging" to R.drawable.ios26_com_apple_mobilesms,
        "com.android.mms" to R.drawable.ios26_com_apple_mobilesms,
        "com.samsung.android.messaging" to R.drawable.ios26_com_apple_mobilesms,
        "com.android.camera" to R.drawable.ios26_com_apple_camera,
        "com.android.camera2" to R.drawable.ios26_com_apple_camera,
        "com.google.android.GoogleCamera" to R.drawable.ios26_com_apple_camera,
        "com.sec.android.app.camera" to R.drawable.ios26_com_apple_camera,
        "com.mediatek.camera" to R.drawable.ios26_com_apple_camera,
        "com.google.android.gallery3d" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.android.gallery3d" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.sec.android.gallery3d" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.miui.gallery" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.google.android.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.android.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.sec.android.app.clockpackage" to R.drawable.ios26_com_apple_mobiletimer,
        "com.google.android.calendar" to R.drawable.ios26_com_apple_mobilecal,
        "com.android.calendar" to R.drawable.ios26_com_apple_mobilecal,
        "com.samsung.android.calendar" to R.drawable.ios26_com_apple_mobilecal,
        "com.google.android.calculator" to R.drawable.ios26_com_apple_calculator,
        "com.android.calculator2" to R.drawable.ios26_com_apple_calculator,
        "com.sec.android.app.popupcalculator" to R.drawable.ios26_com_apple_calculator,
        "com.android.settings" to R.drawable.ios26_com_apple_preferences,
        "com.android.email" to R.drawable.ios26_com_apple_mobilemail,
        "com.samsung.android.email.provider" to R.drawable.ios26_com_apple_mobilemail,
        "com.samsung.android.app.notes" to R.drawable.ios26_com_apple_mobilenotes,
        "com.miui.notes" to R.drawable.ios26_com_apple_mobilenotes,
        "com.google.android.apps.recorder" to R.drawable.ios26_com_apple_voicememos,
        "com.sec.android.app.voicerecorder" to R.drawable.ios26_com_apple_voicememos,
        "com.android.soundrecorder" to R.drawable.ios26_com_apple_voicememos,
        "com.google.android.apps.weather" to R.drawable.ios26_com_apple_weather,
        "com.miui.weather2" to R.drawable.ios26_com_apple_weather,
        "com.google.android.apps.nbu.files" to R.drawable.ios26_com_apple_documentsapp,
        "com.android.documentsui" to R.drawable.ios26_com_apple_documentsapp,
        "com.google.android.documentsui" to R.drawable.ios26_com_apple_documentsapp,
        "com.google.android.apps.walletnfcrel" to R.drawable.ios26_com_apple_passbook,
        "com.google.android.apps.podcasts" to R.drawable.ios26_com_apple_podcasts,
        "com.google.android.apps.maps" to R.drawable.ios26_com_apple_maps,
        "com.android.vending" to R.drawable.ios26_com_apple_appstore,
        // Browsers take Safari's icon, so the dock reads like the reference iPhone.
        "com.android.chrome" to R.drawable.ios26_com_apple_mobilesafari,
        "com.sec.android.app.sbrowser" to R.drawable.ios26_com_apple_mobilesafari,
        "org.mozilla.firefox" to R.drawable.ios26_com_apple_mobilesafari,
        "com.brave.browser" to R.drawable.ios26_com_apple_mobilesafari,
        "com.microsoft.emmx" to R.drawable.ios26_com_apple_mobilesafari,
        "com.opera.browser" to R.drawable.ios26_com_apple_mobilesafari,
        "com.mi.globalbrowser" to R.drawable.ios26_com_apple_mobilesafari,
        // Music players take Apple Music's icon.
        "com.apple.android.music" to R.drawable.ios26_com_apple_music,
        "com.sec.android.app.music" to R.drawable.ios26_com_apple_music,
        "com.miui.player" to R.drawable.ios26_com_apple_music,
        "com.android.music" to R.drawable.ios26_com_apple_music,
        "com.google.android.music" to R.drawable.ios26_com_apple_music,
        "com.google.android.apps.youtube.music" to R.drawable.ios26_com_apple_music,
        "com.google.android.googlequicksearchbox" to R.drawable.ios26_com_google_googlemobile,
        "com.google.android.apps.photos" to R.drawable.ios26_com_google_photos,
        "com.google.android.gm" to R.drawable.ios26_com_google_gmail,
        "com.google.android.apps.docs" to R.drawable.ios26_com_google_drive,
        "com.google.android.youtube" to R.drawable.ios26_com_google_ios_youtube,
        "com.google.android.apps.translate" to R.drawable.ios26_com_google_translate,
        "com.google.android.apps.authenticator2" to R.drawable.ios26_com_google_authenticator,
        "com.google.android.apps.bard" to R.drawable.ios26_com_google_gemini,
        "org.telegram.messenger" to R.drawable.ios26_telegram,
        "org.telegram.messenger.web" to R.drawable.ios26_telegram,
        "com.instagram.android" to R.drawable.ios26_instagram,
        "com.instagram.barcelona" to R.drawable.ios26_com_burbn_barcelona,
        "com.facebook.katana" to R.drawable.ios26_facebook,
        "com.facebook.orca" to R.drawable.ios26_com_facebook_messenger,
        "com.discord" to R.drawable.ios26_com_hammerandchisel_discord,
        "com.twitter.android" to R.drawable.ios26_com_atebits_tweetie2,
        "com.reddit.frontpage" to R.drawable.ios26_com_reddit_reddit,
        "com.spotify.music" to R.drawable.ios26_com_spotify_client,
        "com.dropbox.android" to R.drawable.ios26_com_getdropbox_dropbox,
        "nz.mega.android" to R.drawable.ios26_mega,
        "com.github.android" to R.drawable.ios26_github_1,
        "com.adguard.android" to R.drawable.ios26_adguard,
        "com.adguard.android.contentblocker" to R.drawable.ios26_adguard,
        "com.zhiliaoapp.musically" to R.drawable.ios26_com_ss_iphone_ugc_ame,
        "com.ss.android.ugc.trill" to R.drawable.ios26_com_ss_iphone_ugc_ame,
    )

    /** The pack's drawable for [packageName], or `null` if the pack has no icon for it. */
    @DrawableRes
    fun drawableFor(packageName: String): Int? = byPackage[packageName]

    /** Everyday apps in the order an iPhone shows them first; others follow alphabetically. */
    private val homeOrder: List<String> = listOf(
        // Reference home screen, row by row: Facebook, Messenger, YouTube, TikTok / LINE, Spotify,
        // Instagram, Google / Photos, Clock, App Store, Camera / Pinterest, VN, ChatGPT, X.
        "com.facebook.katana", "com.facebook.orca", "com.google.android.youtube",
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "jp.naver.line.android", "com.spotify.music", "com.instagram.android",
        "com.google.android.googlequicksearchbox",
        "com.google.android.apps.photos", "com.google.android.gallery3d", "com.android.gallery3d",
        "com.sec.android.gallery3d", "com.miui.gallery",
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.android.vending",
        "com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera",
        "com.sec.android.app.camera", "com.mediatek.camera",
        "com.pinterest", "com.lemon.lvoverseas", "com.openai.chatgpt",
        "com.twitter.android", "com.x.android",
        "com.google.android.calendar", "com.android.calendar", "com.samsung.android.calendar",
        "com.google.android.apps.photos", "com.google.android.gallery3d", "com.android.gallery3d",
        "com.sec.android.gallery3d", "com.miui.gallery",
        "com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera",
        "com.sec.android.app.camera", "com.mediatek.camera",
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.google.android.gm", "com.android.email",
        "com.samsung.android.app.notes", "com.miui.notes",
        "com.google.android.contacts", "com.android.contacts", "com.samsung.android.app.contacts",
        "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator",
        "com.google.android.apps.nbu.files", "com.android.documentsui", "com.google.android.documentsui",
        "com.android.settings",
    )

    /** Sort key for the first-launch layout: lower comes first, `Int.MAX_VALUE` for apps without a rank. */
    fun homeRank(packageName: String): Int = homeOrder.indexOf(packageName).let { if (it < 0) Int.MAX_VALUE else it }

    /** Number of Android packages that have a pack icon. */
    val size: Int get() = byPackage.size

    /** The three bundled looks of the iOS pack. [id] is what Settings stores in `iconPackPackage`. */
    enum class Variant(val id: String, val title: String, val subtitle: String) {
        Light("hoisly:ios-light", "iOS Light", "Ikon iOS 26 terang, apa adanya"),
        Dark("hoisly:ios-dark", "iOS Dark", "Latar digelapkan, simbol tetap terang"),
        Liquid("hoisly:ios-liquid", "iOS Liquid Glass", "Kaca cair dengan shader liquid glass Hoisly");

        companion object {
            fun fromId(id: String?): Variant? = entries.firstOrNull { it.id == id }
        }
    }

    /** Renders the pack icon of [packageName] into a [sizePx] square, or `null` without a match or if decoding fails. */
    fun load(resources: Resources, packageName: String, sizePx: Int, variant: Variant = Variant.Light): ImageBitmap? {
        val id = drawableFor(packageName) ?: return null
        val options = BitmapFactory.Options().apply { inScaled = false }
        val source = BitmapFactory.decodeResource(resources, id, options) ?: return null
        val out = createBitmap(sizePx, sizePx)
        // A few source files are 1 to 5 px off square: fit inside, never stretch.
        val scale = sizePx.toFloat() / maxOf(source.width, source.height)
        val w = source.width * scale
        val h = source.height * scale
        val left = (sizePx - w) / 2f
        val top = (sizePx - h) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(out).drawBitmap(source, null, RectF(left, top, left + w, top + h), paint)
        source.recycle()
        when (variant) {
            Variant.Light -> Unit
            Variant.Dark -> toDark(out)
            Variant.Liquid -> toGlassTile(out)
        }
        return out.asImageBitmap()
    }

    // region Variants

    /** Turns an already rendered, mutable icon into the Liquid look (see [toGlassTile]). */
    fun glassify(image: ImageBitmap): ImageBitmap {
        val bitmap = image.asAndroidBitmap()
        if (bitmap.isMutable) toGlassTile(bitmap)
        return image
    }

    private class Backdrop(val luma: Float, val saturation: Float, val r: Float, val g: Float, val b: Float)

    /** Average colour of a thin ring near the icon's edge: what the artwork's backdrop looks like. */
    private fun sampleBackdrop(px: IntArray, w: Int, h: Int): Backdrop {
        val inset = (minOf(w, h) * 0.05f).toInt().coerceAtLeast(1)
        var n = 0
        var sr = 0f; var sg = 0f; var sb = 0f
        fun add(x: Int, y: Int) {
            val p = px[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
            if ((p ushr 24) < 200) return
            sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF; n++
        }
        val steps = 24
        for (i in 1 until steps) {
            val t = i / steps.toFloat()
            val x = (t * (w - 1)).toInt()
            val y = (t * (h - 1)).toInt()
            add(x, inset * 3); add(x, h - 1 - inset * 3)
            add(inset * 3, y); add(w - 1 - inset * 3, y)
        }
        if (n == 0) return Backdrop(0.5f, 1f, 128f, 128f, 128f)
        val r = sr / n; val g = sg / n; val b = sb / n
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        return Backdrop(luma, if (mx <= 0f) 0f else (mx - mn) / mx, r, g, b)
    }

    /**
     * Dark look: a light backdrop (Calendar, Gmail, ...) is inverted so the glyph turns bright
     * on near-black; a coloured backdrop is darkened and its white glyph is kept. Pixels blend
     * smoothly between the two by saturation, so antialiased edges stay clean.
     */
    private fun toDark(bitmap: Bitmap) {
        val w = bitmap.width; val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val bg = sampleBackdrop(px, w, h)
        val lightBackdrop = bg.luma > 0.78f && bg.saturation < 0.16f
        for (i in px.indices) {
            val p = px[i]
            val a = p ushr 24
            if (a == 0) continue
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            val mx = maxOf(r, g, b); val mn = minOf(r, g, b)
            val sat = if (mx <= 0f) 0f else (mx - mn) / mx
            val neutral = ((0.30f - sat) / 0.18f).coerceIn(0f, 1f)
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
            var or: Float; var og: Float; var ob: Float
            if (lightBackdrop) {
                // Neutral pixels flip (white plate to near-black, black glyph to white); colour stays.
                val flipped = (1f - luma) * 0.90f + 0.05f
                or = r + (flipped - r) * neutral
                og = g + (flipped - g) * neutral
                ob = b + (flipped - b) * neutral
            } else {
                // Colour is darkened; neutral (white) glyph pixels keep their brightness.
                val k = 0.34f
                or = r * k + (r - r * k) * neutral
                og = g * k + (g - g * k) * neutral
                ob = b * k + (b - b * k) * neutral
            }
            px[i] = (a shl 24) or
                ((or.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 16) or
                ((og.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 8) or
                (ob.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    /**
     * Liquid look: the artwork's backdrop becomes a see-through, tinted layer and only the glyph
     * stays opaque. The home screen draws Hoisly's Liquid Glass shader under this bitmap
     * (see [com.hoisly.launcher.ui.icon.AppIconImage]), so the wallpaper refracts through the tile.
     * The glyph is told from the backdrop by its distance to the backdrop colour of the same row.
     */
    private fun toGlassTile(bitmap: Bitmap) {
        val w = bitmap.width; val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val bg = sampleBackdrop(px, w, h)
        val edge = (w * 0.07f).toInt().coerceIn(1, w / 4)
        // Tile tint: the backdrop colour, a little more saturated, laid over the glass.
        val tintR = bg.r / 255f; val tintG = bg.g / 255f; val tintB = bg.b / 255f
        val tileAlpha = 0.46f
        for (y in 0 until h) {
            // Backdrop colour of this row: left and right edge, blended across the row.
            fun rowAvg(x0: Int, x1: Int): FloatArray {
                var sr = 0f; var sg = 0f; var sb = 0f; var n = 0
                for (x in x0 until x1) {
                    val p = px[y * w + x]
                    if ((p ushr 24) < 200) continue
                    sr += (p shr 16) and 0xFF; sg += (p shr 8) and 0xFF; sb += p and 0xFF; n++
                }
                return if (n == 0) floatArrayOf(bg.r, bg.g, bg.b) else floatArrayOf(sr / n, sg / n, sb / n)
            }
            val left = rowAvg(edge, edge * 2)
            val right = rowAvg(w - edge * 2, w - edge)
            for (x in 0 until w) {
                val i = y * w + x
                val p = px[i]
                val a = (p ushr 24) / 255f
                if (a <= 0f) continue
                val t = x / (w - 1f)
                val br = left[0] + (right[0] - left[0]) * t
                val bgc = left[1] + (right[1] - left[1]) * t
                val bb = left[2] + (right[2] - left[2]) * t
                val pr = ((p shr 16) and 0xFF).toFloat()
                val pg = ((p shr 8) and 0xFF).toFloat()
                val pb = (p and 0xFF).toFloat()
                val dist = maxOf(kotlin.math.abs(pr - br), kotlin.math.abs(pg - bgc), kotlin.math.abs(pb - bb)) / 255f
                val glyph = ((dist - 0.10f) / 0.22f).coerceIn(0f, 1f)
                val ta = tileAlpha * a
                val ga = glyph * a
                val outA = ga + ta * (1f - ga)
                if (outA <= 0f) { px[i] = 0; continue }
                val or = (pr / 255f * ga + tintR * ta * (1f - ga)) / outA
                val og = (pg / 255f * ga + tintG * ta * (1f - ga)) / outA
                val ob = (pb / 255f * ga + tintB * ta * (1f - ga)) / outA
                px[i] = ((outA * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or
                    ((or.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 16) or
                    ((og.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 8) or
                    (ob.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            }
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
    }

    // endregion
}
