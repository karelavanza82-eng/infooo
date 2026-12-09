package com.hoisly.launcher.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.onboarding.AppLogo

private const val LINK_TIKTOK = "https://www.tiktok.com/@vnamry"
private const val LINK_INSTAGRAM = "https://www.instagram.com/karelvnmry?jplx=MXR4djEzbDRvcXBrdw=="
private const val LINK_WA_CHANNEL = "https://whatsapp.com/channel/0029Vb8vm7G2phHQlnSTo10T"

/** One tappable profile row. The link is never shown: a tap opens it straight away. */
@Composable
private fun SocialRow(label: String, url: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // The app's own mark in the single Hoisly settings accent (only the art's alpha is used, then tinted).
        val accent = SettingsStyle.Tile.Gray
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = .12f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_mono_art),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(accent),
                // The art has wide empty margins: enlarge it so the mark fills the tile (the Box clips the rest).
                modifier = Modifier.requiredSize(100.dp),
            )
        }
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Project credits and build information. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.row_about), onBack = onBack) {
        item {
            SettingsCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppLogo(size = 120.dp)
                    Text("Hiosly", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.about_description), color = Color.White.copy(alpha = 0.78f), fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.about_version), color = Color.White.copy(alpha = 0.68f), fontSize = 16.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        item {
            SettingsCard {
                Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.about_developer), color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
                    Text("Muhammadkarrel", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.about_project_location), color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
                    Text(stringResource(R.string.about_project_location_value), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            Spacer(Modifier.height(24.dp))
            SettingsCard {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    SocialRow("TikTok", LINK_TIKTOK)
                    SocialRow("Instagram", LINK_INSTAGRAM)
                    SocialRow("Saluran WhatsApp", LINK_WA_CHANNEL)
                }
            }
        }
    }
}
