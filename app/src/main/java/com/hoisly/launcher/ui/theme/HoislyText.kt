package com.hoisly.launcher.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.hoisly.launcher.ui.icon.LabelColor

/** True where the text sits on a light backdrop, so automatic mode writes in black. */
val LocalLightBackdrop = androidx.compose.runtime.compositionLocalOf { false }

/** True di semua layar pengaturan: teks putih/terang selalu ditulis hitam. */
val LocalBlackText = androidx.compose.runtime.compositionLocalOf { false }

@Composable
private fun hoislyTextColor(color: Color, style: TextStyle): Color {
    if (LocalBlackText.current) {
        val c = when {
            color != Color.Unspecified -> color
            style.color != Color.Unspecified -> style.color
            else -> LocalContentColor.current
        }
        val light = c.red > 0.75f && c.green > 0.75f && c.blue > 0.75f
        return if (light) Color.Black.copy(alpha = c.alpha) else c
    }
    val overLight = LocalLightBackdrop.current
    if (LabelColor.mode == LabelColor.AUTO && !overLight) return color
    val original = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }
    if (LabelColor.mode != LabelColor.AUTO) return LabelColor.apply(original)
    // Automatic over a light backdrop: only white / near-white text turns black; coloured and dark text stays.
    val whitish = original.red > 0.85f && original.green > 0.85f && original.blue > 0.85f
    return if (whitish) Color.Black.copy(alpha = original.alpha) else color
}

/** Material Text that follows the chosen Hoisly text colour ([LabelColor]). */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) = MaterialText(text = text, modifier = modifier, color = hoislyTextColor(color, style), fontSize = fontSize,
    fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
    textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
    softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style)

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) = MaterialText(text = text, modifier = modifier, color = hoislyTextColor(color, style), fontSize = fontSize,
    fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
    textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight, overflow = overflow,
    softWrap = softWrap, maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style)
