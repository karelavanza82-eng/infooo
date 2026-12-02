package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.controlcenter.glass
import com.hoisly.launcher.ui.glass.GlassProfile
import kotlinx.coroutines.launch

/**
 * Hoisly PIN gate styled with the launcher's shared Liquid Glass renderer.
 * This is an app-level gate only; it is not a replacement for Android Keyguard.
 */
@Composable
fun HoislyPinGate(onAuthenticated: () -> Unit, onDismiss: () -> Unit) {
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

    Dialog(
        onDismissRequest = { /* deliberately non-dismissible: app-level gate */ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val p = entrance.value
                    alpha = p
                    scaleX = 0.92f + 0.08f * p
                    scaleY = 0.92f + 0.08f * p
                    translationY = (1f - p) * 34.dp.toPx()
                },
            contentAlignment = Alignment.Center,
        ) {
            // Keep the wallpaper visible; the keypad itself samples the same Hoisly GlassSource
            // and GlassStyle supplied by LockScreenRoot / the shared launcher glass engine.
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 34.dp)
                    .graphicsLayer { translationX = (shake.value * 13f * if (failed % 2 == 0) 1f else -1f).dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("●", color = Color.White.copy(alpha = .9f), fontSize = 15.sp)
                Spacer(Modifier.height(36.dp))
                Text(message, color = Color.White.copy(alpha = .94f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(4) { index ->
                        val filled = index < entered.length
                        val dotScale by animateFloatAsState(
                            if (filled) 1.28f else 1f,
                            spring(dampingRatio = 0.48f, stiffness = 520f),
                            label = "pin-dot-$index",
                        )
                        Box(
                            Modifier.size(9.dp).scale(dotScale)
                                .glass(CircleShape, if (filled) Color.White.copy(alpha = .62f) else Color.White.copy(alpha = .12f), GlassProfile.SmallButton),
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
                keys.chunked(3).forEachIndexed { rowIndex, row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEachIndexed { columnIndex, key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(62.dp))
                            } else {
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
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null,
                                        ) {
                                            if (key == "⌫") {
                                                entered = entered.dropLast(1)
                                                message = if (configured) "Enter password" else if (confirm) "Confirm your PIN" else "Create Hoisly PIN"
                                            } else press(key)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(key, color = Color.White, fontSize = if (key == "⌫") 18.sp else 24.sp, fontWeight = FontWeight.Light)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    "Emergency call",
                    color = Color.White.copy(alpha = .82f),
                    fontSize = 11.sp,
                    modifier = Modifier.glass(androidx.compose.foundation.shape.RoundedCornerShape(50), Color.White.copy(alpha = .10f), GlassProfile.Button)
                        .clickable { /* App-level lock cannot initiate emergency calling. */ }
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "Hoisly PIN only protects the launcher interface, not Android device security.",
                    color = Color.White.copy(alpha = .55f),
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }
        }
    }
}

