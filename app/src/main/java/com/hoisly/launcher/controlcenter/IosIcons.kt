package com.hoisly.launcher.controlcenter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icons drawn to look like the ones in the reference control center (battery, screen record,
 * calculator, screen mirroring, rotation lock, AirPlay, Shazam-style S). All are 24x24 and
 * single-colour, so they take the tint from `Icon(tint = ...)`.
 */
object IosIcons {
    private val ink = SolidColor(Color.Black)

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    private fun PathBuilder.rrect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t)
        horizontalLineTo(r - rad)
        arcTo(rad, rad, 0f, false, true, r, t + rad)
        verticalLineTo(b - rad)
        arcTo(rad, rad, 0f, false, true, r - rad, b)
        horizontalLineTo(l + rad)
        arcTo(rad, rad, 0f, false, true, l, b - rad)
        verticalLineTo(t + rad)
        arcTo(rad, rad, 0f, false, true, l + rad, t)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        close()
    }

    private fun transport(name: String, block: PathBuilder.() -> Unit): ImageVector = icon(name) {
        path(fill = ink, stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block)
    }

    val Play: ImageVector = transport("IosPlay") { moveTo(6f, 4f); lineTo(20f, 12f); lineTo(6f, 20f); close() }

    val Pause: ImageVector = transport("IosPause") {
        rrect(6f, 4.5f, 9f, 19.5f, 1f)
        rrect(15f, 4.5f, 18f, 19.5f, 1f)
    }

    val Forward: ImageVector = transport("IosForward") {
        moveTo(2f, 6.5f); lineTo(11f, 12f); lineTo(2f, 17.5f); close()
        moveTo(13f, 6.5f); lineTo(22f, 12f); lineTo(13f, 17.5f); close()
    }

    val Backward: ImageVector = transport("IosBackward") {
        moveTo(22f, 6.5f); lineTo(13f, 12f); lineTo(22f, 17.5f); close()
        moveTo(11f, 6.5f); lineTo(2f, 12f); lineTo(11f, 17.5f); close()
    }

    /** Sun with a ring of dots, the brightness glyph of iOS. */
    val SunDots: ImageVector = icon("IosSunDots") {
        path(fill = ink) {
            circle(12f, 12f, 5f)
            circle(21f, 12f, 1.3f); circle(18.36f, 18.36f, 1.3f); circle(12f, 21f, 1.3f); circle(5.64f, 18.36f, 1.3f)
            circle(3f, 12f, 1.3f); circle(5.64f, 5.64f, 1.3f); circle(12f, 3f, 1.3f); circle(18.36f, 5.64f, 1.3f)
        }
    }

    /** Battery outline with a small level block, as on the Low Power Mode tile. */
    val Battery: ImageVector = icon("IosBattery") {
        path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            rrect(2.6f, 6.2f, 19.2f, 17.8f, 3.4f)
        }
        path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
            moveTo(21.4f, 10.4f); verticalLineTo(13.6f)
        }
        path(fill = ink) { rrect(5f, 8.6f, 9.6f, 15.4f, 1.4f) }
    }

    /** Ring with a dot: screen recording. */
    val ScreenRecord: ImageVector = icon("IosScreenRecord") {
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) { circle(12f, 12f, 8.6f) }
        path(fill = ink) { circle(12f, 12f, 4.3f) }
    }

    /** Solid calculator with a display and key dots punched out. */
    val Calculator: ImageVector = icon("IosCalculator") {
        path(fill = ink, pathFillType = PathFillType.EvenOdd) {
            rrect(5f, 2.4f, 19f, 21.6f, 3f)
            // display
            moveTo(7.6f, 5.2f); horizontalLineTo(16.4f); verticalLineTo(9.2f); horizontalLineTo(7.6f); close()
            // keys
            for (row in 0..2) for (col in 0..2) circle(9.1f + col * 2.9f, 12.6f + row * 2.9f, 0.95f)
        }
    }

    /** Two overlapping screens: screen mirroring. */
    val ScreenMirror: ImageVector = icon("IosScreenMirror") {
        path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            rrect(3f, 4.6f, 16.2f, 15f, 2.6f)
            rrect(8f, 9.2f, 21f, 19.6f, 2.6f)
        }
    }

    /** Circular arrow around a padlock: rotation lock. */
    val RotationLock: ImageVector = icon("IosRotationLock") {
        path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(18.9f, 16.8f)
            arcTo(8.4f, 8.4f, 0f, true, true, 20.4f, 11.6f)
            moveTo(10.3f, 11.4f); verticalLineTo(10.2f)
            arcTo(1.7f, 1.7f, 0f, false, true, 13.7f, 10.2f)
            verticalLineTo(11.4f)
        }
        path(fill = ink) { moveTo(17.5f, 11f); lineTo(23.3f, 11f); lineTo(20.4f, 15.2f); close() }
        path(fill = ink) { rrect(8.9f, 11.2f, 15.1f, 16.4f, 1.3f) }
    }

    /** Rings over a triangle: AirPlay / output switcher. */
    val AirPlay: ImageVector = icon("IosAirPlay") {
        path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) {
            moveTo(6.34f, 16.66f)
            arcTo(8f, 8f, 0f, true, true, 17.66f, 16.66f)
            moveTo(8.61f, 14.39f)
            arcTo(4.8f, 4.8f, 0f, true, true, 15.39f, 14.39f)
        }
        path(fill = ink, stroke = ink, strokeLineWidth = 1.2f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 15.4f); lineTo(16.6f, 21.2f); lineTo(7.4f, 21.2f); close()
        }
    }

    /** A bold S, standing in for the Shazam logo. */
    val Shazam: ImageVector = icon("IosShazam") {
        path(stroke = ink, strokeLineWidth = 2.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(16.4f, 8.4f)
            curveTo(14.6f, 5.8f, 8.4f, 6.4f, 8.8f, 10f)
            curveTo(9.2f, 13.2f, 15.2f, 11f, 15.2f, 14.2f)
            curveTo(15.2f, 17.8f, 9.4f, 18.2f, 7.6f, 15.6f)
        }
    }

    /** Three Wi-Fi arcs over a dot. */
    val Wifi: ImageVector = icon("IosWifi") {
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(2.8f, 9.4f); arcTo(13f, 13f, 0f, false, true, 21.2f, 9.4f)
            moveTo(5.8f, 12.6f); arcTo(9f, 9f, 0f, false, true, 18.2f, 12.6f)
            moveTo(8.9f, 15.7f); arcTo(5f, 5f, 0f, false, true, 15.1f, 15.7f)
        }
        path(fill = ink) { circle(12f, 19.2f, 1.5f) }
    }

    /** Four rising signal bars: mobile data. */
    val Cellular: ImageVector = icon("IosCellular") {
        path(fill = ink) {
            rrect(2.6f, 14.6f, 5.8f, 20f, 1.2f)
            rrect(7.8f, 10.6f, 11f, 20f, 1.2f)
            rrect(13f, 6.6f, 16.2f, 20f, 1.2f)
            rrect(18.2f, 2.6f, 21.4f, 20f, 1.2f)
        }
    }

    /** The Bluetooth rune. */
    val Bluetooth: ImageVector = icon("IosBluetooth") {
        path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(7.2f, 8.2f); lineTo(16.8f, 15.8f); lineTo(12f, 19.8f); verticalLineTo(4.2f)
            lineTo(16.8f, 8.2f); lineTo(7.2f, 15.8f)
        }
    }

    /** A circle with its right half filled: dark mode. */
    val Contrast: ImageVector = icon("IosContrast") {
        path(stroke = ink, strokeLineWidth = 2f) { circle(12f, 12f, 8.8f) }
        path(fill = ink) { moveTo(12f, 3.2f); arcTo(8.8f, 8.8f, 0f, false, true, 12f, 20.8f); close() }
    }

    /** Crescent moon: Do Not Disturb. */
    val Moon: ImageVector = icon("IosMoon") {
        path(fill = ink) {
            moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, false, 21f, 12f); arcTo(7f, 7f, 0f, false, true, 12f, 3f); close()
        }
    }

    /** Torch. */
    val Flashlight: ImageVector = icon("IosFlashlight") {
        path(fill = ink, pathFillType = PathFillType.EvenOdd) {
            rrect(7.6f, 2.2f, 16.4f, 7.4f, 1.6f)
            rrect(9.4f, 8.6f, 14.6f, 21.8f, 1.8f)
            rrect(11.3f, 12.2f, 12.7f, 15.6f, 0.7f)
        }
    }

    /** Sun with eight rays: reduce white point. */
    val Sun: ImageVector = icon("IosSun") {
        path(fill = ink) { circle(12f, 12f, 4f) }
        path(stroke = ink, strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round) {
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0)
                val c = kotlin.math.cos(a).toFloat()
                val si = kotlin.math.sin(a).toFloat()
                moveTo(12f + 7f * c, 12f + 7f * si)
                lineTo(12f + 9.6f * c, 12f + 9.6f * si)
            }
        }
    }

    /** Swept-wing airliner, pointing right. */
    val Airplane: ImageVector = icon("IosAirplane") {
        path(fill = ink) {
            moveTo(22f, 12f); curveTo(22f, 10.9f, 20.8f, 10.4f, 19.5f, 10.4f); horizontalLineTo(15f)
            lineTo(9.6f, 2.8f); horizontalLineTo(7.4f); lineTo(10f, 10.4f); horizontalLineTo(5.6f)
            lineTo(3.8f, 8f); horizontalLineTo(2f); lineTo(3.2f, 12f); lineTo(2f, 16f); horizontalLineTo(3.8f)
            lineTo(5.6f, 13.6f); horizontalLineTo(10f); lineTo(7.4f, 21.2f); horizontalLineTo(9.6f)
            lineTo(15f, 13.6f); horizontalLineTo(19.5f); curveTo(20.8f, 13.6f, 22f, 13.1f, 22f, 12f); close()
        }
    }

    /** Open dial with one hand, the iOS timer. */
    val Timer: ImageVector = icon("IosTimer") {
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 4.2f, 7.5f)
            moveTo(12f, 12f); lineTo(8f, 8f)
        }
    }

    val Alarm: ImageVector = icon("IosAlarm") {
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            circle(12f, 13f, 7.6f)
            moveTo(12f, 9f); verticalLineTo(13f); horizontalLineTo(9.2f)
            moveTo(2.8f, 6.4f); lineTo(6f, 3.4f)
            moveTo(21.2f, 6.4f); lineTo(18f, 3.4f)
        }
    }

    val Camera: ImageVector = icon("IosCamera") {
        path(fill = ink, pathFillType = PathFillType.EvenOdd) {
            moveTo(8.4f, 4.6f); horizontalLineTo(15.6f); lineTo(17f, 7f); horizontalLineTo(20f)
            curveTo(21.2f, 7f, 22f, 7.8f, 22f, 9f); verticalLineTo(17.5f)
            curveTo(22f, 18.7f, 21.2f, 19.5f, 20f, 19.5f); horizontalLineTo(4f)
            curveTo(2.8f, 19.5f, 2f, 18.7f, 2f, 17.5f); verticalLineTo(9f)
            curveTo(2f, 7.8f, 2.8f, 7f, 4f, 7f); horizontalLineTo(7f); close()
            circle(12f, 13f, 3.9f)
        }
    }

    /** Concentric open rings around a dot: AirDrop. */
    val AirDrop: ImageVector = icon("IosAirDrop") {
        path(stroke = ink, strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round) {
            moveTo(6.3f, 18.8f); arcTo(9f, 9f, 0f, true, true, 17.7f, 18.8f)
            moveTo(8.5f, 15.9f); arcTo(5.4f, 5.4f, 0f, true, true, 15.5f, 15.9f)
        }
        path(fill = ink) { circle(12f, 11.8f, 1.9f) }
    }

    /** Looks for tiles of the iOS layout; null keeps the tile's own icon. */
    fun forTile(id: String): ImageVector? = when (id) {
        "wifi" -> Wifi
        "cell" -> Cellular
        "bt" -> Bluetooth
        "darkmode" -> Contrast
        "dnd" -> Moon
        "flashlight" -> Flashlight
        "battery" -> Battery
        "screenrecord" -> ScreenRecord
        "shazam" -> Shazam
        "rotlock" -> RotationLock
        "extradim" -> Sun
        "airplane" -> Airplane
        "timer" -> Timer
        "alarm" -> Alarm
        "camera" -> Camera
        "quickshare" -> AirDrop
        else -> null
    }
}
