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
    private val levels = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    private fun prefs(context: android.content.Context) = context.getSharedPreferences("bold_clock_widget", 0)

    fun level(context: android.content.Context, id: String): ClockGlassLevel =
        ClockGlassLevel.entries.getOrElse(levels[id] ?: prefs(context).getInt("${id}_level", 0)) { ClockGlassLevel.Clear }

    fun set(context: android.content.Context, id: String, level: ClockGlassLevel) {
        levels[id] = level.ordinal
        prefs(context).edit().putInt("${id}_level", level.ordinal).apply()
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
            fontRes = if (entry.size == com.hoisly.launcher.data.WidgetSize.Medium) R.font.hoisly_lock_clock else R.font.hoisly_lock_tall,
            weight = 0f,
            // Sedang & besar: angka tinggi memenuhi kotak. Kecil: bentuk angka asli (pendek).
            stretch = entry.size != com.hoisly.launcher.data.WidgetSize.Medium,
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
                    // Android 12 ke bawah: jam selalu solid, tanpa pilihan kaca.
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        Text("Tipe kaca", style = MaterialTheme.typography.labelMedium)
                        ClockGlassLevel.entries.forEach { value ->
                            val label = if (value == ClockGlassLevel.Strong) "Blur kuat" else value.label
                            Text(
                                (if (value == level) "●  " else "○  ") + label,
                                Modifier.fillMaxWidth().clickable {
                                    ClockWidgetGlass.set(context, entry.id, value)
                                }.padding(vertical = 6.dp),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Bias tepi", Modifier.weight(1f))
                            Switch(checked = refraction, onCheckedChange = {
                                refraction = it
                                prefs.edit().putBoolean("${entry.id}_refraction", it).apply()
                            })
                        }
                    }
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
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
