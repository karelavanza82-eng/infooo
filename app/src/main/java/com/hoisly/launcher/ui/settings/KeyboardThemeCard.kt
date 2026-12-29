package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.iosclone.keyboard.settings.KeyboardPreferences
import org.iosclone.keyboard.theme.ThemeMode

/**
 * Hoisly Keyboard theme: Match System / Light / Dark. It writes the keyboard's own preference, which the running
 * keyboard watches, so it restyles at once, even while it is on screen.
 */
@Composable
fun KeyboardThemeCard(indo: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { KeyboardPreferences(context.applicationContext) }
    var mode by remember { mutableStateOf(prefs.themeMode) }
    SettingsCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                if (indo) "Tema keyboard" else "Keyboard theme",
                color = Color(0xFF1C1C1E), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (indo) "Sistem, terang, atau gelap" else "System, light or dark",
                color = Color(0xFF1C1C1E).copy(alpha = .68f), fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))
            SegmentedControl(
                options = if (indo) listOf("Sistem", "Terang", "Gelap") else listOf("System", "Light", "Dark"),
                selectedIndex = when (mode) { ThemeMode.SYSTEM -> 0; ThemeMode.LIGHT -> 1; ThemeMode.DARK -> 2 },
                onSelect = { i ->
                    val m = when (i) { 1 -> ThemeMode.LIGHT; 2 -> ThemeMode.DARK; else -> ThemeMode.SYSTEM }
                    mode = m
                    prefs.themeMode = m
                },
            )
        }
    }
}
