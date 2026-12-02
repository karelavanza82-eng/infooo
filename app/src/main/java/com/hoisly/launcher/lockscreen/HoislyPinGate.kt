package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.hoisly.launcher.controlcenter.glass
import com.hoisly.launcher.ui.glass.GlassProfile
import kotlinx.coroutines.launch

/**
 * Hoisly PIN gate styled with the launcher's shared Liquid Glass renderer.
 * This is an app-level gate only; it is not a replacement for Android Keyguard.
 */
@Composable
fun HoislyPinGate(wallpaper: ImageBitmap?, onAuthenticated: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val configured = remember { HoislyPinSecurity.isConfigured(context) }
    var firstPin by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var message by remember { mutableStateOf(if (configured) "Enter password" else "Create Hoisly PIN") }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val entrance = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 260f))
    }

    fun reject(text: String) {
        entered = ""
        message = text
        failed++
        scope.launch {
            shake.snapTo(0f)
            shake.animateTo(1f, spring(dampingRatio = 0.28f, stiffness = 850f))
            shake.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))
        }
    }

    fun press(digit: String) {
        if (entered.length >= 4) return
        entered += digit
        if (entered.length == 4) {
            if (!configured) {
                if (!confirm) {
                    firstPin = entered
                    entered = ""
                    confirm = true
                    message = "Confirm your PIN"
                } else if (entered == firstPin) {
                    HoislyPinSecurity.setPin(context, entered)
                    onAuthenticated()
                } else {
                    firstPin = ""
                    confirm = false
                    reject("PINs don't match. Try again")
                }
            } else if (HoislyPinSecurity.verify(context, entered)) {
                onAuthenticated()
            } else {
                reject("Incorrect password. Please try again.")
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black),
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
                    0f to Color.Black.copy(alpha = .48f),
                    .48f to Color.Black.copy(alpha = .28f),
                    1f to Color.Black.copy(alpha = .62f),
                )
            )
        )
        // This is a separate full-screen page, not a Dialog over the lock screen.
        Box(
            Modifier.align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(start = 18.dp, top = 10.dp)
                .size(44.dp)
                .glass(CircleShape, Color.White.copy(alpha = .12f), GlassProfile.Button)
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center,
        ) {
            Text("‹", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
        }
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
                    translationX = (shake.value * 13f * if (failed % 2 == 0) 1f else -1f).dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = Color.White.copy(alpha = .96f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(4) { index ->
                    val filled = index < entered.length
                    val dotScale by animateFloatAsState(
                        if (filled) 1.28f else 1f,
                        spring(dampingRatio = 0.48f, stiffness = 520f),
                        label = "pin-dot-$index",
                    )
                    Box(
                        Modifier.size(10.dp).scale(dotScale)
                            .glass(CircleShape, if (filled) Color.White.copy(alpha = .62f) else Color.White.copy(alpha = .12f), GlassProfile.SmallButton),
                    )
                }
            }

            Spacer(Modifier.height(34.dp))
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
            keys.chunked(3).forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(Modifier.size(62.dp))
                            "⌫" -> Box(
                                Modifier.size(62.dp).clickable {
                                    entered = entered.dropLast(1)
                                    message = if (configured) "Enter password" else if (confirm) "Confirm your PIN" else "Create Hoisly PIN"
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("⌫", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Light)
                            }
                            else -> {
                                val interaction = remember { MutableInteractionSource() }
                                val pressed by interaction.collectIsPressedAsState()
                                val keyScale by animateFloatAsState(
                                    if (pressed) 0.91f else 1f,
                                    spring(dampingRatio = 0.58f, stiffness = 520f),
                                    label = "pin-key-$key",
                                )
                                Box(
                                    Modifier.size(62.dp).scale(keyScale)
                                        .glass(CircleShape, Color.White.copy(alpha = if (pressed) .25f else .105f), GlassProfile.Button)
                                        .clickable(interactionSource = interaction, indication = null) { press(key) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(key, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "Hoisly PIN only protects the launcher interface, not Android device security.",
                color = Color.White.copy(alpha = .62f),
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

