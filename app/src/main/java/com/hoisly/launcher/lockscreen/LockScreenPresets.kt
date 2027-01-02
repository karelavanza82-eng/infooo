package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WeatherCondition
import com.hoisly.launcher.data.WeatherRepository
import com.hoisly.launcher.data.WeatherState
import com.hoisly.launcher.data.displayTemperature

/**
 * Lock-screen presets. A preset decides the clock theme (font, colours, layout), the banner / widget
 * set and the bottom row. Wallpapers of the original KLCK files are NOT part of a preset: the wallpaper
 * is always the one the user picked (or the system one).
 *
 * IOS_GLASS is the original look; the ColorOS 16 V1 / V2 / V3 presets are rebuilt natively from the
 * KLCK files (same fonts, texts, colours and widget set).
 */
enum class LockPreset(val id: String, val label: String, val hint: String) {
    IOS_GLASS("ios_glass", "Hoisly 1", "Jam mendatar 02:27 + notifikasi + widget baterai"),
    /** Hoisly 2: jam disusun ke bawah (02 / 27) di kiri, tanpa notifikasi; logo Spotify + TikTok dan widget baterai di kanan. */
    HOISLY_2("hoisly_2", "Hoisly 2", "Jam disusun ke bawah (02 / 27), tanpa notifikasi"),
    /**
     * Hoisly 3: the same as Hoisly 1 (notifications, music, battery widget, shortcuts, flashlight / camera) but with a simple
     * solid red SF bold look: date on top, the clock, and a row of three editable widgets (countdown, points ring, prayer time)
     * right below the clock.
     */
    HOISLY_3("hoisly_3", "Hoisly 3", "Seperti Hoisly 1, jam & tanggal SF bold merah + widget di bawah jam"),
    COLOROS_V1("coloros_v1", "ColorOS 16 V1", "Jam tumpuk jam/menit, widget baterai + cuaca"),
    COLOROS_V2("coloros_v2", "ColorOS 16 V2", "Jam emas mendatar, teks banner"),
    COLOROS_V3("coloros_v3", "ColorOS 16 V3", "Jam tegak + kolom cuaca, hari, baterai");

    companion object {
        /** Hoisly 2 and Hoisly 3 were removed: a saved choice of either one falls back to Hoisly 1. */
        private val removed = setOf(HOISLY_2.id, HOISLY_3.id)

        fun from(id: String): LockPreset = if (id in removed) IOS_GLASS else values().firstOrNull { it.id == id } ?: IOS_GLASS

        /** The presets the lock-screen picker offers (Hoisly 2, Hoisly 3 and the old ColorOS presets are no longer offered). */
        val picker: List<LockPreset> = listOf(IOS_GLASS)
    }
}

val LockSfFont: FontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi
val LockRotheFont = FontFamily(Font(R.font.lock_rothefight))
val LockDisclaimerFont = FontFamily(Font(R.font.lock_disclaimer))
val LockHyFont = FontFamily(Font(R.font.lock_hywenhei))

/** What the preset layouts need from the screen. */
class PresetData(
    val clock: ClockParts,
    val batteryLevel: Int,
    val charging: Boolean,
    val weather: WeatherState,
    val dayName: String,
    val owner: String,
)

// ------------------------------------------------------------------ small shared pieces

@Composable
private fun PresetCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.wallpaperGlass(shape, tint = Color.White.copy(alpha = 0.07f), border = Color(0x81AAAAAA)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun rememberLockWeather(): WeatherState {
    val context = LocalContext.current
    val repo = remember { WeatherRepository.get(context) }
    val state by repo.state.collectAsState()
    LaunchedEffect(Unit) { runCatching { repo.refreshIfStale() } }
    return state
}

private fun conditionIcon(c: WeatherCondition): ImageVector = when (c) {
    WeatherCondition.Clear, WeatherCondition.MainlyClear -> Icons.Rounded.WbSunny
    WeatherCondition.Drizzle, WeatherCondition.Rain, WeatherCondition.FreezingRain, WeatherCondition.Showers -> Icons.Rounded.WaterDrop
    WeatherCondition.Snow, WeatherCondition.SnowShowers -> Icons.Rounded.AcUnit
    WeatherCondition.Thunderstorm -> Icons.Rounded.Bolt
    else -> Icons.Rounded.Cloud
}

private fun conditionLabel(c: WeatherCondition): String = when (c) {
    WeatherCondition.Clear -> "Cerah"
    WeatherCondition.MainlyClear -> "Cerah berawan"
    WeatherCondition.PartlyCloudy -> "Berawan sebagian"
    WeatherCondition.Cloudy -> "Berawan"
    WeatherCondition.Fog -> "Berkabut"
    WeatherCondition.Drizzle -> "Gerimis"
    WeatherCondition.Rain, WeatherCondition.Showers -> "Hujan"
    WeatherCondition.FreezingRain -> "Hujan beku"
    WeatherCondition.Snow, WeatherCondition.SnowShowers -> "Salju"
    WeatherCondition.Thunderstorm -> "Badai petir"
}

private fun tempText(w: WeatherState): String =
    w.forecast?.let { "${displayTemperature(it.temperature, w.fahrenheit)}°${if (w.fahrenheit) "F" else "C"}" } ?: "--°"

/** V1 / V2: phone icon, name and a progress bar with the percentage. */
@Composable
private fun BatteryBarCard(name: String, level: Int, modifier: Modifier = Modifier, showIcon: Boolean = true) {
    PresetCard(modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showIcon) {
                Icon(Icons.Rounded.Smartphone, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(46.dp))
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(name, color = Color.White.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfFont, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                Text(if (level < 0) "—" else "$level%", color = Color.White.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.End),
                    style = TextStyle(fontFamily = LockSfFont, fontSize = 10.sp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                    Box(Modifier.fillMaxWidth(if (level < 0) 0f else level / 100f).height(5.dp).clip(CircleShape).background(Color.White))
                }
            }
        }
    }
}

@Composable
private fun WeatherWideCard(weather: WeatherState, modifier: Modifier = Modifier) {
    PresetCard(modifier) {
        val f = weather.forecast
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(conditionIcon(f?.condition ?: WeatherCondition.Cloudy), null, tint = Color.White, modifier = Modifier.size(46.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(tempText(weather), color = Color.White, style = TextStyle(fontFamily = LockSfFont, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                Text(f?.let { conditionLabel(it.condition) } ?: "Atur kota di Pengaturan", color = Color.White.copy(alpha = 0.85f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = LockSfFont, fontSize = 11.sp))
            }
        }
    }
}

/** V3 right column: weather, day name and a battery ring. */
@Composable
private fun SideColumn(data: PresetData, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PresetCard(Modifier.width(78.dp).height(62.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(conditionIcon(data.weather.forecast?.condition ?: WeatherCondition.Cloudy), null, tint = Color.White, modifier = Modifier.size(30.dp))
                Text(tempText(data.weather), color = Color.White, style = TextStyle(fontFamily = LockSfFont, fontSize = 15.sp, fontWeight = FontWeight.Bold))
            }
        }
        PresetCard(Modifier.width(78.dp).height(62.dp)) {
            Text(data.dayName, color = Color.White.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Clip,
                style = TextStyle(fontFamily = LockSfFont, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
        }
        PresetCard(Modifier.width(78.dp).height(62.dp)) {
            Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                val fraction = if (data.batteryLevel < 0) 0f else data.batteryLevel / 100f
                Canvas(Modifier.size(46.dp)) {
                    val w = 3.dp.toPx()
                    val arc = Size(size.width - w, size.height - w)
                    drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(w / 2, w / 2), arc, style = Stroke(w))
                    drawArc(if (data.charging) Color(0xFF4CD964) else Color.White, -90f, 360f * fraction, false, Offset(w / 2, w / 2), arc, style = Stroke(w, cap = StrokeCap.Round))
                }
                Text(if (data.batteryLevel < 0) "—" else "${data.batteryLevel}%", color = Color.White,
                    style = TextStyle(fontFamily = LockSfFont, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

private fun selectedLockFont(id: String, fallback: Int): Int = when (id) {
    "custom" -> if (fallback == R.font.hoisly_lock_date) fallback else CustomClockFont.res
    "tall" -> R.font.hoisly_lock_tall
    "sf" -> R.font.lock_sf_ui
    "rothe" -> R.font.lock_rothefight
    "disclaimer" -> R.font.lock_disclaimer
    "hy" -> R.font.lock_hywenhei
    "antonio" -> if (fallback == R.font.hoisly_lock_date) R.font.lock_sf_ui else R.font.lock_antonio
    "bebas" -> if (fallback == R.font.hoisly_lock_date) R.font.lock_sf_ui else R.font.lock_bebas
    else -> fallback
}

// ------------------------------------------------------------------ header + bodies

/** Lock icon and date, coloured per preset ("3 Feb 2026" in the originals). Tapping the lock opens the unlock step. */
@Composable
fun PresetHeader(preset: LockPreset, dateText: String, onUnlock: () -> Unit, prefs: LockScreenPreferences = LockScreenPreferences()) {
    val color = when (preset) {
        LockPreset.COLOROS_V1 -> Color(0xFFA9B6FF)
        LockPreset.COLOROS_V3 -> Color(0xFFA9D2FF)
        else -> Color(0xFFE9E4D0)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (prefs.showDate) {
            Spacer(Modifier.height(8.dp))
            Text(dateText, color = color, maxLines = 1,
                style = TextStyle(fontFamily = when (prefs.clockFont) {
                    "sf" -> LockSfFont
                    "rothe" -> LockRotheFont
                    "disclaimer" -> LockDisclaimerFont
                    "hy" -> LockHyFont
                    "antonio", "bebas" -> LockSfFont
                    else -> LockSfFont
                }, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
        }
    }
}

/** The clock / banner / widget area of a ColorOS preset. [brightness] drives the glass clocks. */
@Composable
fun PresetBody(preset: LockPreset, data: PresetData, prefs: LockScreenPreferences, modifier: Modifier = Modifier) {
    val owner = prefs.ownerName.ifBlank { data.owner }
    when (preset) {
        LockPreset.COLOROS_V1 -> BodyV1(data, prefs, owner, modifier)
        LockPreset.COLOROS_V2 -> BodyV2(data, prefs, owner, modifier)
        LockPreset.COLOROS_V3 -> BodyV3(data, prefs, owner, modifier)
        LockPreset.IOS_GLASS, LockPreset.HOISLY_2, LockPreset.HOISLY_3 -> Unit
    }
}

@Composable
private fun BodyV1(data: PresetData, prefs: LockScreenPreferences, owner: String, modifier: Modifier) {
    val lavender = Color(0xFFC9D2FF)
    Box(modifier.fillMaxWidth().height(300.dp)) {
        GlassClock(
            data.clock.hours.padStart(2, '0'), prefs.clockBrightness,
            Modifier.align(Alignment.TopStart).padding(start = 22.dp).width(125.dp).height(140.dp),
            fontRes = selectedLockFont(prefs.clockFont, R.font.lock_rothefight), tint = lavender,
        )
        GlassClock(
            data.clock.minutes, prefs.clockBrightness,
            Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 150.dp).width(125.dp).height(140.dp),
            fontRes = selectedLockFont(prefs.clockFont, R.font.lock_rothefight), tint = Color(0xFFD2473B),
        )
        Column(Modifier.align(Alignment.TopEnd).padding(end = 22.dp, top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(prefs.bannerText.ifBlank { "自由" }, color = lavender.copy(alpha = 0.9f), maxLines = 1,
                style = TextStyle(fontFamily = LockRotheFont, fontSize = 62.sp, fontWeight = FontWeight.Bold))
            Text("生活", color = Color(0xFFFF4A2B).copy(alpha = 0.78f), maxLines = 1,
                style = TextStyle(fontFamily = LockRotheFont, fontSize = 62.sp, fontWeight = FontWeight.Bold))
        }
        if (prefs.showWidgets) {
            Column(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp).width(172.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BatteryBarCard(owner, data.batteryLevel, Modifier.fillMaxWidth().height(58.dp))
                WeatherWideCard(data.weather, Modifier.fillMaxWidth().height(58.dp))
            }
        }
    }
}

@Composable
private fun BodyV2(data: PresetData, prefs: LockScreenPreferences, owner: String, modifier: Modifier) {
    val gold = Color(0xFFF9C942)
    Box(modifier.fillMaxWidth().height(250.dp)) {
        Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp)) {
            Text(prefs.bannerText.ifBlank { "FINANCIAL FREEDOM" }, maxLines = 1, color = Color(0xFFF3EBC4),
                style = TextStyle(fontFamily = LockHyFont, fontSize = 27.sp, fontWeight = FontWeight.Bold))
            Text("财务自由", maxLines = 1, color = gold,
                style = TextStyle(fontFamily = LockHyFont, fontSize = 44.sp, fontWeight = FontWeight.Bold))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp)) {
            if (prefs.showWidgets) {
                BatteryBarCard(owner, data.batteryLevel, Modifier.width(190.dp).height(46.dp), showIcon = false)
                Spacer(Modifier.height(4.dp))
            }
            Text(data.clock.text, maxLines = 1,
                style = TextStyle(
                    fontFamily = LockHyFont, fontSize = 70.sp, fontWeight = FontWeight.Bold,
                    brush = Brush.verticalGradient(listOf(Color(0xFFF7E49A), Color(0xFFC79A33))),
                ))
        }
    }
}

@Composable
private fun BodyV3(data: PresetData, prefs: LockScreenPreferences, owner: String, modifier: Modifier) {
    val ice = Color(0xFFBFD9FF)
    Box(modifier.fillMaxWidth().height(320.dp)) {
        Column(Modifier.align(Alignment.TopStart).padding(start = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            GlassClock(data.clock.hours, prefs.clockBrightness, Modifier.width(150.dp).height(100.dp), fontRes = selectedLockFont(prefs.clockFont, R.font.lock_disclaimer), tint = ice)
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) { Box(Modifier.size(7.dp).clip(CircleShape).background(ice.copy(alpha = 0.8f))) }
            }
            GlassClock(data.clock.minutes, prefs.clockBrightness, Modifier.width(150.dp).height(100.dp), fontRes = selectedLockFont(prefs.clockFont, R.font.lock_disclaimer), tint = ice)
        }
        if (prefs.showWidgets) SideColumn(data, Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 4.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp)) {
            Text(prefs.bannerText.ifBlank { "生活自由" }, maxLines = 1, color = Color(0xFFFF9C8F),
                style = TextStyle(fontFamily = LockSfFont, fontSize = 24.sp, fontWeight = FontWeight.Bold))
            Text(owner, maxLines = 1, color = Color.White,
                style = TextStyle(fontFamily = LockSfFont, fontSize = 26.sp, fontWeight = FontWeight.Bold))
        }
    }
}

// ------------------------------------------------------------------ bottom row

/** Two glass circles (flashlight, camera) around a centre label, then the home bar. Swipe up / tap the lock to unlock. */
@Composable
fun PresetBottomControls(
    preset: LockPreset,
    notificationCount: Int,
    owner: String,
    torchOn: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundGlassButton(R.drawable.lock_ic_flashlight, lit = torchOn, onClick = onTorch)
            Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).clickable(onClick = onNotifications).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (preset == LockPreset.COLOROS_V1) "• $notificationCount notifikasi" else owner,
                    color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfFont, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
            }
            RoundGlassButton(R.drawable.lock_ic_camera, lit = false, onClick = onCamera)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.width(130.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
        Spacer(Modifier.height(6.dp))
    }
}
