package com.hoisly.launcher.lockscreen

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import java.io.File
import kotlin.math.roundToInt

/** File inside the app's private storage that holds the clock font the user imported. */
fun customClockFontFile(context: Context): File = File(context.filesDir, "lockscreen_clock_font.ttf")

/** Font family for the clock; falls back to SF Bold when the imported font is missing or unreadable. */
@Composable
fun rememberClockFamily(context: Context, font: ClockFont, stamp: Long): FontFamily = remember(font, stamp) {
    when (font) {
        ClockFont.SfRegular -> FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))
        ClockFont.SfMedium -> FontFamily(Font(R.font.ios_sf_medium, FontWeight.Medium))
        ClockFont.SfBold -> FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))
        ClockFont.InterRegular -> FontFamily(Font(R.font.inter_regular, FontWeight.Normal))
        ClockFont.InterMedium -> FontFamily(Font(R.font.inter_medium, FontWeight.Medium))
        ClockFont.InterBold -> FontFamily(Font(R.font.inter_bold, FontWeight.Bold))
        ClockFont.Custom -> {
            val file = customClockFontFile(context)
            val typeface = if (file.isFile) runCatching { android.graphics.Typeface.createFromFile(file) }.getOrNull() else null
            if (typeface != null) FontFamily(Typeface(typeface)) else FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))
        }
        else -> {
            // Android's own system type families (no bundled file, no network): resolved by name.
            val (family, style) = font.systemFamilyAndStyle() ?: ("sans-serif" to android.graphics.Typeface.BOLD)
            val typeface = android.graphics.Typeface.create(family, style)
            FontFamily(Typeface(typeface))
        }
    }
}

private const val BASE_SIZE = 120

/**
 * The big lock-screen clock. Digits are laid out at a fixed base size and then scaled to fill the
 * wanted share of the width, with the height stretched by [LockScreenPreferences.clockStretch] to get
 * the tall, narrow look. "Vertical" stacks the hours over the minutes.
 */
@Composable
fun LockClock(parts: ClockParts, prefs: LockScreenPreferences, family: FontFamily, modifier: Modifier = Modifier) {
    val tint = Color(prefs.clockColor)
    val letter = prefs.horizontalSpacing.sp
    val stretch = if (prefs.clockVertical) prefs.clockStretch.coerceAtMost(1.25f) else prefs.clockStretch
    val widthShare = (if (prefs.clockVertical) 0.46f else 0.9f) * prefs.clockSize
    val content: @Composable () -> Unit = {
        if (prefs.clockVertical) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Digits(parts.hours, prefs, family, tint, letter)
                Box(Modifier.verticalGap(prefs.verticalSpacing)) { Digits(parts.minutes, prefs, family, tint, letter) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Digits(parts.hours, prefs, family, tint, letter)
                if (prefs.clockIndicator) Digits(":", prefs, family, tint, letter, animate = false) else Spacer(Modifier.width(14.dp))
                Digits(parts.minutes, prefs, family, tint, letter)
            }
        }
    }
    // The clock card background: the same Hiosly Liquid Glass surface used by the control
    // center and the island, not a bespoke translucent background, parameterized to the
    // clock card's own rounded shape (sized by the fitClock layout below).
    val cardModifier = if (prefs.glassClock) {
        Modifier.clip(ClockCardShape).glass(ClockCardShape, profile = GlassProfile.Panel).padding(horizontal = 18.dp, vertical = 10.dp)
    } else Modifier
    Box(modifier.fitClock(widthShare, stretch).then(cardModifier)) { content() }
}

private val ClockCardShape = RoundedCornerShape(28.dp)

/** Moves a child down by [gapDp] (up when negative) and changes the space it takes by the same amount. */
private fun Modifier.verticalGap(gapDp: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = (gapDp * density).roundToInt()
    layout(placeable.width, (placeable.height + shift).coerceAtLeast(0)) { placeable.place(0, shift) }
}

/** Measures the content unconstrained, then scales it to [share] of the available width (and no taller than the space). */
private fun Modifier.fitClock(share: Float, stretch: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    var sx = if (placeable.width > 0) constraints.maxWidth * share / placeable.width else 1f
    var sy = sx * stretch
    val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else Float.MAX_VALUE
    if (placeable.height * sy > maxHeight) {
        val k = maxHeight / (placeable.height * sy)
        sx *= k; sy *= k
    }
    val w = (placeable.width * sx).roundToInt().coerceAtLeast(1)
    val h = (placeable.height * sy).roundToInt().coerceAtLeast(1)
    layout(w, h) {
        placeable.placeWithLayer(0, 0) {
            scaleX = sx
            scaleY = sy
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** One group of digits. When [animate] is on, a changed group slides in from below like a flip counter. */
@Composable
private fun Digits(text: String, prefs: LockScreenPreferences, family: FontFamily, tint: Color, letter: androidx.compose.ui.unit.TextUnit, animate: Boolean = true) {
    if (animate && prefs.clockAnimate) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (slideInVertically(tween(420)) { it / 2 } + fadeIn(tween(420))) togetherWith
                    (slideOutVertically(tween(420)) { -it / 2 } + fadeOut(tween(260)))
            },
            label = "clockDigits",
        ) { shown -> GlyphText(shown, prefs, family, tint, letter) }
    } else {
        GlyphText(text, prefs, family, tint, letter)
    }
}

/**
 * Draws digits either solid or as "glass": a soft shadow, a see-through vertical-gradient fill and a
 * bright edge. It is an imitation of the iOS glass clock, not a real refraction of the wallpaper.
 */
@Composable
private fun GlyphText(text: String, prefs: LockScreenPreferences, family: FontFamily, tint: Color, letter: androidx.compose.ui.unit.TextUnit) {
    val base = TextStyle(
        fontFamily = family,
        fontSize = BASE_SIZE.sp,
        lineHeight = (BASE_SIZE * 1.05f).sp,
        letterSpacing = letter,
        textAlign = TextAlign.Center,
    )
    val op = prefs.clockOpacity
    if (!prefs.glassClock) {
        androidx.compose.material3.Text(text, style = base.copy(color = tint.copy(alpha = op)), maxLines = 1, softWrap = false)
        return
    }
    Box {
        androidx.compose.material3.Text(
            text, maxLines = 1, softWrap = false,
            style = base.copy(color = Color.Transparent, shadow = Shadow(Color(0x55000000), Offset(0f, 6f), 20f)),
        )
        androidx.compose.material3.Text(
            text, maxLines = 1, softWrap = false,
            style = base.copy(brush = Brush.verticalGradient(listOf(tint.copy(alpha = op * 0.55f), tint.copy(alpha = op * 0.16f), tint.copy(alpha = op * 0.42f)))),
        )
        androidx.compose.material3.Text(
            text, maxLines = 1, softWrap = false,
            style = base.copy(
                brush = Brush.verticalGradient(listOf(tint.copy(alpha = op), tint.copy(alpha = op * 0.3f), tint.copy(alpha = op * 0.8f))),
                drawStyle = Stroke(width = 2.2f),
            ),
        )
    }
}

/** The date line above the clock. */
@Composable
fun LockDate(text: String, prefs: LockScreenPreferences, family: FontFamily, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text,
        modifier = modifier,
        color = Color(prefs.dateColor).copy(alpha = prefs.dateOpacity),
        style = TextStyle(fontFamily = family, fontSize = 19.sp, fontWeight = FontWeight.Medium),
        maxLines = 1,
    )
}

/** Compose alignment for a stored [ClockAlign]. */
fun ClockAlign.horizontal(): Alignment.Horizontal = BiasAlignment.Horizontal(bias)
