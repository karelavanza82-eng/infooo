package com.hoisly.launcher.lockscreen

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.hoisly.launcher.data.WeatherState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  WIDGET KIND — tipe widget yang tersedia
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

enum class LockWidgetKind(val id: String, val label: String, val icon: ImageVector) {
    BATTERY("battery", "Baterai", Icons.Rounded.BatteryFull),
    NEXT_ALARM("alarm", "Alarm Berikutnya", Icons.Rounded.Alarm),
    DATE_PILL("date", "Tanggal", Icons.Rounded.CalendarToday),
    WEATHER("weather", "Cuaca", Icons.Rounded.Cloud),
    MUSIC("music", "Musik", Icons.Rounded.MusicNote),
    STOPWATCH("stopwatch", "Stopwatch", Icons.Rounded.Timer),
    STEP_COUNT("steps", "Langkah", Icons.Rounded.DirectionsWalk),
    FLASHLIGHT("flashlight", "Senter", Icons.Rounded.FlashlightOn),
    CAMERA("camera", "Kamera", Icons.Rounded.CameraAlt),
    ANALOG_CLOCK("analog_clock", "Jam Analog", Icons.Rounded.WatchLater),
    NOTIFICATION_COUNT("notif", "Notifikasi", Icons.Rounded.Notifications),
    CUSTOM_TEXT("text", "Teks Bebas", Icons.Rounded.TextFields);

    companion object {
        fun from(id: String) = values().firstOrNull { it.id == id } ?: BATTERY
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  WIDGET SLOT — satu widget yang ditempatkan user
//  Posisi & ukuran disimpan dalam unit "fraction of screen" (0–1) supaya
//  otomatis scale di berbagai resolusi.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

data class LockWidgetSlot(
    val id: String = UUID.randomUUID().toString(),
    val kind: LockWidgetKind = LockWidgetKind.BATTERY,
    /** Posisi X dari kiri layar, 0.0–1.0 */
    val xFraction: Float = 0.0f,
    /** Posisi Y dari atas layar, 0.0–1.0 */
    val yFraction: Float = 0.5f,
    /** Lebar widget relatif terhadap lebar layar, 0.05–1.0 */
    val widthFraction: Float = 0.45f,
    /** Tinggi widget relatif terhadap tinggi layar, 0.02–0.4 */
    val heightFraction: Float = 0.07f,
    /** Teks untuk CUSTOM_TEXT */
    val customText: String = "",
    /** Apakah widget ini diaktifkan */
    val enabled: Boolean = true,
)

// Serialisasi sederhana pakai JSON-like string agar bisa disimpan di SharedPreferences
// Format: id|kind|x|y|w|h|customText|enabled;...
fun List<LockWidgetSlot>.serialize(): String = joinToString(";") { s ->
    "${s.id}|${s.kind.id}|${s.xFraction}|${s.yFraction}|${s.widthFraction}|${s.heightFraction}|${s.customText.replace("|", "\\|")}|${s.enabled}"
}

fun String.deserializeSlots(): List<LockWidgetSlot> = if (isBlank()) emptyList() else
    split(";").mapNotNull { tok ->
        val p = tok.split("|")
        if (p.size < 8) null else runCatching {
            LockWidgetSlot(
                id = p[0],
                kind = LockWidgetKind.from(p[1]),
                xFraction = p[2].toFloat(),
                yFraction = p[3].toFloat(),
                widthFraction = p[4].toFloat(),
                heightFraction = p[5].toFloat(),
                customText = p[6].replace("\\|", "|"),
                enabled = p[7].toBoolean(),
            )
        }.getOrNull()
    }

// Default widget set mirip iOS lockscreen
val DEFAULT_LOCK_WIDGETS = listOf(
    LockWidgetSlot(
        kind = LockWidgetKind.BATTERY,
        xFraction = 0.04f, yFraction = 0.60f,
        widthFraction = 0.44f, heightFraction = 0.075f,
    ),
    LockWidgetSlot(
        kind = LockWidgetKind.NEXT_ALARM,
        xFraction = 0.52f, yFraction = 0.60f,
        widthFraction = 0.44f, heightFraction = 0.075f,
    ),
    LockWidgetSlot(
        kind = LockWidgetKind.DATE_PILL,
        xFraction = 0.04f, yFraction = 0.69f,
        widthFraction = 0.44f, heightFraction = 0.055f,
    ),
    LockWidgetSlot(
        kind = LockWidgetKind.WEATHER,
        xFraction = 0.52f, yFraction = 0.69f,
        widthFraction = 0.44f, heightFraction = 0.055f,
    ),
)

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  WIDGET LAYER — rendering semua widget di atas lockscreen
//  screenWidth/Height dalam px untuk konversi fraction ke posisi nyata.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun LockWidgetLayer(
    slots: List<LockWidgetSlot>,
    weather: WeatherState,
    editMode: Boolean = false,
    torchOn: Boolean = false,
    onTorch: () -> Unit = {},
    onCamera: () -> Unit = {},
    onSlotMoved: (id: String, xF: Float, yF: Float) -> Unit = { _, _, _ -> },
    onSlotResized: (id: String, wF: Float, hF: Float) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }

        slots.filter { it.enabled }.forEach { slot ->
            val slotW = with(density) { (screenW * slot.widthFraction).toDp() }
            val slotH = with(density) { (screenH * slot.heightFraction).toDp() }
            val slotX = with(density) { (screenW * slot.xFraction).toDp() }
            val slotY = with(density) { (screenH * slot.yFraction).toDp() }

            var dragOffset by remember(slot.id) { mutableStateOf(Offset.Zero) }

            val dragMod = if (editMode) {
                Modifier.pointerInput(slot.id) {
                    detectDragGestures(
                        onDragEnd = {
                            val newX = ((slotX.toPx() + dragOffset.x) / screenW).coerceIn(0f, 1f - slot.widthFraction)
                            val newY = ((slotY.toPx() + dragOffset.y) / screenH).coerceIn(0f, 1f - slot.heightFraction)
                            onSlotMoved(slot.id, newX, newY)
                            dragOffset = Offset.Zero
                        },
                    ) { _, delta -> dragOffset += delta }
                }
            } else Modifier

            Box(
                Modifier
                    .absoluteOffset(slotX + with(density) { dragOffset.x.toDp() }, slotY + with(density) { dragOffset.y.toDp() })
                    .width(slotW)
                    .height(slotH)
                    .then(dragMod),
            ) {
                LockWidgetContent(
                    slot = slot,
                    weather = weather,
                    torchOn = torchOn,
                    onTorch = onTorch,
                    onCamera = onCamera,
                    editMode = editMode,
                    modifier = Modifier.fillMaxSize(),
                )

                // Edit mode: border + resize handle
                if (editMode) {
                    Box(
                        Modifier.fillMaxSize()
                            .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    )
                    // Resize handle (kanan-bawah)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(20.dp)
                            .background(Color.White.copy(alpha = 0.6f), CircleShape)
                            .pointerInput(slot.id) {
                                detectDragGestures { _, delta ->
                                    val newW = (slot.widthFraction + delta.x / screenW).coerceIn(0.15f, 0.95f)
                                    val newH = (slot.heightFraction + delta.y / screenH).coerceIn(0.04f, 0.40f)
                                    onSlotResized(slot.id, newW, newH)
                                }
                            },
                    )
                }
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  WIDGET CONTENT — isi tiap jenis widget
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
private fun LockWidgetContent(
    slot: LockWidgetSlot,
    weather: WeatherState,
    torchOn: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    editMode: Boolean,
    modifier: Modifier = Modifier,
) {
    when (slot.kind) {
        LockWidgetKind.BATTERY     -> BatteryWidget(modifier)
        LockWidgetKind.NEXT_ALARM  -> NextAlarmWidget(modifier)
        LockWidgetKind.DATE_PILL   -> DatePillWidget(modifier)
        LockWidgetKind.WEATHER     -> WeatherSmallWidget(weather, modifier)
        LockWidgetKind.MUSIC       -> MusicMiniWidget(modifier)
        LockWidgetKind.STOPWATCH   -> StopwatchWidget(modifier, editMode)
        LockWidgetKind.STEP_COUNT  -> StepCountWidget(modifier)
        LockWidgetKind.FLASHLIGHT  -> FlashlightWidget(torchOn, onTorch, modifier)
        LockWidgetKind.CAMERA      -> CameraWidget(onCamera, modifier)
        LockWidgetKind.ANALOG_CLOCK -> AnalogClockMiniWidget(modifier)
        LockWidgetKind.NOTIFICATION_COUNT -> NotifCountWidget(modifier)
        LockWidgetKind.CUSTOM_TEXT -> CustomTextWidget(slot.customText, modifier)
    }
}

// ── Glass pill container (mirip iOS widget background) ───────────────────────

@Composable
private fun IosWidgetPill(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = Color.White,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .fillMaxSize()
            .wallpaperGlass(shape, tint = Color.White.copy(alpha = 0.12f), border = Color.White.copy(alpha = 0.22f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        content()
    }
}

@Composable
private fun IosWidgetSquare(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .fillMaxSize()
            .wallpaperGlass(shape, tint = Color.White.copy(alpha = 0.12f), border = Color.White.copy(alpha = 0.22f))
            .padding(10.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// ── Helpers ──────────────────────────────────────────────────────────────────

private val LabelStyle @Composable get() = TextStyle(
    fontFamily = LockRoundedFont,
    fontSize = 11.sp,
    color = Color.White.copy(alpha = 0.65f),
)
private val ValueStyle @Composable get() = TextStyle(
    fontFamily = LockRoundedFont,
    fontSize = 15.sp,
    fontWeight = FontWeight.SemiBold,
    color = Color.White,
)

// ── BATTERY ──────────────────────────────────────────────────────────────────

@Composable
private fun BatteryWidget(modifier: Modifier) {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        fun read(i: Intent?) {
            val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            level = if (l < 0 || scale <= 0) -1 else l * 100 / scale
            val s = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            charging = s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL
        }
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        read(context.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { runCatching { context.unregisterReceiver(r) } }
    }
    val ringColor = when {
        charging -> Color(0xFF4CD964)
        level in 0..19 -> Color(0xFFFF453A)
        else -> Color.White
    }
    IosWidgetPill(modifier) {
        // Ring arc
        Canvas(Modifier.size(26.dp)) {
            val w = 2.6.dp.toPx()
            val arc = Size(size.width - w, size.height - w)
            drawArc(Color.White.copy(alpha = 0.22f), 0f, 360f, false, Offset(w / 2, w / 2), arc, style = Stroke(w))
            drawArc(ringColor, -90f, 360f * ((level.coerceAtLeast(0)) / 100f), false, Offset(w / 2, w / 2), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(Modifier.weight(1f)) {
            Text("BATERAI", style = LabelStyle)
            Text(if (level < 0) "—" else "${level}%", style = ValueStyle)
        }
        if (charging) Icon(Icons.Rounded.BoltCircle, null, tint = Color(0xFF4CD964), modifier = Modifier.size(14.dp))
    }
}

// Fallback icon yang ada di Material
private val Icons.Rounded.BoltCircle get() = Icons.Rounded.Bolt

// ── NEXT ALARM ───────────────────────────────────────────────────────────────

@Composable
private fun NextAlarmWidget(modifier: Modifier) {
    val context = LocalContext.current
    val alarmText = remember {
        try {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) am?.nextAlarmClock else null
            if (info != null) {
                val sdf = SimpleDateFormat(
                    if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a",
                    Locale.getDefault(),
                )
                sdf.format(Date(info.triggerTime))
            } else "Tidak ada"
        } catch (_: Exception) { "—" }
    }
    IosWidgetPill(modifier, icon = Icons.Rounded.Alarm) {
        Column(Modifier.weight(1f)) {
            Text("ALARM", style = LabelStyle)
            Text(alarmText, style = ValueStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ── DATE PILL ────────────────────────────────────────────────────────────────

@Composable
private fun DatePillWidget(modifier: Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); now = System.currentTimeMillis() }
    }
    val dateStr = remember(now / 86_400_000L) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault())
            .format(Date(now))
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    IosWidgetPill(modifier, icon = Icons.Rounded.CalendarToday) {
        Text(dateStr, style = ValueStyle, modifier = Modifier.weight(1f), maxLines = 1)
    }
}

// ── WEATHER ──────────────────────────────────────────────────────────────────

@Composable
private fun WeatherSmallWidget(weather: WeatherState, modifier: Modifier) {
    val f = weather.forecast
    val temp = f?.let {
        "${it.temperature.toInt()}°${if (weather.fahrenheit) "F" else "C"}"
    } ?: "—"
    IosWidgetPill(modifier, icon = Icons.Rounded.Cloud) {
        Column(Modifier.weight(1f)) {
            Text("CUACA", style = LabelStyle)
            Text(temp, style = ValueStyle)
        }
    }
}

// ── MUSIC MINI ───────────────────────────────────────────────────────────────

@Composable
private fun MusicMiniWidget(modifier: Modifier) {
    IosWidgetPill(modifier, icon = Icons.Rounded.MusicNote) {
        Text("Musik", style = ValueStyle, modifier = Modifier.weight(1f))
    }
}

// ── STOPWATCH ────────────────────────────────────────────────────────────────

@Composable
private fun StopwatchWidget(modifier: Modifier, editMode: Boolean) {
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var startMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(running) {
        if (running) {
            startMs = System.currentTimeMillis() - elapsed
            while (running) {
                elapsed = System.currentTimeMillis() - startMs
                delay(100)
            }
        }
    }

    val minutes = elapsed / 60000
    val seconds = (elapsed % 60000) / 1000
    val tenths = (elapsed % 1000) / 100

    IosWidgetPill(modifier, icon = Icons.Rounded.Timer) {
        Column(Modifier.weight(1f)) {
            Text("STOPWATCH", style = LabelStyle)
            Text(
                String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths),
                style = ValueStyle,
            )
        }
        if (!editMode) {
            Text(
                if (running) "STOP" else "START",
                style = LabelStyle.copy(color = if (running) Color(0xFFFF453A) else Color(0xFF4CD964)),
                modifier = Modifier.clickable { running = !running },
            )
        }
    }
}

// ── STEP COUNT ───────────────────────────────────────────────────────────────

@Composable
private fun StepCountWidget(modifier: Modifier) {
    // Real step count butuh ACTIVITY_RECOGNITION permission + SensorManager
    // Ini placeholder yang bisa diganti dengan implementasi nyata
    IosWidgetPill(modifier, icon = Icons.Rounded.DirectionsWalk) {
        Column(Modifier.weight(1f)) {
            Text("LANGKAH", style = LabelStyle)
            Text("—", style = ValueStyle)   // TODO: SensorManager step counter
        }
    }
}

// ── FLASHLIGHT ───────────────────────────────────────────────────────────────

@Composable
private fun FlashlightWidget(torchOn: Boolean, onTorch: () -> Unit, modifier: Modifier) {
    IosWidgetPill(
        modifier.clickable { onTorch() },
        icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
        iconTint = if (torchOn) Color(0xFFFFD60A) else Color.White,
    ) {
        Text(if (torchOn) "Mati" else "Senter", style = ValueStyle, modifier = Modifier.weight(1f))
    }
}

private val Icons.Rounded.FlashlightOff get() = Icons.Rounded.FlashlightOn // fallback

// ── CAMERA ───────────────────────────────────────────────────────────────────

@Composable
private fun CameraWidget(onCamera: () -> Unit, modifier: Modifier) {
    IosWidgetPill(
        modifier.clickable { onCamera() },
        icon = Icons.Rounded.CameraAlt,
    ) {
        Text("Kamera", style = ValueStyle, modifier = Modifier.weight(1f))
    }
}

// ── ANALOG CLOCK MINI ────────────────────────────────────────────────────────

@Composable
private fun AnalogClockMiniWidget(modifier: Modifier) {
    IosWidgetSquare(modifier) {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) { delay(1000); now = System.currentTimeMillis() }
        }
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(Color.White.copy(alpha = 0.12f), r)

            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val sec = cal.get(Calendar.SECOND)
            val min = cal.get(Calendar.MINUTE) + sec / 60f
            val hr = cal.get(Calendar.HOUR) + min / 60f

            // Hour hand
            drawLine(
                Color.White, center,
                Offset(center.x + r * 0.4f * kotlin.math.sin(Math.toRadians(hr * 30.0).toFloat()),
                       center.y - r * 0.4f * kotlin.math.cos(Math.toRadians(hr * 30.0).toFloat())),
                strokeWidth = r * 0.09f, cap = StrokeCap.Round,
            )
            // Minute hand
            drawLine(
                Color.White, center,
                Offset(center.x + r * 0.65f * kotlin.math.sin(Math.toRadians(min * 6.0).toFloat()),
                       center.y - r * 0.65f * kotlin.math.cos(Math.toRadians(min * 6.0).toFloat())),
                strokeWidth = r * 0.06f, cap = StrokeCap.Round,
            )
            // Second hand
            drawLine(
                Color(0xFFFF9F0A), center,
                Offset(center.x + r * 0.8f * kotlin.math.sin(Math.toRadians(sec * 6.0).toFloat()),
                       center.y - r * 0.8f * kotlin.math.cos(Math.toRadians(sec * 6.0).toFloat())),
                strokeWidth = r * 0.03f, cap = StrokeCap.Round,
            )
            drawCircle(Color.White, r * 0.055f)
        }
    }
}

// ── NOTIFICATION COUNT ───────────────────────────────────────────────────────

@Composable
private fun NotifCountWidget(modifier: Modifier) {
    IosWidgetPill(modifier, icon = Icons.Rounded.Notifications) {
        // Count datang dari LockScreenNotifications — dikaitkan via callback nantinya
        Text("Notifikasi", style = ValueStyle, modifier = Modifier.weight(1f))
    }
}

// ── CUSTOM TEXT ──────────────────────────────────────────────────────────────

@Composable
private fun CustomTextWidget(text: String, modifier: Modifier) {
    IosWidgetPill(modifier) {
        Text(
            text.ifBlank { "Teks…" },
            style = ValueStyle,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
