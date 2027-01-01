package com.hoisly.launcher.ui.settings

import android.content.Intent
import android.os.Build
import android.content.Context
import android.app.ActivityManager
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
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

private const val MODEL_NAME = "Hiosly"
private const val MODEL_NUMBER = "HSL-27"
private const val ROM_NUMBER = "MHSL3P/LA"

/** Marketed RAM of this phone: the kernel reports a bit less than the box says, so round up. */
private fun ramLabel(context: Context): String {
    val info = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
    val bytes = if (Build.VERSION.SDK_INT >= 34) info.advertisedMem else info.totalMem
    return "${kotlin.math.ceil(bytes / 1_073_741_824.0).toInt()} GB"
}

/** iOS "About" row: label on the left, value on the right, always one line. */
@Composable
private fun InfoRow(label: String, value: String, onClick: (() -> Unit)? = null) {
    SettingsRow(onClick = onClick) {
        RowTitle(label)
        Spacer(Modifier.width(12.dp))
        Text(
            value, color = SettingsStyle.SecondaryText, fontSize = SettingsStyle.ValueSize,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Chevron()
        }
    }
}

/** Device and project information, laid out like iOS Settings > General > About. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val indo = LocalConfiguration.current.locales[0].language.let { it == "in" || it == "id" }
    fun t(id: String, en: String) = if (indo) id else en
    val open = { url: String ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
    SettingsPage(title = stringResource(R.string.row_about), onBack = onBack) {
        item {
            SettingsCard {
                InfoRow(t("Nama Perangkat", "Device Name"), MODEL_NAME)
                InfoRow(t("Versi Hiosly", "Hiosly Version"), stringResource(R.string.about_version).substringAfterLast(' '))
                InfoRow(t("Nomor Model", "Model Number"), MODEL_NUMBER)
                InfoRow(t("Nomor ROM", "ROM Number"), ROM_NUMBER)
                InfoRow("RAM", remember { ramLabel(context) })
            }
            SectionGap()
        }
        val unsupported = unsupportedFeatures(context)
        if (unsupported.isNotEmpty()) {
            item {
                SectionHeader(t("Tidak didukung di HP ini", "Not supported on this phone"))
                SettingsCard {
                    unsupported.forEach { (feature, reason) -> InfoRow(feature, reason) }
                }
                SectionGap()
            }
        }
        item {
            SettingsCard {
                InfoRow(t("Pengembang", "Developer"), "Muhammadkarrel")
                InfoRow(t("Dibuat di", "Made in"), t("Sragen, Jawa Tengah", "Sragen, Central Java"))
            }
            SectionGap()
        }
        item {
            SettingsCard {
                InfoRow("TikTok", "@vnamry") { open(LINK_TIKTOK) }
                InfoRow("Instagram", "@karelvnmry") { open(LINK_INSTAGRAM) }
                InfoRow(t("Saluran WhatsApp", "WhatsApp Channel"), t("Ikuti", "Follow")) { open(LINK_WA_CHANNEL) }
            }
        }
    }
}
