package com.hoisly.launcher.controlcenter

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInFull
import com.hoisly.launcher.ui.settings.IosStandalone
import com.hoisly.launcher.ui.settings.NavRow
import com.hoisly.launcher.ui.settings.SectionFooter
import com.hoisly.launcher.ui.settings.SectionGap
import com.hoisly.launcher.ui.settings.SectionHeader
import com.hoisly.launcher.ui.settings.SettingsCard
import com.hoisly.launcher.ui.settings.SettingsPage
import com.hoisly.launcher.ui.settings.SwitchRow
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/** Lists what the shade needs and opens the right system screen for each missing piece. */
class ControlCenterSetupActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    private val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, _ -> tick++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyDemoExtra(intent)
        try { Shizuku.addRequestPermissionResultListener(shizukuListener) } catch (_: Throwable) {}
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope { IosStandalone { Screen(tick) }  }}
    }

    // The setup screen is often already on top when the command arrives; handle it here too.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyDemoExtra(intent)
        tick++
    }

    private fun applyDemoExtra(i: Intent?) {
        if (i?.hasExtra("demo") == true) Demo.set(this, i.getBooleanExtra("demo", false))
    }

    override fun onResume() {
        super.onResume()
        tick++
        // Came back from a system screen without enabling it: stop instead of reopening it forever.
        val left = openedStep
        openedStep = null
        if (guided && left != null && !AutoSetup.isDone(this, left)) guided = false
        if (guided) advance()
    }

    private var openedStep: SetupStep? = null

    /** True while "Enable everything" is walking through the system screens one by one. */
    private var guided = false

    private fun enableAll() {
        lifecycleScope.launch {
            if (Shell.available() && AutoSetup.grantAllWithShizuku(this@ControlCenterSetupActivity)) {
                tick++
                if (AutoSetup.nextMissing(this@ControlCenterSetupActivity) == null) return@launch
            }
            guided = true
            runtimeAsked = false
            advance()
        }
    }

    /** Runtime permissions are optional (Wi-Fi name, Bluetooth state): ask once, never loop on a denial. */
    private var runtimeAsked = false

    private fun advance() {
        val step = AutoSetup.nextMissing(this, if (runtimeAsked) setOf(SetupStep.Runtime) else emptySet())
        if (step == null) { guided = false; runtimeAsked = false; tick++; return }
        when (step) {
            SetupStep.Runtime -> { runtimeAsked = true; requestPermissions(AutoSetup.runtimePermissions, 1) }
            else -> openedStep = step
        }
        when (step) {
            SetupStep.WriteSettings -> open(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkgUri = true)
            SetupStep.Dnd -> open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            SetupStep.NotificationAccess -> open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            SetupStep.Accessibility -> open(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SetupStep.Runtime -> Unit
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        tick++
        if (guided) advance()
    }

    override fun onDestroy() {
        try { Shizuku.removeRequestPermissionResultListener(shizukuListener) } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun open(action: String, pkgUri: Boolean = false) {
        val i = Intent(action)
        if (pkgUri) i.data = Uri.parse("package:$packageName")
        try { startActivity(i) } catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    @Composable
    private fun Screen(@Suppress("UNUSED_PARAMETER") tick: Int) {
        val ctx: Context = this
        val nm = getSystemService(NotificationManager::class.java)
        val a11y = ShadeService.running != null
        val listener = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(NotifListener.component(ctx).flattenToString()) == true
        val shizuku = Shell.installedAndRunning()

        SettingsPage(title = "Pusat Kontrol", onBack = { finish() }) {
            item {
                SectionFooter("Tarik dari status bar untuk membuka.")
                if (AutoSetup.nextMissing(ctx) != null) {
                    SettingsCard {
                        NavRow(Icons.Rounded.DoneAll, "Aktifkan semua", { enableAll() })
                    }
                }
                SectionHeader("Izin")
                SettingsCard {
                    Item("Aksesibilitas", "Tangkap tarikan status bar", a11y) {
                        open(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    }
                    Item("Akses notifikasi", "Tampilkan dan hapus notifikasi", listener) {
                        open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    }
                    Item("Ubah setelan sistem", "Kecerahan dan rotasi otomatis", Settings.System.canWrite(ctx)) {
                        open(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkgUri = true)
                    }
                    Item("Jangan Ganggu", "Tombol Jangan Ganggu", nm.isNotificationPolicyAccessGranted) {
                        open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    }
                    Item(
                        "Lokasi dan perangkat", "Nama Wi-Fi dan status Bluetooth",
                        granted(Manifest.permission.ACCESS_FINE_LOCATION) && granted(Manifest.permission.BLUETOOTH_CONNECT),
                    ) {
                        requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.BLUETOOTH_CONNECT), 1)
                    }
                    // Only adb (or Shizuku) can grant this one: tapping copies the command.
                    Item("Setelan aman (adb)", "Ketuk untuk salin perintah", granted(Manifest.permission.WRITE_SECURE_SETTINGS)) {
                        getSystemService(ClipboardManager::class.java).setPrimaryClip(
                            ClipData.newPlainText("adb", "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"),
                        )
                        Toast.makeText(ctx, "Perintah disalin", Toast.LENGTH_SHORT).show()
                    }
                    Item("Shizuku", "Opsional, kontrol radio langsung", Shell.available()) {
                        if (shizuku) Shell.requestPermission() else open(Settings.ACTION_SETTINGS)
                    }
                }
                SectionGap()
                SettingsCard {
                    if (Demo.enabled(ctx)) {
                        // Shown only while it's on, so sample notifications can't be left on by accident.
                        Item("Mode tangkapan layar", "Matikan notifikasi contoh", true, onOff = {
                            Demo.set(ctx, false); this@ControlCenterSetupActivity.tick++
                        }) {}
                    }
                    NavRow(Icons.Rounded.GridView, "Edit tombol", { startActivity(Intent(ctx, TileEditActivity::class.java)) })
                    NavRow(Icons.Rounded.OpenInFull, "Buka Pusat Kontrol", { ShadeService.running?.let { finish(); it.openShade() } })
                }
                SectionGap()
            }
        }
    }

    /** One line of title, one of description and the liquid-glass switch. */
    @Composable
    private fun Item(title: String, sub: String, ok: Boolean, onOff: (() -> Unit)? = null, onFix: () -> Unit) {
        SwitchRow(
            title = title,
            description = sub,
            checked = ok,
            // Permissions are revoked in the system screens, so an enabled switch only changes if onOff is given.
            onCheckedChange = { on -> if (on) onFix() else onOff?.invoke() },
        )
    }
}
