package com.akira.island.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Тёмная тема с лавандовым акцентом, как на скриншотах. */
object Ui {
    val Bg = Color(0xFFFFFFFF)
    val Card = Color(0xFFF2F2F7)
    val IconBg = Color(0xFFD9D9DF)
    val Primary = Color(0xFF007AFF)
    val OnPrimary = Color(0xFFFFFFFF)
    val Text = Color(0xFF000000)
    val Sub = Color(0xFF000000)
    val Divider = Color(0xFFD1D1D6)
    val Nav = Color(0xFFF7F7F9)
    val Pink = Color(0xFFFBDDF4)
    val Outline = Color(0xFF8E8E93)
}

/** Цвета значков у пунктов настроек — как в «Настройках» iPhone: у каждой категории свой. */
object Tile {
    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF34C759)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Purple = Color(0xFFBF5AF2)
    val Pink = Color(0xFFFF2D78)
    val Teal = Color(0xFF30B0C7)
    val Indigo = Color(0xFF5E5CE6)
    val Yellow = Color(0xFFFFB800)
    val Gray = Color(0xFF8E8E93)
}

@Composable
fun IslandTheme(light: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (light) lightColorScheme(
            primary = Ui.Primary, onPrimary = Ui.OnPrimary, secondary = Ui.Primary,
            background = Ui.Bg, onBackground = Ui.Text, surface = Ui.Card, onSurface = Ui.Text,
            surfaceVariant = Ui.IconBg, onSurfaceVariant = Ui.Sub,
            surfaceContainerHigh = Ui.Card, outline = Ui.Outline,
        ) else darkColorScheme(
            primary = Ui.Primary,
            onPrimary = Ui.OnPrimary,
            secondary = Ui.Primary,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color(0xFF1C1C1E),
            onSurface = Color.White,
            surfaceVariant = Color(0xFF2C2C2E),
            onSurfaceVariant = Color(0xFF98989F),
            surfaceContainerHigh = Color(0xFF1C1C1E),
            outline = Ui.Outline,
        ),
        typography = InterTypography,
        content = content,
    )
}
