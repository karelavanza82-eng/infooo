package com.hoisly.launcher.ui.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap

/**
 * v139: two bundled icon packs drawn entirely in code (no PNG files): "Cute" (pastel, for girls) and "Cool" (bold, dark, for boys).
 * Every icon is a soft squircle tile with a white glyph. Apps that are not in [glyphByPackage] keep their own icon (the loader falls back),
 * so a wrong icon is never shown.
 */
object CuteIconPack {
    enum class Theme(val id: String, val title: String, val subtitle: String) {
        Girl("hoisly:cute-girl", "Hoisly Cute · Cewek", "Pastel manis, ada kilau kecil, bentuk lembut"),
        Boy("hoisly:cute-boy", "Hoisly Cool · Cowok", "Warna tegas dan gelap, glyph tebal, kesan keren");

        companion object {
            fun fromId(id: String?): Theme? = values().firstOrNull { it.id == id }
        }
    }

    private enum class Glyph {
        PHONE, CONTACTS, CHAT, CAMERA, GALLERY, CLOCK, CALENDAR, CALCULATOR, SETTINGS, MAIL, NOTES, MUSIC, MAPS, BROWSER,
        WHATSAPP, INSTAGRAM, YOUTUBE, TELEGRAM, TIKTOK, STORE, FILES, WEATHER,
    }

    private val glyphByPackage: Map<String, Glyph> = buildMap {
        fun add(g: Glyph, vararg pkgs: String) = pkgs.forEach { put(it, g) }
        add(Glyph.PHONE, "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer", "com.android.phone", "com.transsion.dialer")
        add(Glyph.CONTACTS, "com.google.android.contacts", "com.android.contacts", "com.samsung.android.app.contacts", "com.transsion.contacts")
        add(Glyph.CHAT, "com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging", "com.transsion.message")
        add(Glyph.CAMERA, "com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.mediatek.camera", "com.transsion.camera")
        add(Glyph.GALLERY, "com.google.android.gallery3d", "com.android.gallery3d", "com.sec.android.gallery3d", "com.miui.gallery", "com.google.android.apps.photos", "com.transsion.gallery")
        add(Glyph.CLOCK, "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage", "com.transsion.deskclock")
        add(Glyph.CALENDAR, "com.google.android.calendar", "com.android.calendar", "com.samsung.android.calendar")
        add(Glyph.CALCULATOR, "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator", "com.transsion.calculator")
        add(Glyph.SETTINGS, "com.android.settings", "com.samsung.android.settings")
        add(Glyph.MAIL, "com.google.android.gm", "com.android.email", "com.samsung.android.email.provider")
        add(Glyph.NOTES, "com.samsung.android.app.notes", "com.miui.notes", "com.google.android.keep")
        add(Glyph.MUSIC, "com.spotify.music", "com.google.android.apps.youtube.music", "com.google.android.music", "com.samsung.android.app.music", "com.android.music")
        add(Glyph.MAPS, "com.google.android.apps.maps")
        add(Glyph.BROWSER, "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.opera.browser", "com.android.browser")
        add(Glyph.WHATSAPP, "com.whatsapp", "com.whatsapp.w4b")
        add(Glyph.INSTAGRAM, "com.instagram.android")
        add(Glyph.YOUTUBE, "com.google.android.youtube")
        add(Glyph.TELEGRAM, "org.telegram.messenger", "org.thunderdog.challegram")
        add(Glyph.TIKTOK, "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
        add(Glyph.STORE, "com.android.vending")
        add(Glyph.FILES, "com.google.android.apps.nbu.files", "com.android.documentsui", "com.sec.android.app.myfiles", "com.mi.android.globalFileexplorer")
        add(Glyph.WEATHER, "com.google.android.apps.weather", "com.sec.android.daemonapp", "com.miui.weather2")
    }

    /** Whether [packageName] has art in the pack (the others keep their own icon). */
    fun has(packageName: String): Boolean = glyphByPackage.containsKey(packageName)

    /** Draws the icon of [packageName], or null when the pack has none for it. */
    fun render(packageName: String, sizePx: Int, theme: Theme): ImageBitmap? {
        val glyph = glyphByPackage[packageName] ?: return null
        return runCatching { draw(glyph, sizePx.coerceAtLeast(16), theme).asImageBitmap() }.getOrNull()
    }

    private fun c(hex: Long) = hex.toInt() or (0xFF shl 24)

    /** Top-left / bottom-right colour of the tile. */
    private fun colors(g: Glyph, t: Theme): Pair<Int, Int> {
        val girl = t == Theme.Girl
        val p: Pair<Long, Long> = when (g) {
            Glyph.PHONE -> if (girl) 0x9BE8B5L to 0x4FD08AL else 0x34C759L to 0x0E8F3AL
            Glyph.CONTACTS -> if (girl) 0xFFD1A6L to 0xFF9F7AL else 0xFF9F0AL to 0xC26A00L
            Glyph.CHAT -> if (girl) 0x8FF0C4L to 0x4FD6A0L else 0x30D158L to 0x0C8F36L
            Glyph.CAMERA -> if (girl) 0xD9D3F5L to 0xA79BE0L else 0x4A4A52L to 0x1C1C21L
            Glyph.GALLERY -> if (girl) 0xFFD6E8L to 0xFF9AC8L else 0x5E5CE6L to 0x2B2A9EL
            Glyph.CLOCK -> if (girl) 0xFFE6A7L to 0xFFC857L else 0x2C2C34L to 0x0E0E12L
            Glyph.CALENDAR -> if (girl) 0xFF9AA8L to 0xFF6B86L else 0xFF453AL to 0xB0150CL
            Glyph.CALCULATOR -> if (girl) 0xC9C4E8L to 0x9C93CCL else 0x3A3A40L to 0x17171BL
            Glyph.SETTINGS -> if (girl) 0xD5D5E5L to 0xA9A9C4L else 0x6A6A75L to 0x2E2E36L
            Glyph.MAIL -> if (girl) 0x9AD0FFL to 0x6AA7FFL else 0x0A84FFL to 0x0346A8L
            Glyph.NOTES -> if (girl) 0xFFF1A6L to 0xFFD966L else 0xFFD60AL to 0xB38F00L
            Glyph.MUSIC -> if (girl) 0xFFA6C9L to 0xFF6FA0L else 0xFF375FL to 0xA3102CL
            Glyph.MAPS -> if (girl) 0xB6F0C8L to 0x7FD9A0L else 0x30B0C7L to 0x0B6579L
            Glyph.BROWSER -> if (girl) 0xA6D8FFL to 0x7FB6FFL else 0x0A84FFL to 0x0A3F9EL
            Glyph.WHATSAPP -> if (girl) 0x8FEAAEL to 0x44D07AL else 0x25D366L to 0x0B7A38L
            Glyph.INSTAGRAM -> if (girl) 0xFFB3D9L to 0xC58BFFL else 0x7B3FE4L to 0xE0245EL
            Glyph.YOUTUBE -> if (girl) 0xFFA3A3L to 0xFF5C5CL else 0xFF3B30L to 0x9C0F08L
            Glyph.TELEGRAM -> if (girl) 0x9FDCFFL to 0x5BB8F5L else 0x2AABEEL to 0x0B6FA8L
            Glyph.TIKTOK -> if (girl) 0xFF9BD2L to 0x7CE3F5L else 0x2D2D35L to 0x000000L
            Glyph.STORE -> if (girl) 0xBFE9FFL to 0x8FD9B0L else 0x0A84FFL to 0x00A66BL
            Glyph.FILES -> if (girl) 0xFFE0A8L to 0xFFB066L else 0x0A84FFL to 0x0647A5L
            Glyph.WEATHER -> if (girl) 0xB5E3FFL to 0x7FC4FFL else 0x4AA3FFL to 0x1E5FD6L
        }
        return c(p.first) to c(p.second)
    }

    private fun draw(g: Glyph, s: Int, theme: Theme): Bitmap {
        val bmp = createBitmap(s, s)
        val cv = Canvas(bmp)
        val size = s.toFloat()
        val (c1, c2) = colors(g, theme)
        val cut = ColorUtils.blendARGB(c1, c2, 0.5f)
        val radius = size * 0.225f
        val tileRect = RectF(0f, 0f, size, size)
        cv.drawRoundRect(tileRect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, size, size, c1, c2, Shader.TileMode.CLAMP) })
        // Soft gloss on the upper half, kept inside the rounded tile.
        cv.save()
        cv.clipPath(Path().apply { addRoundRect(tileRect, radius, radius, Path.Direction.CW) })
        cv.drawRect(0f, 0f, size, size * 0.5f, Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, size * 0.5f, if (theme == Theme.Girl) 0x66FFFFFF else 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        cv.restore()
        if (theme == Theme.Boy) {
            cv.drawRoundRect(RectF(size * 0.012f, size * 0.012f, size * 0.988f, size * 0.988f), radius, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = size * 0.014f; color = 0x33FFFFFF })
        }

        cv.save()
        cv.scale(size / 100f, size / 100f)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cut }
        val holeLine = Paint(line).apply { color = cut }
        fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float, p: Paint = white) = cv.drawRoundRect(RectF(l, t, r, b), rad, rad, p)
        fun poly(p: Paint, vararg pts: Float) {
            val path = Path().apply {
                moveTo(pts[0], pts[1]); var i = 2
                while (i < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
                close()
            }
            cv.drawPath(path, p)
        }
        fun handset(dx: Float, dy: Float, k: Float, ink: Paint, inkLine: Paint) {
            cv.save(); cv.translate(dx, dy); cv.scale(k, k)
            inkLine.strokeWidth = 16f
            cv.drawPath(Path().apply { moveTo(30f, 32f); cubicTo(30f, 56f, 44f, 70f, 68f, 70f) }, inkLine)
            cv.drawCircle(30f, 32f, 11f, ink); cv.drawCircle(68f, 70f, 11f, ink)
            cv.restore()
        }

        when (g) {
            Glyph.PHONE -> handset(0f, 0f, 1f, white, line)
            Glyph.CONTACTS -> { cv.drawCircle(50f, 38f, 13f, white); cv.drawArc(RectF(28f, 56f, 72f, 100f), 180f, 180f, true, white) }
            Glyph.CHAT -> { rr(22f, 26f, 78f, 64f, 15f); poly(white, 34f, 58f, 32f, 78f, 54f, 62f) }
            Glyph.CAMERA -> {
                rr(36f, 24f, 64f, 40f, 6f); rr(20f, 32f, 80f, 74f, 11f)
                cv.drawCircle(50f, 54f, 14f, hole); cv.drawCircle(50f, 54f, 8f, white)
            }
            Glyph.GALLERY -> {
                line.strokeWidth = 6f; cv.drawRoundRect(RectF(24f, 26f, 76f, 74f), 10f, 10f, line)
                cv.drawCircle(40f, 42f, 6f, white); poly(white, 28f, 70f, 46f, 50f, 58f, 63f, 66f, 55f, 74f, 70f)
            }
            Glyph.CLOCK -> {
                line.strokeWidth = 7f; cv.drawCircle(50f, 50f, 26f, line)
                line.strokeWidth = 6f; cv.drawLine(50f, 50f, 50f, 33f, line); cv.drawLine(50f, 50f, 63f, 57f, line)
            }
            Glyph.CALENDAR -> {
                rr(22f, 28f, 78f, 80f, 11f)
                line.strokeWidth = 6f; cv.drawLine(37f, 20f, 37f, 34f, line); cv.drawLine(63f, 20f, 63f, 34f, line)
                val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH).toString()
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c2; textAlign = Paint.Align.CENTER; textSize = 36f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
                cv.drawText(day, 50f, 68f, tp)
            }
            Glyph.CALCULATOR -> {
                rr(26f, 22f, 74f, 40f, 6f)
                for (r in 0..1) for (col in 0..2) rr(26f + col * 17f, 48f + r * 16f, 40f + col * 17f, 60f + r * 16f, 4f)
            }
            Glyph.SETTINGS -> {
                for (i in 0 until 8) { cv.save(); cv.rotate(i * 45f, 50f, 50f); rr(44f, 20f, 56f, 34f, 3f); cv.restore() }
                cv.drawCircle(50f, 50f, 22f, white); cv.drawCircle(50f, 50f, 9f, hole)
            }
            Glyph.MAIL -> {
                rr(20f, 30f, 80f, 72f, 9f)
                holeLine.strokeWidth = 4.5f
                cv.drawPath(Path().apply { moveTo(24f, 36f); lineTo(50f, 56f); lineTo(76f, 36f) }, holeLine)
            }
            Glyph.NOTES -> {
                rr(27f, 20f, 73f, 80f, 9f)
                holeLine.strokeWidth = 4f
                for (y in listOf(38f, 50f, 62f)) cv.drawLine(36f, y, 64f, y, holeLine)
            }
            Glyph.MUSIC -> {
                cv.drawCircle(38f, 70f, 9f, white); cv.drawCircle(66f, 64f, 9f, white)
                line.strokeWidth = 5f; cv.drawLine(46f, 70f, 46f, 33f, line); cv.drawLine(74f, 64f, 74f, 27f, line)
                poly(white, 46f, 33f, 74f, 27f, 74f, 38f, 46f, 44f)
            }
            Glyph.MAPS -> {
                cv.drawCircle(50f, 42f, 19f, white); poly(white, 34f, 52f, 66f, 52f, 50f, 80f); cv.drawCircle(50f, 42f, 7f, hole)
            }
            Glyph.BROWSER -> {
                line.strokeWidth = 5.5f; cv.drawCircle(50f, 50f, 27f, line)
                cv.drawOval(RectF(38f, 23f, 62f, 77f), line); cv.drawLine(23f, 50f, 77f, 50f, line)
            }
            Glyph.WHATSAPP -> {
                cv.drawCircle(50f, 47f, 28f, white); poly(white, 26f, 66f, 22f, 82f, 40f, 72f)
                handset(33f, 30f, 0.34f, hole, holeLine)
            }
            Glyph.INSTAGRAM -> {
                line.strokeWidth = 6.5f; cv.drawRoundRect(RectF(25f, 25f, 75f, 75f), 19f, 19f, line)
                cv.drawCircle(50f, 50f, 12f, line); cv.drawCircle(66f, 34f, 4f, white)
            }
            Glyph.YOUTUBE -> { rr(18f, 31f, 82f, 69f, 15f); poly(hole, 44f, 41f, 44f, 59f, 61f, 50f) }
            Glyph.TELEGRAM -> poly(white, 20f, 47f, 80f, 21f, 66f, 79f, 46f, 62f, 37f, 74f, 35f, 57f)
            Glyph.TIKTOK -> {
                line.strokeWidth = 9f; cv.drawLine(54f, 24f, 54f, 64f, line)
                cv.drawCircle(42f, 66f, 12f, white)
                line.strokeWidth = 8f; cv.drawPath(Path().apply { moveTo(54f, 26f); cubicTo(54f, 38f, 62f, 43f, 74f, 43f) }, line)
            }
            Glyph.STORE -> {
                line.strokeWidth = 9f; cv.drawPath(Path().apply { moveTo(34f, 28f); lineTo(72f, 50f); lineTo(34f, 72f); close() }, line)
                poly(white, 34f, 28f, 72f, 50f, 34f, 72f)
            }
            Glyph.FILES -> { rr(20f, 26f, 46f, 42f, 6f); rr(20f, 34f, 80f, 74f, 9f) }
            Glyph.WEATHER -> {
                cv.drawCircle(38f, 38f, 13f, Paint(white).apply { alpha = 200 })
                cv.drawCircle(42f, 64f, 14f, white); cv.drawCircle(58f, 58f, 17f, white); cv.drawCircle(72f, 66f, 11f, white); rr(30f, 62f, 82f, 77f, 7f)
            }
        }
        cv.restore()

        if (theme == Theme.Girl) {
            // A small sparkle in the corner: the "cute" part of the pack.
            cv.save(); cv.scale(size / 100f, size / 100f)
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6FFFFFF.toInt() }
            cv.drawPath(Path().apply {
                moveTo(82f, 11f); quadTo(82f, 20f, 91f, 20f); quadTo(82f, 20f, 82f, 29f); quadTo(82f, 20f, 73f, 20f); quadTo(82f, 20f, 82f, 11f); close()
            }, sp)
            cv.restore()
        }
        return bmp
    }
}
