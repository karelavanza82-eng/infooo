package com.hoisly.launcher.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hoisly.launcher.R
import com.hoisly.launcher.data.HomeState
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.rememberLockWallpaper
import com.hoisly.launcher.settings.SettingsState
import com.hoisly.launcher.ui.home.HomePreview
import com.hoisly.launcher.ui.home.UnlockMotion
import com.hoisly.launcher.ui.shape.ContinuousRoundedShape
import kotlinx.coroutines.delay

/** Width of the preview phone; the real screen is about 390 dp wide, so blur radii are scaled by this ratio. */
private const val PREVIEW_WIDTH_DP = 196f
private const val REFERENCE_WIDTH_DP = 390f

/**
 * The preview of the single unlock animation, "Hoisly iOS Spring Unlock". It runs the same [UnlockMotion]
 * functions as the real lock screen and Home, so what it shows is exactly what the unlock does.
 */
@Composable
internal fun UnlockAnimationSection(
    settings: SettingsState,
    previewState: HomeState,
    wallpaper: ImageBitmap?,
) {
    Text(
        text = stringResource(R.string.unlock_animation_title),
        fontSize = 16.sp,
        color = Color.White,
        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
    )
    UnlockAnimationPreview(state = previewState, wallpaper = wallpaper, prefs = settings)
}

/**
 * A looping phone-shaped demo: the lock screen (the user's lock wallpaper, a clock) is unlocked, then Home
 * (the user's real wallpaper, layout and icons) comes in, exactly as in [UnlockMotion].
 */
@Composable
private fun UnlockAnimationPreview(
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

    LaunchedEffect(prefs.animationSpeedPercent) {
        while (true) {
            showHome = false
            lockProgress.snapTo(0f)
            delay(900)
            UnlockMotion.playLock(lockProgress, prefs.animationSpeedPercent)
            showHome = true
            UnlockMotion.playHome(homeProgress, prefs.animationSpeedPercent)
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
                            val fx = UnlockMotion.homeFx(homeProgress.value)
                            alpha = fx.wallpaperBlurAlpha
                            scaleX = fx.wallpaperScale
                            scaleY = fx.wallpaperScale
                            val blur = UnlockMotion.WALLPAPER_BLUR_DP * blurScale * density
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
                        val fx = UnlockMotion.homeFx(homeProgress.value)
                        scaleX = fx.contentScale
                        scaleY = fx.contentScale
                        alpha = 1f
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
                        val fx = UnlockMotion.lockFx(lockProgress.value)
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
                            val fx = UnlockMotion.lockFx(lockProgress.value)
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
