package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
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
            else -> "Enter your passcode to unlock"
        })
    }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val entrance = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var authenticationStarted by remember { mutableStateOf(false) }
    val dotReveal = remember { List(4) { Animatable(0f) } }
    val dotPop = remember { List(4) { Animatable(1f) } }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 300f))
        // Reveal the four indicators in a short, evenly paced cascade after the PIN sheet lands.
        dotReveal.forEach { dot ->
            dot.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 520f))
            delay(58)
        }
    }

    LaunchedEffect(entered.length) {
        val index = entered.length - 1
        if (index in dotPop.indices) {
            dotPop[index].snapTo(1f)
            dotPop[index].animateTo(1.24f, spring(dampingRatio = 0.48f, stiffness = 620f))
            dotPop[index].animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 500f))
        }
    }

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
        if (authenticationStarted || entered.length >= 4) return
        entered += digit
        if (entered.length == 4) {
            if (setup != null && !verifiedOld) {
                if (HoislyPinSecurity.verify(context, entered)) {
                    if (setup == PinSetupAction.Reset) {
                        HoislyPinSecurity.clear(context)
                        HoislyPinSecurity.setEnabled(context, false)
                        completeAuthentication()
                    } else {
                        verifiedOld = true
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
                completeAuthentication()
            } else {
                reject("Incorrect passcode. Please try again.")
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).graphicsLayer {
            val p = exit.value
            alpha = 1f - p
            scaleX = 1f - 0.025f * p
            scaleY = 1f - 0.025f * p
            translationY = -18.dp.toPx() * p
        },
        contentAlignment = Alignment.Center,
    ) {
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = .34f),
                    .48f to Color.Black.copy(alpha = .14f),
                    1f to Color.Black.copy(alpha = .44f),
                )
            )
        )
        Column(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 34.dp)
                .graphicsLayer {
                    val p = entrance.value
                    alpha = p
                    scaleX = 0.92f + 0.08f * p
                    scaleY = 0.92f + 0.08f * p
                    translationY = (1f - p) * 34.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = Color.White.copy(alpha = .82f), fontSize = 16.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(30.dp))

            Row(
                Modifier.graphicsLayer {
                    translationX = (shake.value * 10f * if (failed % 2 == 0) 1f else -1f).dp.toPx()
                },
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // iOS style: an empty ring that fills white with each digit.
                repeat(4) { index ->
                    val filled = index < entered.length
                    Box(
                        Modifier.size(15.dp)
                            .graphicsLayer {
                                val reveal = dotReveal[index].value
                                alpha = reveal
                                scaleX = reveal * dotPop[index].value
                                scaleY = reveal * dotPop[index].value
                            }
                            .clip(CircleShape)
                            .background(if (filled) Color.White else Color.Transparent)
                            .border(1.5.dp, Color.White.copy(alpha = if (filled) 1f else .85f), CircleShape),
                    )
                }
            }

            Spacer(Modifier.height(48.dp))
            val letters = mapOf(
                "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
                "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
            )
            // No Cancel / Delete: the last row is just the centred 0.
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("0")).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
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
                            Modifier.size(82.dp).scale(keyScale)
                                .wallpaperGlass(CircleShape, tint = Color.White.copy(alpha = if (pressed) .36f else .20f), border = Color.White.copy(alpha = .38f))
                                .clickable(interactionSource = interaction, indication = null, enabled = !authenticationStarted) { press(key) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(key, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Normal, lineHeight = 38.sp)
                                letters[key]?.let {
                                    Text(it, color = Color.White.copy(alpha = .85f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, lineHeight = 10.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

