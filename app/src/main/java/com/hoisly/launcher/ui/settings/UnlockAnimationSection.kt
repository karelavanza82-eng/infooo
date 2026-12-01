package com.hoisly.launcher.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.data.HomeState
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.rememberLockWallpaper
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.home.HomePreview
import com.hoisly.launcher.ui.home.UnlockMotion
import com.hoisly.launcher.ui.home.UnlockStyle
import com.hoisly.launcher.ui.home.drawUnlockOverlay
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Width of the preview phone; the real screen is about 390 dp wide, so blur radii are scaled by this ratio. */
private const val PREVIEW_WIDTH_DP = 196f
private const val REFERENCE_WIDTH_DP = 390f

/**
 * "Animasi unlock lockscreen": the three animations played on Home right after the Hoisly lock screen is
 * unlocked, a live preview and the picker. The preview runs the same [UnlockMotion] functions as the real
 * lock screen and Home, so what it shows is exactly what the unlock does.
 */
@Composable
internal fun UnlockAnimationSection(
    vm: SettingsViewModel,
    settings: SettingsState,
    previewState: HomeState,
    wallpaper: ImageBitmap?,
) {
    val selected = UnlockStyle.from(settings.unlockAnimationStyle)
    Text(
        text = "Animasi unlock lockscreen",
        fontSize = 16.sp,
        color = Color.White,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
    Text(
        text = "Dimainkan saat lockscreen Hoisly dibuka: lockscreen memutar separuh pertama, lalu Home melanjutkan separuh kedua.",
        fontSize = 12.sp,
        color = Color.White.copy(alpha = 0.65f),
        modifier = Modifier.padding(bottom = 8.dp),
    )
    Text(
        text = "Preview: ${selected.title}",
        fontSize = 14.sp,
        color = Color(0xFF8BC1FF),
        modifier = Modifier.padding(bottom = 10.dp),
    )
    UnlockAnimationPreview(style = selected, state = previewState, wallpaper = wallpaper, prefs = settings)
    Spacer(Modifier.height(12.dp))
    SettingsCard {
        UnlockStyle.entries.forEach { style ->
            val isSelected = style == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.045f))
                    .border(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) Color(0xFF55A7FF) else Color.White.copy(alpha = 0.12f),
                        RoundedCornerShape(18.dp),
                    )
                    .clickable { vm.settings.setUnlockAnimationStyle(style.key) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(style.title, fontSize = 15.sp, color = Color.White)
                    Text(style.hint, fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                }
                if (isSelected) Text("✓", color = Color(0xFF55A7FF), fontSize = 22.sp)
            }
        }
    }
}

/**
 * A looping phone-shaped demo: the lock screen (the user's lock wallpaper, a clock) is unlocked, then Home
 * (the user's real wallpaper, layout and icons) comes in, exactly as in [UnlockMotion].
 */
@Composable
private fun UnlockAnimationPreview(
    style: UnlockStyle,
    state: HomeState,
    wallpaper: ImageBitmap?,
    prefs: SettingsState,
) {
    val context = LocalContext.current
    remember { LockScreenPreferences.init(context) }
    val lockPrefs by LockScreenPreferences.state.collectAsStateWithLifecycle()
    val lockWallpaper by rememberLockWallpaper(lockPrefs.wallpaperUri)
    val lockProgress = remember { Animatable(0f) }
    val homeProgress = remember { Animatable(0f) }
    var showHome by remember { mutableStateOf(false) }
    val blurScale = PREVIEW_WIDTH_DP / REFERENCE_WIDTH_DP

    LaunchedEffect(style, prefs.animationSpeedPercent) {
        val factor = UnlockMotion.speedFactor(prefs.animationSpeedPercent)
        while (true) {
            showHome = false
            lockProgress.snapTo(0f)
            delay(900)
            lockProgress.animateTo(1f, tween((UnlockMotion.lockMs(style) * factor).roundToInt().coerceAtLeast(1), easing = LinearEasing))
            homeProgress.snapTo(0f)
            showHome = true
            homeProgress.animateTo(1f, tween((UnlockMotion.homeMs(style) * factor).roundToInt().coerceAtLeast(1), easing = LinearEasing))
            delay(1100)
        }
    }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .width(PREVIEW_WIDTH_DP.dp)
                .clip(ContinuousRoundedShape(30.dp))
                .border(1.dp, Color.White.copy(alpha = 0.22f), ContinuousRoundedShape(30.dp)),
        ) {
            // ---- Home half: sharp wallpaper, blurred wallpaper copy, then the icons ----
            Box(Modifier.matchParentSize().graphicsLayer { alpha = if (showHome) 1f else 0f }) {
                PreviewWallpaper(wallpaper, Modifier.matchParentSize())
                if (wallpaper != null) {
                    Image(
                        wallpaper, contentDescription = null, contentScale = ContentScale.FillBounds,
                        modifier = Modifier.matchParentSize().graphicsLayer {
                            val fx = UnlockMotion.homeFx(style, homeProgress.value)
                            alpha = fx.wallpaperBlurAlpha.coerceIn(0f, 1f)
                            scaleX = fx.wallpaperScale
                            scaleY = fx.wallpaperScale
                            val blur = UnlockMotion.wallpaperBlurRadiusDp(style) * blurScale * density
                            renderEffect = if (alpha > 0f) BlurEffect(blur, blur, TileMode.Clamp) else null
                        },
                    )
                }
            }
            // HomePreview gives the phone its height; it is always composed so the size never jumps.
            HomePreview(
                state = state,
                wallpaper = wallpaper,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        if (!showHome) {
                            alpha = 0f
                            return@graphicsLayer
                        }
                        val fx = UnlockMotion.homeFx(style, homeProgress.value)
                        scaleX = fx.contentScale
                        scaleY = fx.contentScale
                        alpha = fx.contentAlpha
                        val blur = fx.contentBlurDp * blurScale * density
                        renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                    },
                prefs = prefs,
                showWallpaper = false,
            )
            // ---- Lock half: lock wallpaper + clock ----
            Box(Modifier.matchParentSize().graphicsLayer { alpha = if (showHome) 0f else 1f }) {
                PreviewWallpaper(
                    lockWallpaper ?: wallpaper,
                    Modifier.matchParentSize().graphicsLayer {
                        val fx = UnlockMotion.lockFx(style, lockProgress.value)
                        scaleX = fx.wallpaperScale
                        scaleY = fx.wallpaperScale
                        val blur = fx.wallpaperBlurDp * blurScale * density
                        if (blur > 0.5f) renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
                    },
                )
                Column(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val fx = UnlockMotion.lockFx(style, lockProgress.value)
                            scaleX = fx.contentScale
                            scaleY = fx.contentScale
                            alpha = fx.contentAlpha
                        }
                        .padding(top = 34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Senin, 1 Des", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                    Text("12.00", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .width(62.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.85f)),
                )
            }
            // ---- Glow / frosted veil of whichever half is running ----
            Spacer(
                Modifier.matchParentSize().drawBehind {
                    if (showHome) {
                        val fx = UnlockMotion.homeFx(style, homeProgress.value)
                        drawUnlockOverlay(fx.glowAlpha, fx.glowRadius, fx.frontY, fx.veilAlpha)
                    } else {
                        val fx = UnlockMotion.lockFx(style, lockProgress.value)
                        drawUnlockOverlay(fx.glowAlpha, fx.glowRadius, fx.frontY, fx.veilAlpha)
                    }
                },
            )
        }
    }
}

/** The wallpaper stretched over the phone, or the same neutral gradient HomePreview uses without one. */
@Composable
private fun PreviewWallpaper(image: ImageBitmap?, modifier: Modifier) {
    if (image != null) {
        Image(image, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = modifier)
    } else {
        Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF26324D), Color(0xFF0D1018)))))
    }
}
