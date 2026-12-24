package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.data.WidgetSize
import java.time.Instant
import java.time.ZoneId

/*
 * Quote widget (ported from the Scriptable "MyQuotes" script). Works offline: it shows a built-in quote that changes
 * every day, or the text the user typed (tap the widget to edit it).
 */

private class QuoteText(val text: String, val author: String)

/** Built in, so the widget works offline; the Scriptable original loaded its quotes from a Google Sheet. */
private val Quotes = listOf(
    QuoteText("Well begun is half done.", "Aristotle"),
    QuoteText("Fall seven times, stand up eight.", "Japanese proverb"),
    QuoteText("The journey of a thousand miles begins with one step.", "Lao Tzu"),
    QuoteText("It always seems impossible until it's done.", "Nelson Mandela"),
    QuoteText("Know thyself.", "Delphic maxim"),
    QuoteText("No man ever steps in the same river twice.", "Heraclitus"),
    QuoteText("We suffer more in imagination than in reality.", "Seneca"),
    QuoteText("The unexamined life is not worth living.", "Socrates"),
    QuoteText("Do what you can, with what you have, where you are.", "Theodore Roosevelt"),
    QuoteText("You have power over your mind, not outside events.", "Marcus Aurelius"),
    QuoteText("He who has a why to live can bear almost any how.", "Friedrich Nietzsche"),
    QuoteText("Waste no more time arguing what a good man should be. Be one.", "Marcus Aurelius"),
    QuoteText("Patience is bitter, but its fruit is sweet.", "Aristotle"),
    QuoteText("The only thing we have to fear is fear itself.", "Franklin D. Roosevelt"),
    QuoteText("Make today count.", "Hiosly"),
)

/** The font colours the script drew from its dark-theme colour pairs, one per day. */
private val QuoteAccents = listOf(
    Color(0xFFFFEB3B), Color(0xFF00FFD5), Color(0xFFDDFFAA), Color(0xFFFFB6C1),
    Color(0xFF00E5FF), Color(0xFFE0FF4F), Color(0xFFF1C8A0), Color(0xFF8BDF64),
)

/** The daily quote the widget shows when the user has not written one (also the starting text of the editor). */
fun dailyQuote(size: WidgetSize, epochDay: Long): Pair<String, String> {
    // Small widgets only get the short ones.
    val pool = if (size == WidgetSize.Small) Quotes.filter { it.text.length <= 52 } else Quotes
    val quote = pool[(epochDay % pool.size).toInt()]
    return quote.text to quote.author
}

/**
 * A quote: the user's own [customText] / [customAuthor] when set, otherwise one that changes every day.
 * Tapping the widget on the home screen opens the editor (see the Quote case of the widget tap).
 */
@Composable
internal fun QuoteWidget(size: WidgetSize, customText: String? = null, customAuthor: String? = null) {
    val now by rememberNow(60_000)
    val fg = LocalWidgetForeground.current
    val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val (dailyText, dailyAuthor) = dailyQuote(size, day)
    val text = customText?.takeIf { it.isNotBlank() } ?: dailyText
    val author = if (customText.isNullOrBlank()) dailyAuthor else customAuthor.orEmpty()
    val accent = QuoteAccents[(day % QuoteAccents.size).toInt()]
    val small = size == WidgetSize.Small
    val large = size == WidgetSize.Large
    // A longer text steps down in size so it still fits the card.
    val fontSize = when {
        small -> if (text.length > 70) 13.sp else 16.sp
        large -> if (text.length > 160) 22.sp else 28.sp
        else -> if (text.length > 90) 18.sp else 22.sp
    }
    Column(Modifier.fillMaxSize().padding(if (small) 16.dp else 20.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text("“", color = accent, fontSize = 44.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
        Text(
            text,
            color = fg,
            fontSize = fontSize,
            fontWeight = FontWeight.SemiBold,
            lineHeight = fontSize * 1.22f,
            maxLines = if (large) 9 else if (small) 5 else 4,
            overflow = TextOverflow.Ellipsis,
        )
        if (author.isNotBlank()) {
            Text("— $author", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text("", fontSize = 12.sp)
        }
    }
}
