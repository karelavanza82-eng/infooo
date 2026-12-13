package com.hoisly.launcher.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.settings.SettingsStyle
import com.hoisly.launcher.ui.shape.SquircleShape
import com.hoisly.launcher.ui.theme.LocalAccent
import kotlinx.coroutines.delay

/** Sizes and colors of the setup screens (iOS Setup Assistant proportions). */
internal object OnboardingStyle {
    /** Setup Assistant is black: the factory wallpaper only appears once the Home Screen is installed. */
    val Background = Color.Black
    val SideMargin = 28.dp
    val BottomMargin = 18.dp
    val ButtonHeight = 54.dp
    val LinkHeight = 44.dp
    val BackHeight = 44.dp
    val GlyphTile = 88.dp
    val GlyphSize = 46.dp
    val LogoSize = 96.dp
    val HeaderTop = 28.dp
    val WelcomeTitleSize = 38.sp
    val TitleSize = 32.sp
    val BodySize = 17.sp
    /** Gold of the factory wallpaper, used for the soft light behind Hello and Welcome. */
    val Gold = Color(0xFFD9BE72)
    val GoldDeep = Color(0xFF9A7324)
    /** Press feedback of the buttons: shrinks a little and springs back. */
    const val PRESS_SCALE = 0.965f
    /** Spring of the content that rises into place when a step appears. */
    const val REVEAL_DAMPING = 0.74f
    const val REVEAL_STIFFNESS = 170f
    const val REVEAL_STAGGER_MS = 70L
}

/**
 * The setup's one fixed backdrop, under every step. Black with a soft gold light (the colour of the factory
 * wallpaper); once the Home Screen is installed [wallpaper] fades the real wallpaper in, which is the look
 * the phone will have the moment Get Started is tapped. The steps slide over it and stay transparent.
 *
 * All values are read in the draw phase: animating them never recomposes.
 */
@Composable
internal fun OnboardingBackground(glow: () -> Float, wallpaper: () -> Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(OnboardingStyle.Background)) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val g = glow().coerceIn(0f, 1f)
                    if (g <= 0f) return@drawBehind
                    drawRect(
                        Brush.radialGradient(
                            listOf(OnboardingStyle.Gold.copy(alpha = 0.42f * g), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.02f),
                            radius = size.maxDimension * 0.62f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            listOf(OnboardingStyle.GoldDeep.copy(alpha = 0.30f * g), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.98f),
                            radius = size.maxDimension * 0.55f,
                        ),
                    )
                },
        )
        Image(
            painterResource(R.drawable.onboarding_wallpaper),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = wallpaper().coerceIn(0f, 1f) },
        )
        // Keeps the white text readable over the bright wallpaper once it is shown.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val w = wallpaper().coerceIn(0f, 1f)
                    if (w <= 0f) return@drawBehind
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.22f * w), Color.Black.copy(alpha = 0.55f * w)),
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
 * "Not Now" link under it. Header, title, subtitle and body rise into place one after another with a soft
 * spring. The middle scrolls (large font scales); the buttons stay above the navigation bar.
 * Transparent: the backdrop is drawn once behind the whole flow by [OnboardingBackground].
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = OnboardingStyle.SideMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(OnboardingStyle.HeaderTop))
            Box(Modifier.reveal(0), contentAlignment = Alignment.Center) { header() }
            Spacer(Modifier.height(26.dp))
            StepTitle(title, modifier = Modifier.reveal(1))
            if (subtitle != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    subtitle,
                    color = SettingsStyle.SecondaryText,
                    fontSize = OnboardingStyle.BodySize,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.reveal(2),
                )
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.fillMaxWidth().reveal(3), horizontalAlignment = Alignment.CenterHorizontally) { body() }
            Spacer(Modifier.height(24.dp))
        }
        BottomButtons(primaryText, onPrimary, primaryEnabled = primaryEnabled, secondaryText = secondaryText, onSecondary = onSecondary)
    }
}

/**
 * Rises into place (alpha + a short rise that springs a little past its spot) [index] beats after the step
 * appeared. One-shot: nothing keeps running once it settles.
 */
@Composable
internal fun Modifier.reveal(index: Int, rise: Dp = 30.dp): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * OnboardingStyle.REVEAL_STAGGER_MS + 60L)
        progress.animateTo(
            1f,
            spring(OnboardingStyle.REVEAL_DAMPING, OnboardingStyle.REVEAL_STIFFNESS, visibilityThreshold = 0.002f),
        )
    }
    return graphicsLayer {
        val p = progress.value
        alpha = (p * 1.8f).coerceIn(0f, 1f)
        translationY = (1f - p) * rise.toPx()
    }
}

@Composable
internal fun StepTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = OnboardingStyle.TitleSize) {
    Text(
        text,
        color = Color.White,
        fontSize = size,
        lineHeight = size * 1.14f,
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

/** iOS filled button: full width, capsule, accent colour; it presses in and springs back. */
@Composable
internal fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) OnboardingStyle.PRESS_SCALE else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "primaryPress",
    )
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = OnboardingStyle.ButtonHeight)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.4f
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(LocalAccent.current.primary)
            .drawWithContent {
                drawContent()
                if (pressed) drawRect(Color.Black.copy(alpha = 0.18f))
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

/**
 * Big glyph on top of a step: a white symbol on a coloured squircle tile, like the large icons of the
 * iOS setup screens.
 */
@Composable
internal fun StepGlyph(icon: ImageVector) {
    val accent = LocalAccent.current.primary
    Box(
        Modifier
            .size(OnboardingStyle.GlyphTile)
            .clip(SquircleShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.62f)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(OnboardingStyle.GlyphSize))
    }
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
