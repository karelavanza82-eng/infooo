package com.hoisly.launcher.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.hoisly.launcher.R

/**
 * v139: Hoisly stands on its own fonts. Every piece of text in Hoisly uses one of these two files
 * (never the phone's system font):
 *   - Tann  = iOS_Bold_Font_TANN.ttf  (res/font/ios_bold_tann.ttf)
 *   - SfUi  = SFUIText-Bold.ttf       (res/font/sfui_text_bold.ttf)
 * Both files only exist as one (bold) cut, so every weight is mapped to that file: Compose never falls back to the
 * system font and never fakes a weight.
 */
object HoislyFonts {
    private val allWeights = listOf(
        FontWeight.Thin, FontWeight.ExtraLight, FontWeight.Light, FontWeight.Normal, FontWeight.Medium,
        FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black,
    )

    private fun family(res: Int) = FontFamily(allWeights.map { Font(res, it) })

    /** iOS Bold TANN. */
    val Tann: FontFamily = family(R.font.ios_bold_tann)

    /** SF UI Text Bold. */
    val SfUi: FontFamily = family(R.font.sfui_text_bold)

    /** Titles / big labels. */
    val Display: FontFamily get() = Tann

    /** Default for all running text. */
    val Body: FontFamily get() = SfUi
}

/** The same two fonts as android.graphics.Typeface, for Canvas / Paint text (status bar, icons, previews). */
object HoislyTypefaces {
    @Volatile private var appContext: Context? = null
    @Volatile private var tannCache: Typeface? = null
    @Volatile private var sfUiCache: Typeface? = null

    /** Called once from Application.onCreate; later calls with any context are fine too. */
    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext ?: context
    }

    private fun load(context: Context?, res: Int): Typeface {
        val c = context ?: appContext
        if (context != null) init(context)
        return (c?.let { runCatching { ResourcesCompat.getFont(it, res) }.getOrNull() }) ?: Typeface.DEFAULT_BOLD
    }

    fun tann(context: Context? = null): Typeface = tannCache ?: load(context, R.font.ios_bold_tann).also { if (appContext != null) tannCache = it }
    fun sfUi(context: Context? = null): Typeface = sfUiCache ?: load(context, R.font.sfui_text_bold).also { if (appContext != null) sfUiCache = it }
}

/** Material 3 typography with every style set in the Hoisly body font. */
fun Typography.withHoislyFonts(): Typography {
    val f = HoislyFonts.Body
    fun TextStyle.h() = copy(fontFamily = f)
    return copy(
        displayLarge = displayLarge.h(), displayMedium = displayMedium.h(), displaySmall = displaySmall.h(),
        headlineLarge = headlineLarge.h(), headlineMedium = headlineMedium.h(), headlineSmall = headlineSmall.h(),
        titleLarge = titleLarge.h(), titleMedium = titleMedium.h(), titleSmall = titleSmall.h(),
        bodyLarge = bodyLarge.h(), bodyMedium = bodyMedium.h(), bodySmall = bodySmall.h(),
        labelLarge = labelLarge.h(), labelMedium = labelMedium.h(), labelSmall = labelSmall.h(),
    )
}

/**
 * Put this around the content of every Compose root (Activity, overlay window, service window). Any text that does not
 * name a font itself - Text, TextField labels, buttons, dialogs, menus - then uses the Hoisly font instead of the phone's.
 */
@Composable
fun HoislyFontScope(content: @Composable () -> Unit) {
    val typography = MaterialTheme.typography.withHoislyFonts()
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        shapes = MaterialTheme.shapes,
        typography = typography,
    ) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = HoislyFonts.Body)) { content() }
    }
}
