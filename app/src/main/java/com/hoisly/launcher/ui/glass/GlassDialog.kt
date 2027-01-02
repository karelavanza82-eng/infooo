package com.hoisly.launcher.ui.glass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * HOISLY-GLASS-EVERYWHERE: one liquid-glass look for every menu, dialog and editor panel of Hiosly (widget colour editor,
 * tile / icon editors, rename / delete / save dialogs, settings dialogs). They all draw the SAME Hiosly glass as the
 * lock screen and the Control Center ([glass] with [GlassProfile.Panel]) instead of a flat dark / light Material card.
 */
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color = Color.White.copy(alpha = 0.14f),
): Modifier = glass(shape, tint = tint, profile = GlassProfile.Panel)

/**
 * A [Dialog] whose content can sample the wallpaper like any other Hiosly glass surface. A dialog is a window of its own,
 * so its on-screen origin is handed to the glass (LocalGlassWindowOrigin): the glass then reads the wallpaper under the
 * panel, not under the top-left corner of the window.
 */
@Composable
fun GlassDialogHost(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    /** false untuk tile warna: muncul biasa. */
    morph: Boolean = true,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        val view = LocalView.current
        var origin by remember { mutableStateOf(Offset.Zero) }
        Box(
            (if (morph) Modifier.liquidMorphIn() else Modifier).onGloballyPositioned {
                val loc = IntArray(2)
                view.getLocationOnScreen(loc)
                val now = Offset(loc[0].toFloat(), loc[1].toFloat())
                if (now != origin) origin = now
            },
        ) {
            CompositionLocalProvider(LocalGlassWindowOrigin provides origin) { content() }
        }
    }
}

/** Drop-in replacement of Material's AlertDialog: same slots, Hiosly liquid-glass body, white text. */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    @Suppress("UNUSED_PARAMETER") containerColor: Color = Color.Unspecified,
    titleContentColor: Color = Color.White,
    textContentColor: Color = Color.White.copy(alpha = 0.82f),
) {
    GlassDialogHost(onDismissRequest) {
        Column(
            modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .glassSurface(shape)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                if (title != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides (titleContentColor.takeIf { it != Color.Unspecified } ?: Color.White),
                        LocalTextStyle provides MaterialTheme.typography.headlineSmall,
                    ) { title() }
                    Spacer(Modifier.height(14.dp))
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides (textContentColor.takeIf { it != Color.Unspecified } ?: Color.White),
                        LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    ) { text() }
                    Spacer(Modifier.height(18.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    if (dismissButton != null) dismissButton()
                    confirmButton()
                }
            }
        }
    }
}
