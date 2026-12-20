package org.iosclone.keyboard.view

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import org.iosclone.keyboard.R

/**
 * v139: the Hoisly keyboard's own text (suggestions, menus, panels, settings) uses the same two Hoisly fonts as the
 * launcher: iOS Bold TANN and SF UI Text Bold. Never the phone's system font.
 */
object HoislyKbFonts {
    @Volatile private var appContext: Context? = null
    @Volatile private var tannCache: Typeface? = null
    @Volatile private var sfUiCache: Typeface? = null

    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext ?: context
    }

    private fun load(context: Context?, res: Int): Typeface {
        if (context != null) init(context)
        val c = context ?: appContext
        return (c?.let { runCatching { ResourcesCompat.getFont(it, res) }.getOrNull() }) ?: Typeface.DEFAULT_BOLD
    }

    fun tann(context: Context? = null): Typeface =
        tannCache ?: load(context, R.font.ios_bold_tann).also { if (appContext != null) tannCache = it }

    fun sfUi(context: Context? = null): Typeface =
        sfUiCache ?: load(context, R.font.sfui_text_bold).also { if (appContext != null) sfUiCache = it }

    private val weights = listOf(
        FontWeight.Thin, FontWeight.ExtraLight, FontWeight.Light, FontWeight.Normal, FontWeight.Medium,
        FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black,
    )
    val TannFamily: FontFamily = FontFamily(weights.map { Font(R.font.ios_bold_tann, it) })
    val SfUiFamily: FontFamily = FontFamily(weights.map { Font(R.font.sfui_text_bold, it) })
}

/** Compose roots of the keyboard (settings screens) use this so Text without its own font gets the Hoisly font. */
@Composable
fun HoislyKbFontScope(content: @Composable () -> Unit) {
    ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = HoislyKbFonts.SfUiFamily)) { content() }
}
