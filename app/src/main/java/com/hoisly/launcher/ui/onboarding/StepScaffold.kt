package com.hoisly.launcher.ui.onboarding

import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.settings.SettingsStyle
import com.hoisly.launcher.ui.shape.SquircleShape

/** Sizes and colors of the setup screens (iOS Setup Assistant proportions). */
internal object OnboardingStyle {
    /** Behind the wallpaper while it decodes. */
    val Background = Color.Black
    val SideMargin = 24.dp
    val BottomMargin = 16.dp
    val ButtonHeight = 50.dp
    val LinkHeight = 44.dp
    val BackHeight = 44.dp
    val GlyphSize = 64.dp
    val LogoSize = 96.dp
    val HeaderTop = 32.dp
    val WelcomeTitleSize = 34.sp
    val TitleSize = 30.sp
    val BodySize = 17.sp
    /** Darkening of the filled button while pressed. */
    val PressedScrim = Color.Black.copy(alpha = 0.22f)
    /** Wallpaper darkening: light while "hello" is written, deeper once there is text to read. */
    const val DIM_HELLO = 0.22f
    const val DIM_STEPS = 0.50f
    const val DIM_MS = 700
}

/**
 * The setup's one fixed backdrop: the HD wallpaper, under every step. The steps slide over it and stay
 * transparent, so nothing is repainted or cross-faded between screens (like the iPhone's setup).
 */
@Composable
internal fun OnboardingBackground(dim: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(OnboardingStyle.Background)) {
        Image(
            painterResource(R.drawable.onboarding_wallpaper),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Read in the draw phase: animating the dim only redraws this layer.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val d = dim()
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = d * 0.7f), Color.Black.copy(alpha = (d * 1.25f).coerceAtMost(0.8f))),
                        ),
                    )
                },
        )
    }
}

/** The adaptive icon layer is 108dp, of which the middle 72dp is visible. */
private const val ICON_LAYER_RATIO = 108f / 72f

/**
 * Common frame of a setup step: "Back" at the top left (when there is a step to go back to), a glyph or
 * live preview ([header]), title, one line of why, optional [body], then the main button with an optional
 * "Not Now" link under it. The middle scrolls (large font scales); the buttons stay above the navigation bar.
 * Transparent: the wallpaper is drawn once behind the whole flow by [OnboardingBackground].
 */
@Composable
internal fun StepScaffold(
    title: String,
    primaryText: String,
    onPrimary: () -> Unit,
    header: @Composable () -> Unit,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    primaryEnabled: Boolean = true,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
    body: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        BackButton(onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), flingBehavior = rememberIosFling())
                .padding(horizontal = OnboardingStyle.SideMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(OnboardingStyle.HeaderTop))
            header()
            Spacer(Modifier.height(24.dp))
            StepTitle(title)
            if (subtitle != null) {
                Spacer(Modifier.height(12.dp))
                Text(subtitle, color = SettingsStyle.SecondaryText, fontSize = OnboardingStyle.BodySize, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(28.dp))
            body()
            Spacer(Modifier.height(24.dp))
        }
        BottomButtons(primaryText, onPrimary, primaryEnabled = primaryEnabled, secondaryText = secondaryText, onSecondary = onSecondary)
    }
}

@Composable
internal fun StepTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = OnboardingStyle.TitleSize) {
    Text(
        text,
        color = Color.White,
        fontSize = size,
        lineHeight = size * 1.15f,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

/** Main button pinned to the bottom, with an optional text link under it. */
@Composable
internal fun BottomButtons(
    primaryText: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
) {
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = OnboardingStyle.SideMargin, end = OnboardingStyle.SideMargin, bottom = OnboardingStyle.BottomMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrimaryButton(primaryText, onPrimary, enabled = primaryEnabled)
        if (secondaryText != null) {
            Spacer(Modifier.height(6.dp))
            TextLinkButton(secondaryText, onSecondary)
        }
    }
}

/** iOS filled button: full width, capsule, accent color, darkens while pressed. */
@Composable
internal fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = OnboardingStyle.ButtonHeight)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(CircleShape)
            .background(LocalAccent.current.primary)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(OnboardingStyle.PressedScrim)
            }
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = LocalAccent.current.onPrimary, fontSize = OnboardingStyle.BodySize, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** iOS plain text button ("Not Now"): accent text that fades while pressed. */
@Composable
internal fun TextLinkButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .heightIn(min = OnboardingStyle.LinkHeight)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = LocalAccent.current.primary.copy(alpha = if (pressed) 0.4f else 1f),
            fontSize = OnboardingStyle.BodySize,
            textAlign = TextAlign.Center,
        )
    }
}

/** iOS "‹ Back" at the top left. Keeps its height when hidden so the first screen lines up with the rest. */
@Composable
internal fun BackButton(onBack: (() -> Unit)?) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(Modifier.fillMaxWidth().height(OnboardingStyle.BackHeight), contentAlignment = Alignment.CenterStart) {
        if (onBack == null) return@Box
        Row(
            Modifier
                .padding(start = 8.dp)
                .heightIn(min = OnboardingStyle.BackHeight)
                .clickable(interaction, indication = null, role = Role.Button, onClick = onBack)
                .padding(horizontal = 8.dp)
                .graphicsLayer { alpha = if (pressed) 0.4f else 1f },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = LocalAccent.current.primary, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.onboarding_back), color = LocalAccent.current.primary, fontSize = OnboardingStyle.BodySize)
        }
    }
}

/** Large accent glyph on top of a step, like the SF Symbols of the iOS setup screens. */
@Composable
internal fun StepGlyph(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = LocalAccent.current.primary, modifier = Modifier.size(OnboardingStyle.GlyphSize))
}

/** The app icon artwork (its full-bleed foreground layer) in the squircle of home screen icons. */
@Composable
internal fun AppLogo(modifier: Modifier = Modifier, size: Dp = OnboardingStyle.LogoSize) {
    val description = stringResource(R.string.onboarding_logo_description)
    Box(
        modifier
            .size(size)
            .clip(SquircleShape)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.mipmap.ic_launcher_foreground),
            contentDescription = null,
            // The layer bleeds past the icon outline for adaptive masking; only its middle shows.
            modifier = Modifier.requiredSize(size * ICON_LAYER_RATIO),
        )
    }
}
