package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akira.island.ui.Perms
import com.hoisly.launcher.R
import com.hoisly.launcher.statusbar.StatusBarColorMode
import com.hoisly.launcher.statusbar.StatusBarPreferences
import com.hoisly.launcher.statusbar.StatusBarState
import com.hoisly.launcher.statusbar.StatusBarStore
import com.hoisly.launcher.statusbar.StatusBarView
import com.hoisly.launcher.statusbar.SystemIconHider
import kotlin.math.roundToInt

private val PreviewState = StatusBarState(time = "1:55", silent = true, signalLevel = 3, networkLabel = "5G", cellularData = true, wifiConnected = true, wifiLevel = 3, batteryPercent = 69, charging = true, bluetooth = true, alarm = true, headphones = true, bluetoothAudio = true, headsetBattery = 78, vpn = true, location = true)
private const val GRANT_COMMAND = "adb shell pm grant com.hoisly.launcher android.permission.WRITE_SECURE_SETTINGS"

/** Status bar settings: switch, live preview, colour mode, visible elements, size and spacing. */
@Composable
fun StatusBarSettingsScreen(onBack: () -> Unit, onOpenHideStatusBar: () -> Unit) {
    val context = LocalContext.current
    remember { StatusBarStore.init(context) }
    val prefs by StatusBarStore.state.collectAsStateWithLifecycle()
    var accessibility by remember { mutableStateOf(Perms.accessibility(context)) }
    var secureGranted by remember { mutableStateOf(SystemIconHider.canWrite(context)) }
    LifecycleResumeEffect(Unit) {
        accessibility = Perms.accessibility(context)
        secureGranted = SystemIconHider.canWrite(context)
        onPauseOrDispose { }
    }
    fun save(change: (StatusBarPreferences) -> StatusBarPreferences) = StatusBarStore.update(change)

    // Sliders keep the dragged values in a draft (so the preview follows the finger) and save once released.
    var draft by remember(prefs) { mutableStateOf(prefs) }
    // The preview shows the set being edited: dragging a Duo slider previews Duo, a Normal slider previews the normal row.
    var previewDuo by remember { mutableStateOf<Boolean?>(null) }

    val status = when {
        !prefs.enabled -> R.string.statusbar_off
        !accessibility -> R.string.statusbar_need_service
        else -> R.string.statusbar_ready
    }

    SettingsPage(stringResource(R.string.statusbar_title), onBack) {
        item { StatusBarPreview(draft.copy(duoMode = previewDuo ?: prefs.duoMode)) }
        item { SectionGap() }
        item {
            SettingsCard {
                SwitchRow(stringResource(R.string.statusbar_enable), prefs.enabled, { value -> save { it.copy(enabled = value) } })
                NavRow(
                    Icons.Rounded.Accessibility,
                    stringResource(R.string.statusbar_service),
                    onClick = { Perms.openAccessibility(context) },
                    value = stringResource(if (accessibility) R.string.statusbar_allowed else R.string.statusbar_allow),
                    tileColor = SettingsStyle.Tile.Purple,
                )
            }
            SectionFooter(stringResource(status))
        }
        item { SectionHeader(stringResource(R.string.statusbar_section_color)) }
        item {
            SettingsCard {
                Column(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 12.dp)) {
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.statusbar_color_auto),
                            stringResource(R.string.statusbar_color_black),
                            stringResource(R.string.statusbar_color_white),
                        ),
                        selectedIndex = prefs.colorMode.ordinal,
                        onSelect = { index -> save { it.copy(colorMode = StatusBarColorMode.entries[index]) } },
                    )
                }
            }
            SectionFooter(stringResource(R.string.statusbar_color_footer))
        }
        item { SectionHeader("Mode") }
        item {
            SettingsCard {
                SwitchRow("Mode iOS Duo", prefs.duoMode, { v -> previewDuo = null; save { it.copy(duoMode = v) } })
            }
            SectionFooter("Wi-Fi di tengah, baterai melingkar di sekelilingnya (makin pendek sesuai persen), sinyal jadi titik-titik di bawah Wi-Fi. Ikon lain seperti mode pesawat ikut merapat dengan animasi.")
        }
        item { SectionHeader(stringResource(R.string.statusbar_section_elements)) }
        item {
            SettingsCard {
                SwitchRow(stringResource(R.string.statusbar_show_silent), prefs.showSilent, { v -> save { it.copy(showSilent = v) } })
                SwitchRow(stringResource(R.string.statusbar_show_signal), prefs.showSignal, { v -> save { it.copy(showSignal = v) } })
                if (prefs.showSignal) StyleChoiceRow(IconKind.Signal, stringResource(R.string.statusbar_signal_style), prefs.signalStyle) { v -> save { it.copy(signalStyle = v) } }
                SwitchRow(stringResource(R.string.statusbar_show_network), prefs.showNetworkLabel, { v -> save { it.copy(showNetworkLabel = v) } })
                SwitchRow(stringResource(R.string.statusbar_show_wifi), prefs.showWifi, { v -> save { it.copy(showWifi = v) } })
                if (prefs.showWifi) StyleChoiceRow(IconKind.Wifi, stringResource(R.string.statusbar_wifi_style), prefs.wifiStyle) { v -> save { it.copy(wifiStyle = v) } }
                SwitchRow(stringResource(R.string.statusbar_show_battery), prefs.showBattery, { v -> save { it.copy(showBattery = v) } })
                if (prefs.showBattery) StyleChoiceRow(IconKind.Battery, stringResource(R.string.statusbar_battery_style), prefs.batteryStyle) { v -> save { it.copy(batteryStyle = v) } }
                SwitchRow("Bluetooth", prefs.showBluetooth, { v -> save { it.copy(showBluetooth = v) } })
                SwitchRow("Alarm", prefs.showAlarm, { v -> save { it.copy(showAlarm = v) } })
                SwitchRow("Headphone", prefs.showHeadphones, { v -> save { it.copy(showHeadphones = v) } })
                SwitchRow("VPN", prefs.showVpn, { v -> save { it.copy(showVpn = v) } })
                SwitchRow("Lokasi", prefs.showLocation, { v -> save { it.copy(showLocation = v) } })
            }
            SectionFooter("Di Mode iOS Duo semua indikator (lonceng senyap, 4G/5G, mode pesawat, Bluetooth, VPN, alarm, lokasi) pindah ke kiri. Di kanan hanya jam, Wi-Fi, sinyal, dan baterai.")
        }
        // ---- One size per element. Nothing here changes any other element.
        item { SectionHeader("Ukuran per ikon · Mode normal") }
        item {
            SettingsCard {
                for ((key, title) in ELEMENT_TITLES) {
                    ElementSizeRow(title, prefs.elementScale(key, false)) { v -> previewDuo = false; save { it.withElementScale(key, false, v) } }
                }
            }
            SectionFooter("Setiap ikon punya ukuran sendiri. Menggeser Bluetooth tidak mengubah ikon lain.")
        }
        item { SectionHeader("Ukuran per ikon · Mode iOS Duo") }
        item {
            SettingsCard {
                for ((key, title) in ELEMENT_TITLES) {
                    if (key == "signal" || key == "battery") continue // they live inside the ring: use "Ikon kanan · Mode iOS Duo"
                    ElementSizeRow(title, prefs.elementScale(key, true)) { v -> previewDuo = true; save { it.withElementScale(key, true, v) } }
                }
            }
            SectionFooter("Terpisah dari mode normal. Ukuran cincin (sinyal + baterai) diatur di bagian Ikon kanan · Mode iOS Duo.")
        }
        // ---- Clock, normal mode: its own weight, size, side margin and vertical position.
        item { SectionHeader("Jam · Mode normal") }
        item {
            SettingsCard {
                ClockWeightRow(prefs.clockWeight) { w -> previewDuo = false; save { it.copy(clockWeight = w) } }
                LayoutSliders(
                    scale = prefs.clockScale, padding = prefs.clockPadding, offset = prefs.clockVerticalOffset,
                    onLive = { sc, pd, of -> previewDuo = false; draft = draft.copy(clockScale = sc, clockPadding = pd, clockVerticalOffset = of) },
                    onSave = { sc, pd, of -> save { it.copy(clockScale = sc, clockPadding = pd, clockVerticalOffset = of) } },
                )
            }
            SectionFooter("Dipakai hanya saat Mode iOS Duo mati: jam di pojok kiri. Terpisah dari jam Mode iOS Duo dan dari ikon di kanan.")
        }

        // ---- Clock, iOS Duo mode.
        item { SectionHeader("Jam · Mode iOS Duo") }
        item {
            SettingsCard {
                ClockWeightRow(prefs.clockDuoWeight) { w -> previewDuo = true; save { it.copy(clockDuoWeight = w) } }
                LayoutSliders(
                    scale = prefs.clockDuoScale, padding = prefs.clockDuoPadding, offset = prefs.clockDuoVerticalOffset,
                    paddingTitle = "Jarak ke ikon",
                    onLive = { sc, pd, of -> previewDuo = true; draft = draft.copy(clockDuoScale = sc, clockDuoPadding = pd, clockDuoVerticalOffset = of) },
                    onSave = { sc, pd, of -> save { it.copy(clockDuoScale = sc, clockDuoPadding = pd, clockDuoVerticalOffset = of) } },
                )
            }
            SectionFooter("Dipakai hanya saat Mode iOS Duo aktif: jam berada di samping ikon. Jarak ke ikon mengatur seberapa jauh jam dari lingkaran baterai. Pratinjau di atas ikut Mode iOS Duo saat kamu menggeser.")
        }

        // ---- Right-hand icons, normal mode.
        item { SectionHeader(stringResource(R.string.statusbar_section_normal)) }
        item {
            SettingsCard {
                LayoutSliders(
                    scale = prefs.scale, padding = prefs.sidePadding, offset = prefs.verticalOffset,
                    onLive = { sc, pd, of -> previewDuo = false; draft = draft.copy(scale = sc, sidePadding = pd, verticalOffset = of) },
                    onSave = { sc, pd, of -> save { it.copy(scale = sc, sidePadding = pd, verticalOffset = of) } },
                )
            }
            SectionFooter(stringResource(R.string.statusbar_normal_footer))
        }

        // ---- Right-hand icons, iOS Duo mode.
        item { SectionHeader(stringResource(R.string.statusbar_section_duo)) }
        item {
            SettingsCard {
                LayoutSliders(
                    scale = prefs.duoScale, padding = prefs.duoPadding, offset = prefs.duoVerticalOffset,
                    onLive = { sc, pd, of -> previewDuo = true; draft = draft.copy(duoScale = sc, duoPadding = pd, duoVerticalOffset = of) },
                    onSave = { sc, pd, of -> save { it.copy(duoScale = sc, duoPadding = pd, duoVerticalOffset = of) } },
                )
            }
            SectionFooter(stringResource(R.string.statusbar_duo_footer))
        }
        item { SectionHeader(stringResource(R.string.statusbar_section_system)) }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.VisibilityOff,
                    "Hide Status Bar",
                    onClick = onOpenHideStatusBar,
                    value = "Shizuku",
                    tileColor = SettingsStyle.Tile.Indigo,
                )
                SwitchRow(
                    stringResource(R.string.statusbar_hide_system),
                    prefs.hideSystemIcons && secureGranted,
                    { v -> if (secureGranted) save { it.copy(hideSystemIcons = v) } },
                )
            }
            SectionFooter("Pengaturan Hide Status Bar memakai mesin CleanBar di dalam Hoisly. Izin Shizuku diberikan kepada Hoisly, bukan aplikasi CleanBar terpisah.")
            SectionFooter(
                if (secureGranted) stringResource(R.string.statusbar_hide_system_footer)
                else stringResource(R.string.statusbar_hide_system_grant, GRANT_COMMAND),
            )
        }
        item { SectionGap() }
        item {
            SettingsCard {
                NavRow(
                    Icons.Rounded.RestartAlt,
                    stringResource(R.string.statusbar_reset),
                    onClick = { save { StatusBarPreferences(enabled = it.enabled, hideSystemIcons = it.hideSystemIcons) } },
                    tileColor = SettingsStyle.Tile.Red,
                    showChevron = false,
                )
            }
        }
    }
}

private val ELEMENT_TITLES = listOf(
    "bell" to "Lonceng senyap / Jangan Ganggu",
    "label" to "Jenis jaringan (5G, 4G)",
    "plane" to "Mode pesawat",
    "bluetooth" to "Bluetooth",
    "vpn" to "VPN",
    "alarm" to "Alarm",
    "location" to "Lokasi",
    "headphones" to "Headphone",
    "signal" to "Sinyal",
    "wifi" to "Wi-Fi",
    "battery" to "Baterai",
)

/** Size slider of ONE element. Saved when released. */
@Composable
private fun ElementSizeRow(title: String, value: Float, onSave: (Float) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value) }
    SliderRow(
        title = title,
        value = v,
        valueText = "${(v * 100).roundToInt()}%",
        onValueChange = { v = it },
        onValueChangeFinished = { v = (v * 20).roundToInt() / 20f; onSave(v) },
        valueRange = StatusBarPreferences.ELEMENT_SCALE_RANGE,
    )
}

/** Weight picker of one clock set (regular / medium / semibold / bold). */
@Composable
private fun ClockWeightRow(weight: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = SettingsStyle.RowPadding, vertical = 12.dp)) {
        RowTitle(stringResource(R.string.statusbar_clock_weight))
        Box(Modifier.height(8.dp))
        SegmentedControl(
            options = listOf(
                stringResource(R.string.statusbar_weight_regular),
                stringResource(R.string.statusbar_weight_medium),
                stringResource(R.string.statusbar_weight_semibold),
                stringResource(R.string.statusbar_weight_bold),
            ),
            selectedIndex = StatusBarPreferences.CLOCK_WEIGHTS.indexOf(weight).coerceAtLeast(0),
            onSelect = { index -> onSelect(StatusBarPreferences.CLOCK_WEIGHTS[index]) },
        )
    }
}

/** Size, side margin and vertical position of ONE layout set. Each set (clock / normal / duo) gets its own instance. */
@Composable
private fun LayoutSliders(
    scale: Float,
    padding: Float,
    offset: Float,
    onLive: (Float, Float, Float) -> Unit,
    onSave: (Float, Float, Float) -> Unit,
    paddingTitle: String? = null,
) {
    var sc by remember(scale) { mutableFloatStateOf(scale) }
    var pd by remember(padding) { mutableFloatStateOf(padding) }
    var of by remember(offset) { mutableFloatStateOf(offset) }
    fun commit() {
        sc = (sc * 20).roundToInt() / 20f
        pd = pd.roundToInt().toFloat()
        of = of.roundToInt().toFloat()
        onSave(sc, pd, of)
    }
    SliderRow(
        title = stringResource(R.string.statusbar_size),
        value = sc,
        valueText = "${(sc * 100).roundToInt()}%",
        onValueChange = { sc = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.SCALE_RANGE,
    )
    SliderRow(
        title = paddingTitle ?: stringResource(R.string.statusbar_side_padding),
        value = pd,
        valueText = "${pd.roundToInt()} dp",
        onValueChange = { pd = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.SIDE_PADDING_RANGE,
    )
    SliderRow(
        title = stringResource(R.string.statusbar_vertical_offset),
        value = of,
        valueText = "${of.roundToInt()} dp",
        onValueChange = { of = it; onLive(sc, pd, of) },
        onValueChangeFinished = { commit() },
        valueRange = StatusBarPreferences.VERTICAL_OFFSET_RANGE,
    )
}

/** Light and dark sample of the bar with the current options applied, so changes are visible at once. */
@Composable
private fun StatusBarPreview(prefs: StatusBarPreferences) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) {
        PreviewStrip(prefs, background = Color(0xFFE3DAD0), black = true)
        PreviewStrip(prefs, background = Color(0xFF0B0B0F), black = false)
    }
}

@Composable
private fun PreviewStrip(prefs: StatusBarPreferences, background: Color, black: Boolean) {
    Box(Modifier.fillMaxWidth().height(44.dp).background(background)) {
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(44.dp),
            factory = { StatusBarView(it).also { view -> view.state = PreviewState } },
            update = { view ->
                view.applyPrefs(prefs)
                view.setBlackIcons(black, animate = false)
            },
        )
    }
}

private enum class IconKind { Signal, Wifi, Battery }

/** Icon designs directly under an element's switch: "Bawaan" keeps the original glyph, "iOS" is the reference design. */
@Composable
private fun StyleChoiceRow(kind: IconKind, title: String, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = SettingsStyle.RowPadding, vertical = 10.dp)) {
        Text(title, color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Bawaan" to 0, "iOS" to 1).forEach { (label, style) ->
                val on = selected == style
                Column(
                    Modifier.width(96.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(BorderStroke(if (on) 2.dp else 1.dp, if (on) Color(0xFF30D158) else Color.White.copy(alpha = 0.16f)), RoundedCornerShape(14.dp))
                        .clickable { onSelect(style) }
                        .padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AndroidView(
                        modifier = Modifier.width(96.dp).height(34.dp),
                        factory = { StatusBarView(it) },
                        update = { view ->
                            val pad = when (kind) { IconKind.Battery -> 34f; else -> 38f }
                            view.state = PreviewState.copy(time = "", silent = false, doNotDisturb = false, charging = false, bluetooth = false, alarm = false, headphones = false, vpn = false, airplane = false, wifiConnected = true)
                            view.applyPrefs(
                                StatusBarPreferences(
                                    showSilent = false, showNetworkLabel = false, showBluetooth = false, showAlarm = false, showHeadphones = false, showVpn = false,
                                    showSignal = kind == IconKind.Signal, showWifi = kind == IconKind.Wifi, showBattery = kind == IconKind.Battery,
                                    signalStyle = if (kind == IconKind.Signal) style else 0,
                                    wifiStyle = if (kind == IconKind.Wifi) style else 0,
                                    batteryStyle = if (kind == IconKind.Battery) style else 0,
                                    sidePadding = pad,
                                ),
                            )
                            view.setBlackIcons(false, animate = false)
                        },
                    )
                    Text(label, color = Color.White.copy(alpha = if (on) 1f else 0.6f), fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}
