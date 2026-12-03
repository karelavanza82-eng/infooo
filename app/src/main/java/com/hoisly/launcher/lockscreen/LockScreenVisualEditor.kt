package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.SideEffect
import android.view.WindowManager
import com.hoisly.launcher.R
import kotlin.math.abs

private data class ClockFontChoice(val id: String, val sample: String, val resource: Int)

private val clockFontChoices = listOf(
    ClockFontChoice("original", "09:41", R.font.hoisly_lock_clock),
    ClockFontChoice("sf", "09:41", R.font.lock_sf_ui),
    ClockFontChoice("rothe", "09:41", R.font.lock_rothefight),
    ClockFontChoice("hy", "09:41", R.font.lock_hywenhei),
    ClockFontChoice("disclaimer", "09:41", R.font.lock_disclaimer),
)

private enum class CustomizerPage { HOME, CLOCK, WIDGETS, NOTIFICATIONS, WALLPAPER }

@Composable
internal fun LockScreenVisualEditor(
    prefs: LockScreenPreferences,
    onWallpaper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val dialogView = LocalView.current
    SideEffect {
        val window = (dialogView.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.setDimAmount(.12f)
            val attributes = window.attributes
            attributes.blurBehindRadius = 34
            window.attributes = attributes
        }
    }
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    var page by remember { mutableStateOf(CustomizerPage.HOME) }
    var brightness by remember { mutableFloatStateOf(prefs.clockBrightness) }
    var offsetY by remember { mutableFloatStateOf(prefs.clockOffsetY) }
    var width by remember { mutableFloatStateOf(prefs.clockWidthFraction) }
    var height by remember { mutableFloatStateOf(prefs.clockHeightFraction) }

    LaunchedEffect(prefs) {
        brightness = prefs.clockBrightness
        offsetY = prefs.clockOffsetY
        width = prefs.clockWidthFraction
        height = prefs.clockHeightFraction
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 470.dp)
                    .background(Color(0xB82A3030), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .border(1.dp, Color.White.copy(alpha = .20f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (page == CustomizerPage.HOME) "Kustomisasi" else pageTitle(page),
                        color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (page == CustomizerPage.HOME) "Selesai" else "Kembali",
                        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            if (page == CustomizerPage.HOME) onDismiss() else page = CustomizerPage.HOME
                        }.padding(8.dp),
                    )
                }

                // Keep a compact live preview visible while the separate editor page is open.
                Box(
                    Modifier.fillMaxWidth().height(164.dp)
                        .background(Color(0xFF263B38), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (wallpaper != null) {
                        Image(wallpaper!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .16f)))
                    } else {
                        Box(Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color(0xFF1E3B40), Color(0xFF507D66), Color(0xFF203B35)))
                        ))
                    }
                    if (page == CustomizerPage.CLOCK) {
                        GlassClock(
                            text = "09:41",
                            brightness = brightness,
                            modifier = Modifier.fillMaxWidth(width.coerceIn(.35f, 1f))
                                .height((height * 250f).coerceIn(70f, 138f).dp)
                                .pointerInput(width, height) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        // Drag sideways to change width; vertically to change clock height.
                                        val nextWidth = (width + drag.x / size.width).coerceIn(.35f, 1f)
                                        val nextHeight = (height + drag.y / 420f).coerceIn(.18f, .70f)
                                        width = nextWidth
                                        height = nextHeight
                                        LockScreenPreferences.update(context) {
                                            it.copy(clockWidthFraction = nextWidth, clockHeightFraction = nextHeight)
                                        }
                                    }
                                },
                            fontRes = clockFontChoices.firstOrNull { it.id == prefs.clockFont }?.resource ?: R.font.hoisly_lock_clock,
                            tint = lockClockTint(prefs.clockTint),
                        )
                    } else {
                        Text("09:41", color = Color.White.copy(alpha = .86f), fontSize = 55.sp,
                            style = TextStyle(fontFamily = FontFamily(Font(R.font.hoisly_lock_clock))))
                    }
                }

                when (page) {
                    CustomizerPage.HOME -> {
                        Text("Pilih bagian yang ingin diubah", color = Color.White.copy(alpha = .65f), fontSize = 12.sp)
                        CustomizerTile("Jam", "09:41", { page = CustomizerPage.CLOCK })
                        CustomizerTile("Widget", "▦", { page = CustomizerPage.WIDGETS })
                        CustomizerTile("Notifikasi", "▤", { page = CustomizerPage.NOTIFICATIONS })
                        CustomizerTile("Wallpaper", "▧", { page = CustomizerPage.WALLPAPER })
                    }
                    CustomizerPage.CLOCK -> {
                        // Clock-only controls: no widget or notification settings on this page.
                        EditorSectionTitle("GAYA")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("glass" to "09:41", "preset" to "09:41", "minimal" to "09:41").forEach { (id, sample) ->
                                SampleChoice(sample, prefs.clockStyle == id, Modifier.weight(1f)) {
                                    LockScreenPreferences.update(context) { it.copy(clockStyle = id) }
                                }
                            }
                        }
                        EditorSectionTitle("FONT")
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            clockFontChoices.forEach { choice ->
                                SampleChoice(
                                    choice.sample, prefs.clockFont == choice.id, Modifier.width(112.dp),
                                    font = FontFamily(Font(choice.resource)),
                                ) { LockScreenPreferences.update(context) { it.copy(clockFont = choice.id) } }
                            }
                        }
                        EditorSectionTitle("WARNA")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(
                                "white" to Color.White, "ice" to Color(0xFFD9F4FF),
                                "mint" to Color(0xFFB9FFD9), "blue" to Color(0xFF9FCBFF),
                                "violet" to Color(0xFFD7C2FF), "amber" to Color(0xFFFFE2AE),
                            ).forEach { (id, color) ->
                                Box(Modifier.size(34.dp).background(color, CircleShape)
                                    .then(if (prefs.clockTint == id) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                    .clickable { LockScreenPreferences.update(context) { it.copy(clockTint = id) } })
                            }
                        }
                        EditorSectionTitle("GESTURE UKURAN & POSISI")
                        Text("Geser jam pada pratinjau: kiri/kanan untuk lebar, atas/bawah untuk tinggi.",
                            color = Color.White.copy(alpha = .72f), fontSize = 12.sp)
                        GestureControlRow("Posisi vertikal", "Geser") {
                            val v = (offsetY + it).coerceIn(MIN_CLOCK_OFFSET_Y, MAX_CLOCK_OFFSET_Y)
                            offsetY = v
                            LockScreenPreferences.update(context) { p -> p.copy(clockOffsetY = v) }
                        }
                        GestureControlRow("Cahaya", "Geser") {
                            val v = (brightness + it / 500f).coerceIn(0f, 1f)
                            brightness = v
                            LockScreenPreferences.update(context) { p -> p.copy(clockBrightness = v) }
                        }
                    }
                    CustomizerPage.WIDGETS -> {
                        SwitchCustomizerRow("Widget baterai / cuaca", prefs.showWidgets) { v ->
                            LockScreenPreferences.update(context) { it.copy(showWidgets = v) }
                        }
                        SwitchCustomizerRow("Widget musik", prefs.showMusic) { v ->
                            LockScreenPreferences.update(context) { it.copy(showMusic = v) }
                        }
                    }
                    CustomizerPage.NOTIFICATIONS -> {
                        SwitchCustomizerRow("Tampilkan notifikasi", prefs.showNotifications) { v ->
                            LockScreenPreferences.update(context) { it.copy(showNotifications = v) }
                        }
                        EditorSectionTitle("MODEL NOTIFIKASI")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SampleChoice("▤", prefs.notificationStyle == "glass", Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(notificationStyle = "glass") }
                            }
                            SampleChoice("▰", prefs.notificationStyle == "compact", Modifier.weight(1f)) {
                                LockScreenPreferences.update(context) { it.copy(notificationStyle = "compact") }
                            }
                        }
                    }
                    CustomizerPage.WALLPAPER -> {
                        CustomizerTile("Pilih wallpaper", "▧", onWallpaper)
                        if (prefs.wallpaperUri.isNotBlank()) {
                            CustomizerTile("Gunakan wallpaper sistem", "↺") {
                                LockScreenPreferences.update(context) { it.copy(wallpaperUri = "") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun pageTitle(page: CustomizerPage): String = when (page) {
    CustomizerPage.CLOCK -> "Jam"
    CustomizerPage.WIDGETS -> "Widget"
    CustomizerPage.NOTIFICATIONS -> "Notifikasi"
    CustomizerPage.WALLPAPER -> "Wallpaper"
    CustomizerPage.HOME -> "Kustomisasi"
}

@Composable
private fun CustomizerTile(title: String, sample: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .075f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(sample, color = Color.White, fontSize = 22.sp, modifier = Modifier.width(58.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SampleChoice(
    sample: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    font: FontFamily = FontFamily.Default,
    onClick: () -> Unit,
) {
    Box(
        modifier.background(Color.White.copy(alpha = .07f), RoundedCornerShape(15.dp))
            .then(if (selected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(15.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 17.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(sample, color = Color.White, fontSize = 23.sp, maxLines = 1,
            style = TextStyle(fontFamily = font, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SwitchCustomizerRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .07f), RoundedCornerShape(15.dp))
            .clickable { onChange(!checked) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(width = 42.dp, height = 25.dp)
            .background(if (checked) Color.White.copy(alpha = .85f) else Color.White.copy(alpha = .18f), CircleShape)
            .padding(3.dp), contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(19.dp).background(if (checked) Color(0xFF33423C) else Color.White, CircleShape))
        }
    }
}

@Composable
private fun GestureControlRow(title: String, hint: String, onDrag: (Float) -> Unit) {
    var accumulated by remember { mutableFloatStateOf(0f) }
    Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .07f), RoundedCornerShape(14.dp))
        .pointerInput(title) {
            detectDragGestures { change, drag ->
                change.consume()
                onDrag(drag.x)
            }
        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(hint, color = Color.White.copy(alpha = .55f), fontSize = 12.sp)
    }
}

@Composable
private fun EditorSectionTitle(text: String) {
    Text(text, color = Color.White.copy(alpha = .65f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
}
