package com.hoisly.launcher.ui.home

import com.hoisly.launcher.ui.theme.rememberIosFling
import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter
import com.hoisly.launcher.ui.widgets.refRows
import com.hoisly.launcher.data.WidgetKind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import com.hoisly.launcher.ui.theme.Text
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
import com.hoisly.launcher.ui.widgets.RefConfig
import com.hoisly.launcher.ui.widgets.RefMode
import com.hoisly.launcher.ui.widgets.RefPalette
import com.hoisly.launcher.ui.widgets.RefText
import com.hoisly.launcher.ui.widgets.refConfig
import java.time.LocalDate

/**
 * Editor of a Countdown or Countdown list widget: title, emoji, date (picked from a calendar), kind, card colour,
 * text colour and, for a single countdown, its background photo. [entry] null = closed.
 * The result is one encoded line per row, saved through the same path as a Quote's text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RefEditDialog(
    entry: WidgetEntry?,
    onPickPhoto: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    if (entry == null) return
    val list = entry.kind == WidgetKind.CountdownList
    // Saveable: the photo picker may recreate the activity while the editor is open.
    var raw by rememberSaveable(entry.id) {
        mutableStateOf((if (list) refRows(entry.quoteText) else listOf(entry.refConfig())).joinToString("\n") { it.encode() })
    }
    var row by rememberSaveable(entry.id) { mutableStateOf(0) }
    var picking by rememberSaveable(entry.id) { mutableStateOf(false) }
    val rows = raw.split('\n').map { RefConfig.parse(it, keepBlank = true) }
    val index = row.coerceIn(0, rows.lastIndex)
    val cfg = rows[index]

    fun update(next: RefConfig) {
        raw = rows.toMutableList().also { it[index] = next }.joinToString("\n") { it.encode() }
    }

    fun <T : Enum<T>> next(current: T, all: Array<T>): T = all[(current.ordinal + 1) % all.size]

    com.hoisly.launcher.ui.glass.GlassAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(stringResource(R.string.ref_edit_title), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState(), flingBehavior = rememberIosFling()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (list) {
                    Row {
                        repeat(rows.size) { i ->
                            TextButton(onClick = { row = i }) {
                                Text(stringResource(R.string.ref_edit_row, i + 1), fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = cfg.title, onValueChange = { update(cfg.copy(title = it.take(40))) }, singleLine = true,
                    label = { Text(stringResource(R.string.ref_edit_name)) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cfg.emoji, onValueChange = { update(cfg.copy(emoji = it.take(4))) }, singleLine = true,
                    label = { Text(stringResource(R.string.ref_edit_emoji)) }, modifier = Modifier.width(110.dp),
                )
                TextButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    val date = LocalDate.ofEpochDay(cfg.epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                    Text("${stringResource(R.string.ref_edit_date)}: $date  ▸")
                }
                TextButton(onClick = {
                    val mode = next(cfg.mode, RefMode.entries.toTypedArray())
                    // An event's progress bar starts the day it becomes an event.
                    update(cfg.copy(mode = mode, startDay = if (mode == RefMode.EVENT) LocalDate.now().toEpochDay() else cfg.startDay))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.ref_edit_mode)}: ${stringResource(cfg.mode.labelRes)}  ▸")
                }
                // The list has one card colour, taken from its first row.
                if (!list || index == 0) {
                    TextButton(onClick = { update(cfg.copy(palette = next(cfg.palette, RefPalette.entries.toTypedArray()))) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${stringResource(R.string.ref_edit_palette)}: ${stringResource(cfg.palette.labelRes)}  ▸")
                    }
                }
                TextButton(onClick = { update(cfg.copy(text = next(cfg.text, RefText.entries.toTypedArray()))) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.ref_edit_text)}: ${stringResource(cfg.text.labelRes)}  ▸")
                }
                if (!list) {
                    TextButton(onClick = { onPickPhoto(entry.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.ref_edit_pick_photo))
                    }
                    if (entry.photo != null) {
                        TextButton(onClick = { onRemovePhoto(entry.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.ref_edit_remove_photo))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(rows.joinToString("\n") { it.copy(title = it.title.trim(), emoji = it.emoji.trim()).encode() })
            }) { Text(stringResource(R.string.ref_edit_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.ref_edit_reset)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.ref_edit_cancel)) }
            }
        },
    )

    if (picking) {
        // The picker works in UTC midnights, so epoch days convert without a time zone.
        val state = rememberDatePickerState(initialSelectedDateMillis = cfg.epochDay * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { update(cfg.copy(epochDay = Math.floorDiv(it, DAY_MS))) }
                    picking = false
                }) { Text(stringResource(R.string.ref_edit_save)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.ref_edit_cancel)) } },
        ) { DatePicker(state) }
    }
}

private const val DAY_MS = 86_400_000L
