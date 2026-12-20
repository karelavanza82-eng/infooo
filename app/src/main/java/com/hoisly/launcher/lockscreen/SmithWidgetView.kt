package com.hoisly.launcher.lockscreen

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val SmithHoislyFont = FontFamily(Font(R.font.ios_bold_tann, FontWeight.Bold))

internal fun smithFontFamily(style: Int): FontFamily = when (style) {
    1 -> FontFamily.SansSerif
    2 -> FontFamily.Monospace
    3 -> FontFamily.Serif
    4 -> FontFamily.Cursive
    else -> SmithHoislyFont
}

internal fun smithColor(argb: Long): Color = Color(argb.toInt())

/**
 * One Smith widget. A round design fills a 64 dp square, a text design fills the width it is given (64 dp high).
 * [unit] scales everything (the designer shows it bigger). [highlight] outlines one element (designer only).
 */
@Composable
internal fun SmithWidgetView(
    design: SmithDesign,
    live: LockLive,
    modifier: Modifier = Modifier,
    unit: Float = 1f,
    highlight: String? = null,
) {
    BoxWithConstraints(modifier) {
        if (design.bgAlpha > 0.001f) {
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape((design.corner * unit).dp))
                    .background(smithColor(design.bgColor).copy(alpha = design.bgAlpha.coerceIn(0f, 1f))),
            )
        }
        design.elements.forEach { e ->
            val selected = highlight != null && e.id == highlight
            Box(
                Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        p.place(
                            (e.x * constraints.maxWidth - p.width / 2f).roundToInt(),
                            (e.y * constraints.maxHeight - p.height / 2f).roundToInt(),
                        )
                    }
                },
            ) {
                Box(
                    Modifier.graphicsLayer { rotationZ = e.rotation }
                        .then(if (selected) Modifier.border(1.dp, Color(0xFF0A84FF), RoundedCornerShape(4.dp)) else Modifier),
                ) {
                    when (e.type) {
                        "text" -> SmithTextElement(e, live, unit)
                        "ring" -> SmithRingElement(e, live, unit)
                        "bar" -> SmithBarElement(e, live, unit)
                        "shape" -> SmithShapeElement(e, unit)
                        "image" -> SmithImageElement(e, unit)
                        "sticker" -> SmithStickerElement(e, unit)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmithTextElement(e: SmithElement, live: LockLive, unit: Float) {
    val text = smithResolve(e.text, live.nowMillis, live)
    val fontSize = (e.size * unit).coerceAtLeast(1f)
    Text(
        text,
        color = smithColor(e.color).copy(alpha = e.alpha.coerceIn(0f, 1f)),
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.15f).sp,
        fontFamily = smithFontFamily(e.style),
        fontWeight = if (e.bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center,
        softWrap = false,
        maxLines = 6,
    )
}

@Composable
private fun SmithRingElement(e: SmithElement, live: LockLive, unit: Float) {
    val progress = smithFraction(e.source, e.value, live)
    val color = smithColor(e.color)
    val a = e.alpha.coerceIn(0f, 1f)
    val gauge = e.style == 1
    val disc = e.style == 2
    Canvas(Modifier.size((e.size * unit).coerceAtLeast(4f).dp)) {
        if (disc) drawCircle(color.copy(alpha = 0.14f * a))
        val sw = (e.sizeB * unit).dp.toPx().coerceAtLeast(1f)
        val inset = sw / 2f + (if (gauge) 3.dp else 2.dp).toPx()
        val box = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f))
        val topLeft = Offset(inset, inset)
        val start = if (gauge) 135f else -90f
        val total = if (gauge) 270f else 360f
        drawArc(color.copy(alpha = 0.3f * a), start, total, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
        if (progress > 0f) drawArc(color.copy(alpha = a), start, total * progress, false, topLeft, box, style = Stroke(sw, cap = StrokeCap.Round))
        if (gauge) {
            val angle = Math.toRadians((start + total * progress).toDouble())
            val r = box.width / 2f
            drawCircle(color.copy(alpha = a), (sw * 0.8f).coerceAtLeast(3f), Offset(size.width / 2f + r * cos(angle).toFloat(), size.height / 2f + r * sin(angle).toFloat()))
        }
    }
}

@Composable
private fun SmithBarElement(e: SmithElement, live: LockLive, unit: Float) {
    val progress = smithFraction(e.source, e.value, live)
    val color = smithColor(e.color)
    val a = e.alpha.coerceIn(0f, 1f)
    Canvas(Modifier.size((e.size * unit).coerceAtLeast(4f).dp, (e.sizeB * unit).coerceAtLeast(2f).dp)) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color.copy(alpha = 0.3f * a), Offset.Zero, size, r)
        if (progress > 0f) drawRoundRect(color.copy(alpha = a), Offset.Zero, Size(size.width * progress, size.height), r)
    }
}

@Composable
private fun SmithShapeElement(e: SmithElement, unit: Float) {
    val w = (e.size * unit).coerceAtLeast(2f)
    val h = (e.sizeB * unit).coerceAtLeast(2f)
    val shape = when (e.style) {
        1 -> CircleShape
        2 -> RectangleShape
        else -> RoundedCornerShape((min(w, h) * 0.3f).dp)
    }
    Box(Modifier.size(w.dp, h.dp).clip(shape).background(smithColor(e.color).copy(alpha = e.alpha.coerceIn(0f, 1f))))
}

@Composable
private fun SmithImageElement(e: SmithElement, unit: Float) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, e.text) {
        value = if (e.text.isBlank()) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(SmithStore.imageFile(context, e.text).path)?.asImageBitmap() }.getOrNull()
        }
    }
    val d = (e.size * unit).coerceAtLeast(4f).dp
    val shape = when (e.style) {
        1 -> CircleShape
        2 -> RoundedCornerShape(d / 4)
        else -> RectangleShape
    }
    val bmp = bitmap
    if (bmp == null) {
        // Not picked yet / file missing: a faint placeholder so the element can still be found and moved.
        Box(Modifier.size(d).clip(shape).background(Color.White.copy(alpha = 0.12f)))
    } else {
        Image(
            bmp, null, Modifier.size(d).clip(shape).graphicsLayer { alpha = e.alpha.coerceIn(0f, 1f) },
            // Plain (style 0) keeps the whole picture, so a transparent PNG sticker is not cropped and has no background.
            contentScale = if (e.style == 0) ContentScale.Fit else ContentScale.Crop,
        )
    }
}

/** The Smith Date settings, live (loads them on first use). */
@Composable
internal fun rememberSmithDate(): SmithDate {
    val context = LocalContext.current
    remember(context) { SmithStore.init(context) }
    val date by SmithStore.date.collectAsState()
    return date
}


// ------------------------------------------------------------------------------------------------ stickers (v139)
// Cute vector stickers drawn in code (no emoji, no bitmaps): the user places and colours them himself.

/** Name + height/width ratio of every sticker. [SmithElement.style] of a "sticker" element is the index in this list. */
internal val SmithStickers: List<Pair<String, Float>> = listOf(
    "Hati" to 1f, "Bintang" to 1f, "Bunga" to 1f, "Awan" to 0.65f, "Pita" to 0.6f, "Bulan" to 1f, "Kilau" to 1f,
    "Kupu-kupu" to 0.85f, "Cakar" to 1f, "Mahkota" to 0.8f, "Petir" to 1f, "Tetes" to 1f,
    "Kalung" to 0.7f, "Kacamata" to 0.45f, "Kuping kucing" to 0.5f,
)

/** Where a freshly added sticker lands (fractions of the canvas): necklace low, ears at the top, glasses in the middle. */
internal fun smithStickerHome(kind: Int, decor: Boolean): Triple<Float, Float, Float> = if (!decor) Triple(0.5f, 0.5f, 36f) else when (SmithStickers.getOrNull(kind)?.first) {
    "Kalung" -> Triple(0.5f, 0.9f, 190f)
    "Kuping kucing" -> Triple(0.5f, 0.04f, 150f)
    "Kacamata" -> Triple(0.5f, 0.5f, 220f)
    "Pita" -> Triple(0.14f, 0.1f, 70f)
    "Mahkota" -> Triple(0.5f, 0.0f, 90f)
    else -> Triple(0.5f, 0.5f, 56f)
}

@Composable
private fun SmithStickerElement(e: SmithElement, unit: Float) {
    val kind = e.style.coerceIn(0, SmithStickers.size - 1)
    val ratio = SmithStickers[kind].second
    val color = smithColor(e.color).copy(alpha = e.alpha.coerceIn(0f, 1f))
    val w = (e.size * unit).coerceAtLeast(4f)
    Canvas(Modifier.size(w.dp, (w * ratio).dp)) {
        scale(scaleX = size.width / 100f, scaleY = size.width / 100f, pivot = Offset.Zero) {
            drawSticker(kind, color)
        }
    }
}

private fun smithPoly(vararg pts: Float): Path = Path().apply {
    moveTo(pts[0], pts[1])
    var i = 2
    while (i < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
    close()
}

/** Everything is drawn in a 100-unit wide space. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSticker(kind: Int, c: Color) {
    val soft = androidx.compose.ui.graphics.lerp(c, Color.White, 0.65f).copy(alpha = c.alpha)
    when (SmithStickers[kind].first) {
        "Hati" -> drawPath(Path().apply {
            moveTo(50f, 90f); cubicTo(-12f, 46f, 18f, 2f, 50f, 30f); cubicTo(82f, 2f, 112f, 46f, 50f, 90f); close()
        }, c)
        "Bintang" -> {
            val pts = FloatArray(20)
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) 48f else 20f
                val a = Math.toRadians((-90 + i * 36).toDouble())
                pts[i * 2] = 50f + r * cos(a).toFloat(); pts[i * 2 + 1] = 52f + r * sin(a).toFloat()
            }
            drawPath(smithPoly(*pts), c)
        }
        "Bunga" -> {
            for (i in 0 until 6) {
                val a = Math.toRadians((i * 60).toDouble())
                drawCircle(c, 20f, Offset(50f + 28f * cos(a).toFloat(), 50f + 28f * sin(a).toFloat()))
            }
            drawCircle(soft, 14f, Offset(50f, 50f))
        }
        "Awan" -> {
            drawCircle(c, 22f, Offset(32f, 48f)); drawCircle(c, 28f, Offset(55f, 38f)); drawCircle(c, 20f, Offset(78f, 50f))
            drawRoundRect(c, Offset(10f, 48f), Size(80f, 24f), CornerRadius(12f, 12f))
        }
        "Pita" -> {
            drawPath(smithPoly(50f, 30f, 6f, 6f, 6f, 54f), c); drawPath(smithPoly(50f, 30f, 94f, 6f, 94f, 54f), c)
            drawCircle(soft, 9f, Offset(50f, 30f))
        }
        "Bulan" -> {
            val outer = Path().apply { addOval(Rect(8f, 8f, 92f, 92f)) }
            val cut = Path().apply { addOval(Rect(30f, 0f, 108f, 78f)) }
            drawPath(Path.combine(PathOperation.Difference, outer, cut), c)
        }
        "Kilau" -> drawPath(Path().apply {
            moveTo(50f, 4f); quadraticBezierTo(50f, 50f, 96f, 50f); quadraticBezierTo(50f, 50f, 50f, 96f)
            quadraticBezierTo(50f, 50f, 4f, 50f); quadraticBezierTo(50f, 50f, 50f, 4f); close()
        }, c)
        "Kupu-kupu" -> {
            drawOval(c, Offset(4f, 8f), Size(44f, 44f)); drawOval(c, Offset(52f, 8f), Size(44f, 44f))
            drawOval(soft, Offset(14f, 46f), Size(34f, 38f)); drawOval(soft, Offset(52f, 46f), Size(34f, 38f))
            drawRoundRect(c, Offset(46.5f, 14f), Size(7f, 70f), CornerRadius(3.5f, 3.5f))
        }
        "Cakar" -> {
            drawOval(c, Offset(24f, 48f), Size(52f, 42f))
            drawOval(c, Offset(4f, 34f), Size(20f, 26f)); drawOval(c, Offset(24f, 8f), Size(20f, 28f))
            drawOval(c, Offset(56f, 8f), Size(20f, 28f)); drawOval(c, Offset(76f, 34f), Size(20f, 26f))
        }
        "Mahkota" -> drawPath(smithPoly(8f, 88f, 4f, 24f, 30f, 52f, 50f, 8f, 70f, 52f, 96f, 24f, 92f, 88f), c)
        "Petir" -> drawPath(smithPoly(60f, 2f, 18f, 56f, 46f, 56f, 36f, 98f, 82f, 40f, 54f, 40f), c)
        "Tetes" -> drawPath(Path().apply {
            moveTo(50f, 4f); cubicTo(70f, 34f, 84f, 52f, 84f, 68f); cubicTo(84f, 88f, 68f, 96f, 50f, 96f)
            cubicTo(32f, 96f, 16f, 88f, 16f, 68f); cubicTo(16f, 52f, 30f, 34f, 50f, 4f); close()
        }, c)
        "Kalung" -> {
            // A string of beads hanging in a curve, with a round pendant in the middle.
            val steps = 16
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = (1 - t) * (1 - t) * 3f + 2 * (1 - t) * t * 50f + t * t * 97f
                val y = (1 - t) * (1 - t) * 6f + 2 * (1 - t) * t * 78f + t * t * 6f
                drawCircle(c, 4.2f, Offset(x, y))
            }
            drawCircle(soft, 8f, Offset(50f, 46f))
        }
        "Kacamata" -> {
            val sw = Stroke(width = 5f)
            drawCircle(c, 20f, Offset(25f, 24f), style = sw); drawCircle(c, 20f, Offset(75f, 24f), style = sw)
            drawLine(c, Offset(45f, 22f), Offset(55f, 22f), strokeWidth = 5f)
        }
        "Kuping kucing" -> {
            drawPath(smithPoly(6f, 48f, 12f, 2f, 40f, 30f), c); drawPath(smithPoly(94f, 48f, 88f, 2f, 60f, 30f), c)
            drawPath(smithPoly(16f, 32f, 18f, 14f, 30f, 26f), soft); drawPath(smithPoly(84f, 32f, 82f, 14f, 70f, 26f), soft)
        }
    }
}

/** The user's own decoration of the lock-screen clock (null / empty = none). Built in Pengaturan > Smith > Riasan jam. */
@Composable
internal fun rememberClockDecor(): SmithDesign? {
    val context = LocalContext.current
    remember(context) { SmithStore.init(context) }
    val all by SmithStore.designs.collectAsState()
    return all.firstOrNull { it.id == SMITH_CLOCK_DECOR_ID }?.takeIf { it.elements.isNotEmpty() }
}
