package com.hoisly.launcher.ui.icon

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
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
        // Fixed Home Screen icons (HomeSlot).
        "hoisly.slot.facetime" to R.drawable.ios26_com_apple_facetime,
        "hoisly.slot.email" to R.drawable.ios26_com_apple_mobilemail,
        "hoisly.slot.photo" to R.drawable.ios26_com_apple_mobileslideshow,
        "hoisly.slot.clock" to R.drawable.ios26_com_apple_mobiletimer,
        "hoisly.slot.camera" to R.drawable.ios26_com_apple_camera,
        "hoisly.slot.calculator" to R.drawable.ios26_com_apple_calculator,
        "hoisly.slot.notes" to R.drawable.ios26_com_apple_mobilenotes,
        "hoisly.slot.maps" to R.drawable.ios26_com_apple_maps,
        "hoisly.slot.tv" to R.drawable.hoisly_tv,
        "hoisly.slot.calendar" to R.drawable.hoisly_calendar,
        "hoisly.slot.reminder" to R.drawable.hoisly_reminders,
        "hoisly.slot.store" to R.drawable.ios26_com_apple_appstore,
        "hoisly.slot.health" to R.drawable.ios26_com_apple_health,
        "hoisly.slot.wallet" to R.drawable.hoisly_wallet,
        "hoisly.slot.podcast" to R.drawable.ios26_com_apple_podcasts,
        "hoisly.slot.phone" to R.drawable.ios26_com_apple_mobilephone,
        "hoisly.slot.safari" to R.drawable.ios26_com_apple_mobilesafari,
        "hoisly.slot.messages" to R.drawable.ios26_com_apple_mobilesms,
        "hoisly.slot.pinterest" to R.drawable.hoisly_pinterest,
        "hoisly.slot.music" to R.drawable.ios26_com_apple_music,
        "com.transsion.music" to R.drawable.ios26_com_apple_music,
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

    /** Apps that stay in full colour while a glass look is selected, with the art they use. */
    private val colored: Map<String, Int> = mapOf(
        "com.arlosoft.macrodroid" to R.drawable.ios26_com_apple_shortcuts,
        "com.google.android.apps.podcasts" to R.drawable.ios26_com_apple_podcasts,
        "com.spotify.music" to R.drawable.ios26_com_apple_podcasts,
        "com.google.android.apps.magazines" to R.drawable.ios26_com_apple_news,
        "com.google.android.apps.translate" to R.drawable.ios26_com_apple_translate,
        "com.oplus.camera" to R.drawable.ios26_com_apple_camera,
        "com.oppo.camera" to R.drawable.ios26_com_apple_camera,
        "com.transsion.camera" to R.drawable.ios26_com_apple_camera,
        "com.coloros.alarmclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.oneplus.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.android.BBKClock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.transsion.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.coloros.calculator" to R.drawable.ios26_com_apple_calculator,
        "com.android.bbkcalculator" to R.drawable.ios26_com_apple_calculator,
        "com.transsion.calculator" to R.drawable.ios26_com_apple_calculator,
        "com.coloros.note" to R.drawable.ios26_com_apple_mobilenotes,
        "com.oneplus.note" to R.drawable.ios26_com_apple_mobilenotes,
        "com.android.notes" to R.drawable.ios26_com_apple_mobilenotes,
        "com.pinterest" to R.drawable.hoisly_pinterest,
        "com.google.android.calendar" to R.drawable.hoisly_calendar,
        "com.samsung.android.calendar" to R.drawable.hoisly_calendar,
        "com.android.calendar" to R.drawable.hoisly_calendar,
        "com.google.android.apps.tasks" to R.drawable.hoisly_reminders,
        "com.samsung.android.app.reminder" to R.drawable.hoisly_reminders,
        "com.google.android.gm" to R.drawable.ios26_com_apple_mobilemail,
        "com.samsung.android.email.provider" to R.drawable.ios26_com_apple_mobilemail,
        "com.android.email" to R.drawable.ios26_com_apple_mobilemail,
        "com.google.android.apps.photos" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.sec.android.gallery3d" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.miui.gallery" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.android.gallery3d" to R.drawable.ios26_com_apple_mobileslideshow,
        "com.android.camera" to R.drawable.ios26_com_apple_camera,
        "com.android.camera2" to R.drawable.ios26_com_apple_camera,
        "com.google.android.GoogleCamera" to R.drawable.ios26_com_apple_camera,
        "com.sec.android.app.camera" to R.drawable.ios26_com_apple_camera,
        "com.mediatek.camera" to R.drawable.ios26_com_apple_camera,
        "com.google.android.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.sec.android.app.clockpackage" to R.drawable.ios26_com_apple_mobiletimer,
        "com.android.deskclock" to R.drawable.ios26_com_apple_mobiletimer,
        "com.sec.android.app.shealth" to R.drawable.ios26_com_apple_health,
        "com.google.android.apps.fitness" to R.drawable.ios26_com_apple_health,
        "com.mi.health" to R.drawable.ios26_com_apple_health,
        "com.google.android.apps.walletnfcrel" to R.drawable.hoisly_wallet,
        "com.samsung.android.spay" to R.drawable.hoisly_wallet,
        "com.android.chrome" to R.drawable.ios26_com_apple_mobilesafari,
        "com.sec.android.app.sbrowser" to R.drawable.ios26_com_apple_mobilesafari,
        "com.mi.globalbrowser" to R.drawable.ios26_com_apple_mobilesafari,
        "com.google.android.apps.messaging" to R.drawable.ios26_com_apple_mobilesms,
        "com.samsung.android.messaging" to R.drawable.ios26_com_apple_mobilesms,
        "com.android.mms" to R.drawable.ios26_com_apple_mobilesms,
    )

    fun staysColored(packageName: String): Boolean = packageName in colored || packageName in setOf("com.pinterest", "com.google.android.apps.tasks", "com.samsung.android.app.reminder")

    /** The pack's drawable for [packageName], or `null` if the pack has no icon for it. */
    @DrawableRes
    fun drawableFor(packageName: String): Int? = colored[packageName] ?: byPackage[packageName]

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

    /**
     * The one bundled look: every glyph in a single white, no coloured backdrop, on a see-through
     * liquid-glass tile that follows the user's wallpaper. [id] is what Settings stores in
     * `iconPackPackage`; the old iOS Light / Dark / Liquid ids still resolve to it.
     */
    enum class Variant(val id: String, val title: String, val subtitle: String) {
        White("hoisly:ios-white", "Hoisly White Glass", "Satu warna putih, latar transparan mengikuti wallpaper"),
        Frosted("hoisly:ios-frosted", "Hoisly 2 · Frosted", "Satu warna putih, kaca frosted berwarna sesuai wallpaper, semua ikon berubah");

        /** Both bundled looks draw a single-colour glyph; only the tile under it differs. */
        val monochrome: Boolean get() = true

        companion object {
            private val legacy = setOf("hoisly:ios-light", "hoisly:ios-dark", "hoisly:ios-liquid")
            fun fromId(id: String?): Variant? = when {
                id == null -> null
                id == White.id || id in legacy -> White
                id == Frosted.id -> Frosted
                else -> null
            }
        }
    }

    /** Renders the pack icon of [packageName] into a [sizePx] square, or `null` without a match or if decoding fails. */
    fun load(resources: Resources, packageName: String, sizePx: Int, variant: Variant? = null): ImageBitmap? {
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
        if (variant != null) {
            val calendar = id == R.drawable.ios26_com_apple_mobilecal
            val flower = id == R.drawable.ios26_com_apple_mobileslideshow || id == R.drawable.ios26_com_google_photos
            val fullArt = toWhite(out, flat = variant == Variant.Frosted, solid = !flower)
            if (!calendar) normalizeGlyph(out, if (fullArt) FULL_ART_FRACTION else GLYPH_FRACTION)
            if (calendar) drawCalendarDate(out)
        }
        return out.asImageBitmap()
    }

    // region Variants

    /** Turns an already rendered, mutable icon into the single-white look (see [toWhite]). */
    fun whiten(image: ImageBitmap, variant: Variant = Variant.White): ImageBitmap {
        val bitmap = image.asAndroidBitmap()
        if (bitmap.isMutable) {
            val fullArt = toWhite(bitmap, flat = variant == Variant.Frosted)
            normalizeGlyph(bitmap, if (fullArt) FULL_ART_FRACTION else GLYPH_FRACTION)
        }
        return image
    }

    /** Share of the tile a glyph's longest side fills, so a thin phone and a wide logo look equally big. */
    private const val GLYPH_FRACTION = 0.56f
    /** Full-art icons (Maps, photos) have no separate glyph: they get a bit more room. */
    private const val FULL_ART_FRACTION = 0.64f

    /**
     * Makes every glyph the same optical size: the visible part (alpha above a threshold) is cropped,
     * scaled so its longest side is [fraction] of the tile and centred. Fixes "some icons big, some
     * small": the artwork and Android adaptive icons all leave different margins around the glyph.
     */
    private fun normalizeGlyph(bitmap: Bitmap, fraction: Float) {
        val w = bitmap.width; val h = bitmap.height
        if (w < 8 || h < 8) return
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((px[y * w + x] ushr 24) < 40) continue
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        if (maxX < minX || maxY < minY) return
        val gw = maxX - minX + 1
        val gh = maxY - minY + 1
        val scale = (w * fraction) / maxOf(gw, gh)
        val dw = gw * scale
        val dh = gh * scale
        val left = (w - dw) / 2f
        val top = (h - dh) / 2f
        val crop = Bitmap.createBitmap(bitmap, minX, minY, gw, gh)
        bitmap.eraseColor(0)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(bitmap).drawBitmap(crop, null, RectF(left, top, left + dw, top + dh), paint)
        crop.recycle()
    }

    /**
     * White look: the artwork's coloured backdrop is dropped (fully transparent) and only the glyph
     * is kept, painted white on a see-through tile. The home screen draws Hoisly's liquid-glass
     * shader under the bitmap (see AppIconImage), so the wallpaper shows through the tile.
     *
     * The glyph is told from the plate by fitting a smooth colour surface (quadratic in x and y,
     * robust least squares that ignores the glyph) to the plate, then measuring how far each pixel
     * is from that surface. Unlike a per-row comparison this never leaves horizontal streaks where
     * a glyph touches the edge. The glyph keeps a little of its own light/dark detail (lens ring,
     * envelope flap, calculator keys) so it reads as carved glass instead of a flat blob.
     * Full-art icons (almost every pixel differs from a plain plate, e.g. Maps) use luminance.
     */
    private fun toWhite(bitmap: Bitmap, flat: Boolean = false, solid: Boolean = true): Boolean {
        val w = bitmap.width; val h = bitmap.height
        if (w < 8 || h < 8) return false
        val n = w * h
        val px = IntArray(n)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val alpha = FloatArray(n) { (px[it] ushr 24) / 255f }
        val chan = Array(3) { c -> FloatArray(n) { ((px[it] shr (16 - 8 * c)) and 0xFF) / 255f } }
        val lum = FloatArray(n) { 0.2126f * chan[0][it] + 0.7152f * chan[1][it] + 0.0722f * chan[2][it] }

        // Plate sample: opaque pixels in a thin band inside the squircle's edge (the glyph rarely reaches it).
        val rowFirst = IntArray(h) { -1 }; val rowLast = IntArray(h) { -1 }
        val colFirst = IntArray(w) { -1 }; val colLast = IntArray(w) { -1 }
        for (y in 0 until h) for (x in 0 until w) {
            if (alpha[y * w + x] <= 0.95f) continue
            if (rowFirst[y] < 0) rowFirst[y] = x
            rowLast[y] = x
            if (colFirst[x] < 0) colFirst[x] = y
            colLast[x] = y
        }
        val reach = minOf(w, h) * 0.10f
        val inlier = BooleanArray(n)
        var opaque = 0
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (alpha[i] <= 0.95f) continue
            opaque++
            val d = minOf(minOf(x - rowFirst[y], rowLast[y] - x), minOf(y - colFirst[x], colLast[x] - y))
            inlier[i] = d >= 2 && d <= reach
        }
        if (opaque < 30) return false

        val xn = FloatArray(w) { it / (w - 1f) * 2f - 1f }
        val yn = FloatArray(h) { it / (h - 1f) * 2f - 1f }
        val coef = Array(3) { DoubleArray(SURFACE_TERMS) }
        val term = DoubleArray(SURFACE_TERMS)
        val residual = FloatArray(n)
        repeat(4) {
            var used = 0
            for (i in 0 until n) if (alpha[i] > 0.95f && inlier[i]) used++
            val useAll = used < 30
            val ata = Array(SURFACE_TERMS) { DoubleArray(SURFACE_TERMS) }
            val atb = Array(3) { DoubleArray(SURFACE_TERMS) }
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (alpha[i] <= 0.95f || !(useAll || inlier[i])) continue
                surfaceTerms(xn[x], yn[y], term)
                for (a in 0 until SURFACE_TERMS) {
                    for (b in 0 until SURFACE_TERMS) ata[a][b] += term[a] * term[b]
                    for (c in 0 until 3) atb[c][a] += term[a] * chan[c][i]
                }
            }
            for (a in 0 until SURFACE_TERMS) ata[a][a] += 1e-6
            for (c in 0 until 3) {
                val solved = solveLinear(ata, atb[c])
                if (solved != null) solved.copyInto(coef[c])
                else { coef[c].fill(0.0); coef[c][0] = atb[c][0] / maxOf(ata[0][0], 1.0) }
            }
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (alpha[i] <= 0.95f) continue
                surfaceTerms(xn[x], yn[y], term)
                var worst = 0f
                for (c in 0 until 3) {
                    var m = 0.0
                    for (a in 0 until SURFACE_TERMS) m += coef[c][a] * term[a]
                    worst = maxOf(worst, kotlin.math.abs(chan[c][i] - m.toFloat()))
                }
                residual[i] = worst
                inlier[i] = worst < 0.08f
            }
        }

        var strong = 0
        for (i in 0 until n) if (alpha[i] > 0.95f && residual[i] > 0.18f) strong++
        val fullArt = strong.toFloat() / opaque > 0.62f

        var glyph = FloatArray(n)
        for (i in 0 until n) {
            val a = alpha[i]
            if (a <= 0f) continue
            glyph[i] = (if (fullArt) ((lum[i] - 0.12f) / 0.65f) else ((residual[i] - 0.10f) / 0.16f)).coerceIn(0f, 1f) * a
        }
        // Remove speckle and the stair-stepping of the colour threshold, then restore the contrast.
        glyph = smooth121(glyph, w, h)
        for (i in 0 until n) glyph[i] = ((glyph[i] - 0.08f) / 0.84f).coerceIn(0f, 1f) * alpha[i]

        // A little of the artwork's own light/dark detail stays in the glyph.
        val r = maxOf(2, w / 32)
        val weighted = boxBlur(boxBlur(FloatArray(n) { lum[it] * glyph[it] }, w, h, r), w, h, r)
        val weights = boxBlur(boxBlur(glyph, w, h, r), w, h, r)
        for (i in 0 until n) {
            val g = glyph[i]
            val out = if (g <= 0f) 0f else {
                if (flat || (GLYPH_SOLID && solid)) {
                    // One colour only: no light/dark detail left in the glyph, just a clean white shape.
                    ((g - 0.12f) / 0.55f).coerceIn(0f, 1f)
                } else {
                    val local = weighted[i] / (weights[i] + 1e-4f)
                    val detail = (0.88f + (lum[i] - local) * 2.2f).coerceIn(0.55f, 1f)
                    (g * detail * 1.1f).coerceIn(0f, 1f)
                }
            }
            px[i] = ((out * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or 0x00FFFFFF
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h)
        return fullArt
    }

    private const val SURFACE_TERMS = 6
    /** Glyph putih solid tanpa bayangan gradasi, seperti iOS. */
    private const val GLYPH_SOLID = true

    private fun surfaceTerms(x: Float, y: Float, out: DoubleArray) {
        out[0] = 1.0; out[1] = x.toDouble(); out[2] = y.toDouble()
        out[3] = (x * y).toDouble(); out[4] = (x * x).toDouble(); out[5] = (y * y).toDouble()
    }

    /** Gauss elimination with partial pivoting; `null` when the system is singular. */
    private fun solveLinear(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val m = b.size
        val mat = Array(m) { a[it].copyOf() }
        val rhs = b.copyOf()
        for (col in 0 until m) {
            var pivot = col
            for (row in col + 1 until m) if (kotlin.math.abs(mat[row][col]) > kotlin.math.abs(mat[pivot][col])) pivot = row
            if (kotlin.math.abs(mat[pivot][col]) < 1e-12) return null
            if (pivot != col) {
                val t = mat[pivot]; mat[pivot] = mat[col]; mat[col] = t
                val u = rhs[pivot]; rhs[pivot] = rhs[col]; rhs[col] = u
            }
            for (row in col + 1 until m) {
                val k = mat[row][col] / mat[col][col]
                for (c in col until m) mat[row][c] -= k * mat[col][c]
                rhs[row] -= k * rhs[col]
            }
        }
        val out = DoubleArray(m)
        for (row in m - 1 downTo 0) {
            var s = rhs[row]
            for (c in row + 1 until m) s -= mat[row][c] * out[c]
            out[row] = s / mat[row][row]
        }
        return out
    }

    /** 3 x 3 binomial blur (1-2-1 in both directions). */
    private fun smooth121(src: FloatArray, w: Int, h: Int): FloatArray {
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        for (y in 0 until h) for (x in 0 until w) {
            val row = y * w
            tmp[row + x] = (src[row + maxOf(x - 1, 0)] + 2f * src[row + x] + src[row + minOf(x + 1, w - 1)]) / 4f
        }
        for (y in 0 until h) for (x in 0 until w) {
            out[y * w + x] = (tmp[maxOf(y - 1, 0) * w + x] + 2f * tmp[y * w + x] + tmp[minOf(y + 1, h - 1) * w + x]) / 4f
        }
        return out
    }

    /** Box blur of radius [r] (edge pixels repeated). */
    private fun boxBlur(src: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(src.size)
        val out = FloatArray(src.size)
        val win = (2 * r + 1).toFloat()
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (i in -r..r) sum += src[row + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum / win
                sum += src[row + minOf(x + r + 1, w - 1)] - src[row + maxOf(x - r, 0)]
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (i in -r..r) sum += tmp[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / win
                sum += tmp[minOf(y + r + 1, h - 1) * w + x] - tmp[maxOf(y - r, 0) * w + x]
            }
        }
        return out
    }

    /**
     * The Calendar tile of the pack is an empty plate, so the White look prints today's weekday and
     * date on it, like the real iOS icon (white, thin numerals).
     */
    private fun drawCalendarDate(bitmap: Bitmap) {
        val s = bitmap.width.toFloat()
        val now = java.util.Calendar.getInstance()
        val locale = java.util.Locale.getDefault()
        val weekday = java.text.SimpleDateFormat("EEE", locale).format(now.time).uppercase(locale).trimEnd('.')
        val day = now.get(java.util.Calendar.DAY_OF_MONTH).toString()
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
        }
        paint.typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.tann()
        paint.textSize = s * 0.15f
        paint.alpha = 215
        canvas.drawText(weekday, s / 2f, s * 0.33f, paint)
        paint.typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.tann()
        paint.textSize = s * 0.56f
        paint.alpha = 255
        canvas.drawText(day, s / 2f, s * 0.80f, paint)
    }

    // endregion
}
