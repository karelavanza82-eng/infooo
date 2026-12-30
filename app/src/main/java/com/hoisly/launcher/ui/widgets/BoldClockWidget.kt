package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.aurora.AuroraSlider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.lockscreen.GlassClock
import com.hoisly.launcher.lockscreen.LockDate
import com.hoisly.launcher.lockscreen.clockParts
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val DEFAULT_WIDGET_CLOCK_BRIGHTNESS = 0.7f

/**
 * Big clock widget: the SAME tall glass clock and date as the lock screen ([GlassClock] / [LockDate]),
 * not a second implementation. It fills the widget (Small, Medium or Large) and has no card behind it.
 * Long-press to change how bright / see-through the glass is; the value is kept per placed widget.
 */
@Composable
internal fun BoldClockWidget(entry: WidgetEntry) {
    val context = LocalContext.current
    val prefs = remember(entry.id) { context.getSharedPreferences("bold_clock_widget", 0) }
    var brightness by remember(entry.id) {
        mutableFloatStateOf(prefs.getFloat("${entry.id}_brightness", DEFAULT_WIDGET_CLOCK_BRIGHTNESS).coerceIn(0f, 1f))
    }
    var draft by remember(entry.id) { mutableFloatStateOf(brightness) }
    var settingsOpen by remember(entry.id) { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(entry.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    // Recomputed only when the minute changes, like on the lock screen.
    val minuteKey = now / 60_000L
    val parts = remember(minuteKey) {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        clockParts(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), is24Hour = true)
    }
    val dayKey = now / 3_600_000L
    val dateText = remember(dayKey) {
        val locale = Locale.getDefault()
        SimpleDateFormat("EEEE, d MMM", locale).format(Date(now)).replaceFirstChar { it.titlecase(locale) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            // Watches only (never consumes): a tap on the date or the digits reaches the home screen and opens the clock.
            .passiveLongPress(entry.id, entry.id) {
                draft = brightness
                settingsOpen = true
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockDate(dateText, lockColor = false)
        Spacer(Modifier.height(4.dp))
        GlassClock(
            text = parts.text,
            brightness = brightness,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }

    if (settingsOpen) {
        com.hoisly.launcher.ui.glass.GlassAlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text(stringResource(R.string.bold_clock_customize)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kecerahan jam", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Transparan", style = MaterialTheme.typography.labelSmall)
                        AuroraSlider(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        Text("Terang", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("${(draft * 100).roundToInt()}%", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    brightness = draft
                    prefs.edit().putFloat("${entry.id}_brightness", brightness).apply()
                    settingsOpen = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        settingsOpen = false
                        WidgetColors.editing = entry.id
                    }) { Text("Ubah warna") }
                    TextButton(onClick = { settingsOpen = false }) { Text(stringResource(R.string.action_cancel)) }
                }
            },
        )
    }
}
