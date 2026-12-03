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
import kotlinx.coroutines.delay

/**
 * Hoisly PIN gate styled with the launcher's shared Liquid Glass renderer.
 * This is an app-level gate only; it is not a replacement for Android Keyguard.
 *
 * Changes vs original:
 *  - PIN panel positioned in the lower 60 % of the screen (not centred), matching
 *    iOS reference — avoids the "floating in the middle of the phone" look.
 *  - Entrance spring is bouncier (damping 0.55, stiffness 320) so the panel
 *    "bounces" into place exactly like the reference video.
 *  - Dot-reveal cascade uses a matching heavier spring.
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
    val dotReveal = remember { List(4) { Animatable(0f) } }
    val dotPop = remember { List(4) { Animatable(1f) } }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Bouncier spring so the PIN panel "mantul" in from below — matching reference video.
        entrance.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 320f))
        dotReveal.forEach { dot ->
            dot.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 480f))
            delay(55)
        }
    }

    LaunchedEffect(entered.length) {
        val index = entered.length - 1
        if (index in dotPop.indices) {
            dotPop[index].snapTo(1f)
            dotPop[index].animateTo(1.26f, spring(dampingRatio = 0.44f, stiffness = 680f))
            dotPop[index].animateTo(1f,    spring(dampingRatio = 0.60f, stiffness = 500f))
        }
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
                    0f   to Color.Black.copy(alpha = .48f),
                    .48f to Color.Black.copy(alpha = .28f),
                    1f   to Color.Black.copy(alpha = .62f),
                )
            )
        )

        // ── PIN panel anchored to the bottom portion of the screen ──────────────
        // fillMaxHeight(0.72f) + Alignment.BottomCenter keeps the numpad in the
        // lower ~65 % of the screen, like iOS, instead of floating dead-centre.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.72f)   // only use the bottom 72 % of screen height
                .align(Alignment.BottomCenter),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 34.dp)
                    .graphicsLayer {
                        val p = entrance.value
                        alpha = p
                        scaleX = 0.90f + 0.10f * p
                        scaleY = 0.90f + 0.10f * p
                        // slides up from below the screen, matching reference bounce
                        translationY = (1f - p) * 56.dp.toPx()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(10.dp))
                Text(message, color = Color.White.copy(alpha = .96f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(26.dp))

                Row(
                    Modifier.graphicsLayer {
                        translationX = (shake.value * 10f * if (failed % 2 == 0) 1f else -1f).dp.toPx()
                    },
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { index ->
                        val filled = index < entered.length
                        Box(
                            Modifier.size(10.dp)
                                .graphicsLayer {
                                    val reveal = dotReveal[index].value
                                    alpha = reveal
                                    scaleX = reveal * dotPop[index].value
                                    scaleY = reveal * dotPop[index].value
                                }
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
                                "" -> Spacer(Modifier.size(82.dp))
                                "⌫" -> Box(
                                    Modifier.size(82.dp).clickable {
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
                                        spring(dampingRatio = 0.52f, stiffness = 560f),
                                        label = "pin-key-$key",
                                    )
                                    Box(
                                        Modifier.size(82.dp).scale(keyScale)
                                            .glass(CircleShape, Color.White.copy(alpha = if (pressed) .25f else .105f), GlassProfile.Button)
                                            .clickable(interactionSource = interaction, indication = null) { press(key) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(key, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Light)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
