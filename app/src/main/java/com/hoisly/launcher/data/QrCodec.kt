package com.hoisly.launcher.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** ZXing glue: draws QR frames and reads them from a bitmap (gallery image) or from camera frames. */
object QrCodec {
    private val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    fun render(text: String, sizePx: Int): Bitmap {
        val matrix = QRCodeWriter().encode(
            text, BarcodeFormat.QR_CODE, sizePx, sizePx,
            mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4, EncodeHintType.CHARACTER_SET to "ISO-8859-1"),
        )
        val pixels = IntArray(matrix.width * matrix.height) { i -> if (matrix.get(i % matrix.width, i / matrix.width)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }

    /** All frames on one picture (4 per row) so a single image can be shared and scanned later. */
    fun sheet(frames: List<String>, title: String, cell: Int = 360, columns: Int = 4): Bitmap {
        val rows = (frames.size + columns - 1) / columns
        val header = 100
        val bmp = Bitmap.createBitmap(cell * columns, header + cell * rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 30f; typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi() }
        canvas.drawText("HOISLY  •  $title  •  ${frames.size} QR - scan semua", 18f, 62f, paint)
        frames.forEachIndexed { i, f ->
            val q = render(f, cell - 24)
            canvas.drawBitmap(q, (i % columns) * cell + 12f, header + (i / columns) * cell + 12f, null)
            q.recycle()
        }
        return bmp
    }

    /** Every Hoisly frame found in [bitmap] (several QR codes may be on one picture). */
    fun decodeBitmap(bitmap: Bitmap): List<String> {
        val w = bitmap.width; val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val binary = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, pixels)))
        val found = LinkedHashSet<String>()
        runCatching { GenericMultipleBarcodeReader(MultiFormatReader().apply { setHints(hints) }).decodeMultiple(binary, hints).forEach { found += it.text } }
        val expectedFrames = found.mapNotNull(PresetShare::parseFrame).firstOrNull()?.total ?: Int.MAX_VALUE
        val alreadyFound = found.mapNotNull(PresetShare::parseFrame).size
        if (alreadyFound < expectedFrames) {
            // Fallback: read the picture in a grid of tiles (screenshots of the sheet, photos of a screen).
            for (cols in intArrayOf(1, 2, 3, 4)) {
                val tw = w / cols
                if (tw <= 0) continue
                // Our generated 4-column sheet has a 100 px heading before the QR grid.
                val offsets = if (cols == 4 && h > tw * 4) listOf(0, 100) else listOf(0)
                for (offset in offsets) {
                    val availableHeight = h - offset
                    if (availableHeight <= 0) continue
                    val rows = maxOf(1, (availableHeight + tw - 1) / tw)
                    val th = (availableHeight + rows - 1) / rows
                    for (r in 0 until rows) for (c in 0 until cols) {
                        val top = offset + r * th
                        val tileHeight = minOf(th, h - top)
                        if (tileHeight <= 0) continue
                        val tile = IntArray(tw * tileHeight)
                        bitmap.getPixels(tile, 0, tw, c * tw, top, tw, tileHeight)
                        runCatching {
                            MultiFormatReader().apply { setHints(hints) }
                                .decodeWithState(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(tw, tileHeight, tile)))).text
                        }.getOrNull()?.let { found += it }
                    }
                    if (found.mapNotNull(PresetShare::parseFrame).size >= expectedFrames) break
                }
                if (found.mapNotNull(PresetShare::parseFrame).size >= expectedFrames) break
            }
        }
        return found.filter { it.startsWith(PresetShare.MAGIC) }
    }

    /** Reads one QR code from a camera luminance (Y) plane; null when none is visible. */
    fun decodeLuma(y: ByteArray, rowStride: Int, width: Int, height: Int): String? {
        val reader = MultiFormatReader().apply { setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))) }
        return try {
            reader.decodeWithState(BinaryBitmap(HybridBinarizer(PlanarYUVLuminanceSource(y, rowStride, height, 0, 0, width, height, false)))).text
        } catch (_: NotFoundException) { null } catch (_: Exception) { null } finally { reader.reset() }
    }
}
