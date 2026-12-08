package com.hoisly.launcher.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.ui.widgets.dailyQuote
import java.time.LocalDate

/**
 * Editor of a Quote widget: the quote text and the author. Saving a blank text (or "Daily quote") puts the widget back
 * to the quote that changes every day. [entry] null = closed.
 */
@Composable
internal fun QuoteEditDialog(entry: WidgetEntry?, onSave: (text: String?, author: String?) -> Unit, onDismiss: () -> Unit) {
    if (entry == null) return
    val daily = remember(entry.id) { dailyQuote(entry.size, LocalDate.now().toEpochDay()) }
    var text by remember(entry.id) { mutableStateOf(entry.quoteText ?: daily.first) }
    var author by remember(entry.id) { mutableStateOf(if (entry.quoteText != null) entry.quoteAuthor.orEmpty() else daily.second) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(stringResource(R.string.widget_quote_edit_title), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(280) },
                    label = { Text(stringResource(R.string.widget_quote_edit_text)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it.take(60) },
                    label = { Text(stringResource(R.string.widget_quote_edit_author)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text, author) }) { Text(stringResource(R.string.widget_quote_edit_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(null, null) }) { Text(stringResource(R.string.widget_quote_edit_reset)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.widget_quote_edit_cancel)) }
            }
        },
    )
}
