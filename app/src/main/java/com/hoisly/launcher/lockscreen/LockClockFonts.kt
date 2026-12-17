package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R

/** One typeface of the lock-screen clock (every file of font.zip: SF UI Display and SF UI Text). */
internal class LockClockFont(val id: String, val label: String, val res: Int)

/**
 * All fonts the lock-screen clock can use. The old Hoisly clock font and the old picker entries
 * (SF UI / Rothefight / Disclaimer / Hywenhei) are gone from the clock; [DEFAULT] replaces "original".
 */
internal object LockClockFonts {
    const val DEFAULT = "display_bold"

    val all: List<LockClockFont> = listOf(
        LockClockFont("display_ultralight", "Display Ultralight", R.font.sfui_display_ultralight),
        LockClockFont("display_thin", "Display Thin", R.font.sfui_display_thin),
        LockClockFont("display_light", "Display Light", R.font.sfui_display_light),
        LockClockFont("display_regular", "Display Regular", R.font.sfui_display_regular),
        LockClockFont("display_medium", "Display Medium", R.font.sfui_display_medium),
        LockClockFont("display_semibold", "Display Semibold", R.font.sfui_display_semibold),
        LockClockFont("display_bold", "Display Bold", R.font.sfui_display_bold),
        LockClockFont("display_heavy", "Display Heavy", R.font.sfui_display_heavy),
        LockClockFont("display_black", "Display Black", R.font.sfui_display_black),
        LockClockFont("text_light", "Text Light", R.font.sfui_text_light),
        LockClockFont("text_regular", "Text Regular", R.font.sfui_text_regular),
        LockClockFont("text_medium", "Text Medium", R.font.sfui_text_medium),
        LockClockFont("text_semibold", "Text Semibold", R.font.sfui_text_semibold),
        LockClockFont("text_bold", "Text Bold", R.font.sfui_text_bold),
        LockClockFont("text_heavy", "Text Heavy", R.font.sfui_text_heavy),
        LockClockFont("text_light_italic", "Text Light Italic", R.font.sfui_text_lightitalic),
        LockClockFont("text_regular_italic", "Text Regular Italic", R.font.sfui_text_regularitalic),
        LockClockFont("text_medium_italic", "Text Medium Italic", R.font.sfui_text_mediumitalic),
        LockClockFont("text_semibold_italic", "Text Semibold Italic", R.font.sfui_text_semibolditalic),
        LockClockFont("text_bold_italic", "Text Bold Italic", R.font.sfui_text_bolditalic),
        LockClockFont("text_heavy_italic", "Text Heavy Italic", R.font.sfui_text_heavyitalic),
    )

    private val ids = all.map { it.id }.toSet()

    /** Saved values from before this change ("original", "sf", "rothe" ...) fall back to [DEFAULT]. */
    fun sanitize(id: String): String = if (id in ids) id else DEFAULT

    fun res(id: String): Int = all.firstOrNull { it.id == id }?.res ?: all.first { it.id == DEFAULT }.res

    fun family(id: String): FontFamily = FontFamily(Font(res(id)))
}

/**
 * Live preview row of the clock fonts, shown in the colour panel directly above Terang / Gelap / Bawaan / Berwarna.
 * Every card draws [sample] (the real time) in its own font; the chosen one is highlighted.
 */
@Composable
internal fun LockClockFontPicker(ink: Color, selected: String, sample: String, onSelect: (String) -> Unit) {
    val state = rememberLazyListState()
    val current = LockClockFonts.sanitize(selected)
    LaunchedEffect(Unit) {
        val index = LockClockFonts.all.indexOfFirst { it.id == current }
        if (index > 1) state.scrollToItem(index - 1)
    }
    Column(Modifier.fillMaxWidth()) {
        Text("Font jam", color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), state = state) {
            items(LockClockFonts.all, key = { it.id }) { font ->
                val sel = font.id == current
                val shape = RoundedCornerShape(18.dp)
                Column(
                    Modifier
                        .width(112.dp)
                        .clip(shape)
                        .background(if (sel) Color.White else ink.copy(alpha = 0.10f))
                        .border(BorderStroke(if (sel) 2.dp else 0.dp, if (sel) Color(0xFF2F8CE8) else Color.Transparent), shape)
                        .clickable { onSelect(font.id) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        sample,
                        color = if (sel) Color(0xFF1C1C1E) else ink,
                        maxLines = 1,
                        style = TextStyle(fontFamily = FontFamily(Font(font.res)), fontSize = 30.sp, textAlign = TextAlign.Center),
                    )
                    Box(Modifier.height(4.dp))
                    Text(
                        font.label,
                        color = if (sel) Color(0xFF1C1C1E) else ink.copy(alpha = 0.75f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
