package org.iosclone.keyboard.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.iosclone.keyboard.i18n.I18n

/**
 * Hoisly-integrated keyboard settings: intentionally exposes only keyboard height.
 * All visual/key customization screens from the upstream app are not surfaced.
 */
class SettingsActivity : ComponentActivity() {
    private lateinit var preferences: KeyboardPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = KeyboardPreferences(this)
        I18n.init(this)
        preferences.setUpKeyboardLanguageOnce()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var height by remember { mutableFloatStateOf(preferences.keyboardHeightFactor.coerceIn(0.55f, 1f)) }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.Top,
                    ) {
                        Text("Keyboard", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(8.dp))
                        Text("Atur tinggi keyboard Hoisly", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(36.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tinggi keyboard")
                            Text("${(height * 100).toInt()}%", fontSize = 14.sp)
                        }
                        Slider(
                            value = height,
                            onValueChange = {
                                height = it
                                preferences.keyboardHeightFactor = it
                            },
                            valueRange = 0.55f..1f,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Lebih rendah", style = MaterialTheme.typography.labelSmall)
                            Text("Lebih tinggi", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
