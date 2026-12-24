package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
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
import com.hoisly.launcher.ui.theme.Text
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

private val SmithHoislyFont = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))

internal fun smithFontFamily(style: Int): FontFamily = when (style) {
    1 -> com.hoisly.launcher.ui.theme.HoislyFonts.SfUi
    2 -> com.hoisly.launcher.ui.theme.HoislyFonts.Tann
    3 -> com.hoisly.launcher.ui.theme.HoislyFonts.SfUi
    4 -> com.hoisly.launcher.ui.theme.HoislyFonts.Tann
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
        Box(Modifier.fillMaxSize().silverTone()) {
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
                        .then(if (selected) Modifier.border(1.dp, Color(0xFF0A84FF), iosCorner(4.dp)) else Modifier),
                ) {
                    when (e.type) {
                        "text" -> SmithTextElement(e, live, unit)
                        "ring" -> SmithRingElement(e, live, unit)
                        "bar" -> SmithBarElement(e, live, unit)
                        "shape" -> SmithShapeElement(e, unit)
                        "image" -> SmithImageElement(e, unit)
                    }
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
            contentScale = ContentScale.Crop,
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
