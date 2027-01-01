package com.hoisly.launcher.ui.widgets

import com.hoisly.launcher.ui.aurora.AuroraSlider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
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
import com.hoisly.launcher.lockscreen.ClearGlassClock
import com.hoisly.launcher.lockscreen.ClockGlassLevel
import com.hoisly.launcher.lockscreen.clockParts
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

private const val DEFAULT_WIDGET_TINT = 0.55f

/** Tipe kaca per widget jam; dipakai bersama widget, dialognya, dan panel warna supaya langsung berubah. */
internal object ClockWidgetGlass {
    private val levels = androidx.compose.runtime.mutableStateMapOf<String, Float>()
    private fun prefs(context: android.content.Context) = context.getSharedPreferences("bold_clock_widget", 0)

    fun level(context: android.content.Context, id: String): ClockGlassLevel =
        ClockGlassLevel.of(levels[id] ?: prefs(context).getFloat("${id}_amount", 0.45f))

    fun set(context: android.content.Context, id: String, level: ClockGlassLevel) {
        levels[id] = level.amount
        prefs(context).edit().putFloat("${id}_amount", level.amount).apply()
    }
}

/**
 * Jam Tebal di Home: kaca (bias tepi) yang sama dengan jam lock screen, tetapi setelannya SENDIRI per widget
 * (tipe kaca, bias, warna, kepekatan warna). Setelan lock screen tidak dibaca dan tidak diubah.
 */
@Composable
internal fun BoldClockWidget(entry: WidgetEntry) {
    val context = LocalContext.current
    val prefs = remember(entry.id) { context.getSharedPreferences("bold_clock_widget", 0) }
    val level = ClockWidgetGlass.level(context, entry.id)
    var refraction by remember(entry.id) { mutableStateOf(prefs.getBoolean("${entry.id}_refraction", true)) }
    var tintStrength by remember(entry.id) {
        mutableFloatStateOf(prefs.getFloat("${entry.id}_tint", DEFAULT_WIDGET_TINT).coerceIn(0f, 1f))
    }
    var settingsOpen by remember(entry.id) { mutableStateOf(false) }
    WidgetColors.load(context)
    WidgetColors.textOnly.add(entry.id)
    val color = WidgetColors.text(entry.id)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(entry.id) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    // Recomputed only when the minute changes, like on the lock screen.
    val minuteKey = now / 60_000L
    val hour12 = com.hoisly.launcher.lockscreen.Hour12.on(context)
    val parts = remember(minuteKey, hour12) {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        clockParts(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), is24Hour = !hour12)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            // Watches only (never consumes): a tap on the date or the digits reaches the home screen and opens the clock.
            .passiveLongPress(entry.id, entry.id) { settingsOpen = true },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ClearGlassClock(
            text = parts.text,
            custom = color,
            modifier = Modifier.fillMaxWidth().weight(1f),
            fontRes = R.font.hoisly_lock_clock,
            weight = 0f,
            stretch = false,
            squash = { 0f },
            levelOverride = level,
            refractionOverride = refraction,
            tintStrength = tintStrength,
        )
    }

    if (settingsOpen) {
        com.hoisly.launcher.ui.glass.GlassAlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text(stringResource(R.string.bold_clock_customize)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Format 12 jam", Modifier.weight(1f))
                        Switch(checked = com.hoisly.launcher.lockscreen.Hour12.on(context), onCheckedChange = {
                            com.hoisly.launcher.lockscreen.Hour12.set(context, it)
                        })
                    }
                    Text("Tipe kaca", style = MaterialTheme.typography.labelMedium)
                    Text("Transparan - Blur kuat  ${(level.amount * 100).toInt()}%")
                    com.hoisly.launcher.ui.aurora.AuroraSlider(
                        value = level.amount,
                        onValueChange = { ClockWidgetGlass.set(context, entry.id, ClockGlassLevel.of(it)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Bias tepi", Modifier.weight(1f))
                        Switch(checked = refraction, onCheckedChange = {
                            refraction = it
                            prefs.edit().putBoolean("${entry.id}_refraction", it).apply()
                        })
                    }
                    Text("Kepekatan warna: ${(tintStrength * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    AuroraSlider(
                        value = tintStrength,
                        onValueChange = {
                            tintStrength = it
                            prefs.edit().putFloat("${entry.id}_tint", it).apply()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { settingsOpen = false }) { Text("Selesai") }
            },
            dismissButton = {
                TextButton(onClick = {
                    settingsOpen = false
                    WidgetColors.editing = entry.id
                }) { Text("Ubah warna") }
            },
        )
    }
}
