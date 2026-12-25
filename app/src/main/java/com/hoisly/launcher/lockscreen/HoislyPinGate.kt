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
) {
    val context = LocalContext.current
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
            } else if (HoislyPinSecurity.verify(context, entered)) {
                HoislyPinSecurity.markPasscodeEntered(context)
                completeAuthentication()
            } else {
                reject("Incorrect passcode. Please try again.")
            }
        }
    }

    fun cancel() {
        if (authenticationStarted) return
        authenticationStarted = true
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

        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = keyframe(time.value, PinMotion.Fade) },
                contentScale = ContentScale.Crop,
            )
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = keyframe(time.value, PinMotion.Fade) }.background(Color.Black.copy(alpha = .18f)))

        Column(
            Modifier.fillMaxWidth().offset(y = h * 0.181f).graphicsLayer {
                alpha = keyframe(time.value, PinMotion.Fade)
                translationY = keyframe(time.value, PinMotion.Title) * unit.toPx()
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
                Modifier.fillMaxWidth().offset(y = firstRow + pitchY * r - keySize / 2).graphicsLayer {
                    val scale = keyframe(time.value, PinMotion.Scale)
                    alpha = keyframe(time.value, PinMotion.Fade)
                    translationY = keyframe(time.value, PinMotion.Rows[r]) * unit.toPx()
                    scaleX = scale
                    scaleY = scale
                },
                horizontalArrangement = Arrangement.spacedBy(gapX, Alignment.CenterHorizontally),
            ) {
                row.forEach { key ->
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val keyScale by animateFloatAsState(
                        if (pressed) 0.92f else 1f,
                        spring(dampingRatio = 0.58f, stiffness = 520f),
                        label = "pin-key-$key",
                    )
                    Box(
                        Modifier.size(keySize).scale(keyScale)
                            .wallpaperGlass(CircleShape, tint = Color.White.copy(alpha = if (pressed) .45f else .20f), border = Color.White.copy(alpha = .45f))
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
                .graphicsLayer { alpha = keyframe(time.value, PinMotion.Fade) },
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

/** Pasangan (milidetik sejak jari lepas, nilai); geser dalam dp pada layar setinggi 852 dp. */
private object PinMotion {
    private fun points(vararg v: Int) = v.map { it.toFloat() }.toFloatArray()
    val Fade = floatArrayOf(180f, 0f, 231f, .4f, 264f, .65f, 297f, .85f, 330f, 1f)
    val Scale = floatArrayOf(231f, 1.12f, 297f, 1.1f, 363f, 1.08f, 429f, 1.02f, 560f, 1f)
    val Title = points(231, 68, 264, 42, 297, 24, 330, 15, 363, 9, 430, 4, 560, 0)
    val Rows = listOf(
        points(231, 55, 264, 30, 297, 13, 330, 0),
        points(231, 60, 264, 38, 297, 22, 330, 11, 363, 7, 430, 0),
        points(231, 60, 264, 42, 297, 31, 330, 18, 363, 16, 396, 12, 462, 4, 528, -2, 600, 0),
        // Tombol 0: keluar dari atas, turun melewati posisinya, lalu naik pelan.
        points(231, -45, 297, -28, 330, -14, 363, -2, 396, 7, 429, 12, 462, 14, 528, 16, 594, 9, 660, 5, 730, 0),
    )
}

private fun keyframe(t: Float, p: FloatArray): Float {
    if (t <= p[0]) return p[1]
    var i = 2
    while (i < p.size) {
        if (t <= p[i]) return p[i - 1] + (p[i + 1] - p[i - 1]) * (t - p[i - 2]) / (p[i] - p[i - 2])
        i += 2
    }
    return p[p.size - 1]
}
