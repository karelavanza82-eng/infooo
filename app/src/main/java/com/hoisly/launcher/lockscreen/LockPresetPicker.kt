package com.hoisly.launcher.lockscreen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlin.math.absoluteValue

/**
 * Opened by holding the lock screen: the presets side by side on the user's wallpaper ("Hoisly 1", "Hoisly 2", "Hoisly 3"). Swipe to
 * choose, tap a card to use it, or tap Customize to use it and go straight to the lock-screen editor. Depth effect, clock
 * look and the wallpaper are shared, so they keep working in either preset.
 */
@Composable
internal fun LockPresetPicker(
    current: LockPreset,
    wallpaper: ImageBitmap?,
    clock: ClockParts,
    dateText: String,
    onApply: (LockPreset) -> Unit,
    onCustomize: (LockPreset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = LockPreset.picker
    // Live: the thumbnails follow the saved clock settings (size, thickness, colour, depth) and the real time.
    val livePrefs by LockScreenPreferences.state.collectAsState()
    val subject by rememberSubjectLayer()
    val pager = rememberPagerState(initialPage = presets.indexOf(current).coerceAtLeast(0), pageCount = { presets.size })
    BackHandler(onBack = onDismiss)
    Column(
        modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }
            .windowInsetsPadding(WindowInsets.systemBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(56.dp))
        Text(
            stringResource(R.string.lock_picker_title).uppercase(), color = Color.White,
            fontSize = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp,
        )
        Spacer(Modifier.height(22.dp))
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 76.dp),
            pageSpacing = 16.dp,
            key = { presets[it].id },
        ) { page ->
            val preset = presets[page]
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val distance = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - 0.1f * distance
                    scaleX = s; scaleY = s; alpha = 1f - 0.45f * distance
                },
                contentAlignment = Alignment.Center,
            ) {
                LockPresetThumb(
                    preset, wallpaper, clock, dateText,
                    prefs = livePrefs, subject = subject, modifier = Modifier.aspectRatio(PRESET_THUMB_ASPECT)
                        .border(if (preset == current) 2.dp else 0.5.dp, Color.White.copy(alpha = if (preset == current) 0.9f else 0.2f), RoundedCornerShape(26.dp))
                        .clickable { onApply(preset) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            presets.forEachIndexed { i, _ ->
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == pager.currentPage) 1f else 0.35f)))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(
                when (presets[pager.currentPage]) {
                    LockPreset.HOISLY_2 -> R.string.lock_preset_hoisly_2
                    LockPreset.HOISLY_3 -> R.string.lock_preset_hoisly_3
                    else -> R.string.lock_preset_hoisly_1
                },
            ),
            color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp,
        )
        Spacer(Modifier.height(14.dp))
        val context = androidx.compose.ui.platform.LocalContext.current
        LockGlassStyle {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier.width(210.dp).height(54.dp).glass(CircleShape, profile = GlassProfile.SmallButton)
                    .clickable { onCustomize(presets[pager.currentPage]) },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.lock_picker_customize), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium) }
            // "+" seperti iOS: pilih foto wallpaper lock screen dari galeri.
            Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 24.dp).size(54.dp)
                    .glass(CircleShape, profile = GlassProfile.SmallButton)
                    .clickable { WallpaperPickActivity.start(context, WallpaperPickActivity.TARGET_LOCK, true) },
                contentAlignment = Alignment.Center,
            ) { Text("+", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Medium) }
        }
        }
        Spacer(Modifier.height(40.dp))
    }
}
