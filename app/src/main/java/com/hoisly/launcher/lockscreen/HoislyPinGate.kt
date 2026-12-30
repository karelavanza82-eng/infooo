package com.hoisly.launcher.lockscreen

import android.content.Context
import android.content.Intent
import android.os.CancellationSignal
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What Settings asks the lock screen's passcode pad to do. */
enum class PinSetupAction { Create, Change, Reset }

/**
 * Hoisly PIN gate styled with the launcher's shared Liquid Glass renderer.
 * This is an app-level gate only; it is not a replacement for Android Keyguard.
 */
@Composable
fun HoislyPinGate(
    wallpaper: ImageBitmap?,
    onAuthenticated: () -> Unit,
    onDismiss: () -> Unit,
    /** Set when Settings sends the user here to create, change or remove the PIN; null for a normal unlock. */
    setup: PinSetupAction? = null,
    /** Called as soon as Cancel is tapped, so the lock screen returns WHILE the pad fades out. */
    onLeaving: () -> Unit = {},
) {
    val context = LocalContext.current
    // Liquid: isi tombol dibuat bening supaya lensanya terlihat; Frosted tetap seperti semula.
    val keyTint = if (com.hoisly.launcher.ui.glass.LocalGlassStyle.current.mode == com.hoisly.launcher.ui.glass.GlassMode.Liquid) .08f else .20f
    val configured = remember { HoislyPinSecurity.isConfigured(context) }
    // In setup mode an existing PIN is asked first (change / reset); creating a new one starts at "Create".
    val needsOld = setup != null && configured
    // Sesudah HP dinyalakan ulang, kode sandi diminta sekali dulu (seperti iOS), baru sidik jari / wajah aktif.
    val biometricEnrolled = remember { setup == null && configured && HoislyBiometric.isAvailable(context) }
    val passcodeRequired = remember { biometricEnrolled && !HoislyPinSecurity.passcodeEnteredThisBoot(context) }
    var verifiedOld by remember { mutableStateOf(!needsOld) }
    var firstPin by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var title by remember {
        mutableStateOf(when {
            setup != null && needsOld -> "Enter Old Passcode"
            setup != null || !configured -> "Create Passcode"
            else -> "Enter Passcode"
        })
    }
    var subtitle by remember {
        mutableStateOf(when {
            setup == PinSetupAction.Reset -> "Enter your current passcode to remove it"
            setup != null && needsOld -> "Enter your current passcode first"
            setup != null || !configured -> "Choose a passcode to protect Hoisly"
            passcodeRequired -> "Your passcode is required\nto enable Face ID"
            else -> ""
        })
    }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    // Jam animasi (ms); semua gerak diambil dari titik ukur video iOS.
    val time = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var authenticationStarted by remember { mutableStateOf(false) }
    // Kode lama tetap 4 digit; kode baru 6 digit seperti iOS.
    var length by remember { mutableIntStateOf(if (configured) HoislyPinSecurity.length(context) else 6) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { time.animateTo(800f, tween(800, easing = LinearEasing)) }

    fun reject(text: String) {
        entered = ""
        subtitle = text
        failed++
        scope.launch {
            shake.snapTo(0f)
            shake.animateTo(1f, spring(dampingRatio = 0.28f, stiffness = 850f))
            shake.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
        }
    }

    fun completeAuthentication() {
        if (authenticationStarted) return
        authenticationStarted = true
        scope.launch {
            // Let the PIN surface recede first. The lock screen then runs its own
            // calibrated exit curve before Home continues the same wallpaper motion.
            exit.animateTo(1f, tween(durationMillis = 170))
            onAuthenticated()
        }
    }

    fun press(digit: String) {
        if (authenticationStarted || entered.length >= length) return
        entered += digit
        if (entered.length == length) {
            if (setup != null && !verifiedOld) {
                if (HoislyPinSecurity.verify(context, entered)) {
                    if (setup == PinSetupAction.Reset) {
                        HoislyPinSecurity.clear(context)
                        HoislyPinSecurity.setEnabled(context, false)
                        completeAuthentication()
                    } else {
                        verifiedOld = true
                        length = 6
                        entered = ""
                        title = "Create Passcode"
                        subtitle = "Enter your new passcode"
                    }
                } else reject("Incorrect passcode. Please try again.")
            } else if (setup != null || !configured) {
                if (!confirm) {
                    firstPin = entered
                    entered = ""
                    confirm = true
                    title = "Confirm Passcode"
                    subtitle = "Enter your passcode again"
                } else if (entered == firstPin) {
                    HoislyPinSecurity.setPin(context, entered)
                    if (setup != null) HoislyPinSecurity.setEnabled(context, true)
                    completeAuthentication()
                } else {
                    firstPin = ""
                    confirm = false
                    title = "Create Passcode"
                    reject("Passcodes don't match. Try again")
                }
            } else {
                val pin = entered
                scope.launch {
                    val ok = withContext(Dispatchers.Default) { HoislyPinSecurity.verify(context, pin) }
                    // Sudah dihapus / diubah selagi dicek: abaikan hasilnya.
                    if (entered != pin || authenticationStarted) return@launch
                    if (ok) {
                        HoislyPinSecurity.markPasscodeEntered(context)
                        completeAuthentication()
                    } else reject("Incorrect passcode. Please try again.")
                }
            }
        }
    }

    fun cancel() {
        if (authenticationStarted) return
        authenticationStarted = true
        onLeaving()
        scope.launch {
            exit.animateTo(1f, tween(durationMillis = 200))
            onDismiss()
        }
    }

    // Sidik jari / wajah: dialog resmi Android, muncul setelah animasi selesai.
    if (biometricEnrolled && !passcodeRequired) {
        DisposableEffect(Unit) {
            val signal = CancellationSignal()
            val job = scope.launch {
                delay(900)
                HoislyBiometric.authenticate(context, signal) { completeAuthentication() }
            }
            onDispose {
                job.cancel()
                signal.cancel()
            }
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            // Sentuhan tidak boleh tembus ke lockscreen di bawahnya.
            .pointerInput(Unit) { detectTapGestures { } }
            .graphicsLayer {
                val p = exit.value
                alpha = 1f - p
                translationY = -18.dp.toPx() * p
            },
    ) {
        val w = maxWidth
        val h = maxHeight
        val keySize = minOf(w * 0.198f, h * 0.092f)
        val gapX = keySize * 0.25f
        val pitchY = h * 0.1143f
        val firstRow = h * 0.419f
        val unit = h / 852f

        Column(
            Modifier.fillMaxWidth().offset(y = h * 0.181f).graphicsLayer {
                alpha = PinMotion.appear(time.value, 300f)
                translationY = 12f * (1f - alpha) * unit.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Medium)
            Text(
                subtitle, color = Color.White, fontSize = 14.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).height(38.dp),
            )
            Row(
                Modifier.padding(top = 10.dp).graphicsLayer {
                    translationX = (shake.value * 22f).dp.toPx()
                },
                horizontalArrangement = Arrangement.spacedBy(19.dp),
            ) {
                repeat(length) { index ->
                    val filled = index < entered.length
                    Box(
                        Modifier.size(12.dp).clip(CircleShape)
                            .background(if (filled) Color.White else Color.Transparent)
                            .border(1.2.dp, Color.White, CircleShape),
                    )
                }
            }
        }

        val letters = mapOf(
            "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
            "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
        )
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("0")).forEachIndexed { r, row ->
            Row(
                Modifier.fillMaxWidth().offset(y = firstRow + pitchY * r - keySize / 2),
                horizontalArrangement = Arrangement.spacedBy(gapX, Alignment.CenterHorizontally),
            ) {
                row.forEachIndexed { c, key ->
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val keyScale by animateFloatAsState(
                        if (pressed) 0.92f else 1f,
                        spring(dampingRatio = 0.58f, stiffness = 520f),
                        label = "pin-key-$key",
                    )
                    Box(
                        Modifier.size(keySize)
                            .graphicsLayer {
                                // Mekar dari angka 5: mulai kecil dan merapat ke tengah, lalu menyebar ke tempatnya.
                                val delay = PinMotion.keyDelay(r, c, row.size)
                                val p = PinMotion.spread(time.value, delay)
                                val column = if (row.size == 1) 0f else c - 1f
                                alpha = PinMotion.appear(time.value, delay, 160f)
                                translationX = -column * (keySize + gapX).toPx() * 0.6f * (1f - p)
                                translationY = -(r - 1f) * pitchY.toPx() * 0.6f * (1f - p)
                                scaleX = 0.4f + 0.6f * p
                                scaleY = scaleX
                            }
                            .scale(keyScale)
                            .wallpaperGlass(CircleShape, tint = Color.White.copy(alpha = if (pressed) .45f else keyTint), border = Color.White.copy(alpha = .45f))
                            .clickable(interactionSource = interaction, indication = null, enabled = !authenticationStarted) { press(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(key, color = Color.White, fontSize = 33.sp, fontWeight = FontWeight.Normal, lineHeight = 36.sp)
                            letters[key]?.let {
                                Text(it, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, lineHeight = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 32.dp, vertical = 14.dp)
                .graphicsLayer { alpha = PinMotion.appear(time.value, 340f) },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Emergency", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { openEmergencyDialer(context) }.padding(8.dp),
            )
            Text(
                if (entered.isEmpty()) "Cancel" else "Delete",
                color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable { if (entered.isEmpty()) cancel() else entered = entered.dropLast(1) }.padding(8.dp),
            )
        }
    }
}

/** Dialer darurat bawaan Android; cadangan: aplikasi telepon biasa. */
private fun openEmergencyDialer(context: Context) {
    HoislyLockGuard.allowNextWindow()
    listOf(Intent("com.android.phone.EmergencyDialer.DIAL"), Intent(Intent.ACTION_DIAL)).firstOrNull { intent ->
        runCatching { context.startActivity(intent) }.isSuccess
    }
}

/**
 * Animasi masuk keypad seperti video contoh: lockscreen naik, wallpaper memburam, lalu tombol muncul
 * mulai dari angka 5 dan menyebar keluar. [t] dalam milidetik sejak halaman PIN dibuka.
 */
private object PinMotion {
    /** 0 -> 1 mulai dari [delay], selama [duration], melambat di akhir. */
    fun appear(t: Float, delay: Float, duration: Float = 240f): Float {
        val left = 1f - ((t - delay) / duration).coerceIn(0f, 1f)
        return 1f - left * left * left
    }

    /** 0 -> 1 dengan lewat sedikit di akhir, supaya membal. */
    fun spread(t: Float, delay: Float): Float {
        val x = ((t - delay) / 320f).coerceIn(0f, 1f) - 1f
        return 1f + 2.4f * x * x * x + 1.4f * x * x
    }

    /** Angka 5 duluan, yang jauh menyusul. */
    fun keyDelay(row: Int, column: Int, columns: Int): Float {
        val x = if (columns == 1) 0f else column - 1f
        val y = row - 1f
        return 280f + kotlin.math.sqrt(x * x + y * y) * 40f
    }
}
