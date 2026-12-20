package com.hoisly.launcher

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Info
import com.hoisly.launcher.ui.settings.IosStandalone
import com.hoisly.launcher.ui.settings.NavRow
import com.hoisly.launcher.ui.settings.SectionFooter
import com.hoisly.launcher.ui.settings.SectionGap
import com.hoisly.launcher.ui.settings.SettingsCard
import com.hoisly.launcher.ui.settings.SettingsPage
import com.hoisly.launcher.ui.settings.SwitchRow
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.akira.island.ui.Perms
import com.hoisly.launcher.controlcenter.Shell
import com.hoisly.launcher.island.IslandListenerService
import kotlinx.coroutines.launch

/** One button that walks through every access the launcher uses (or grants them all via Shizuku). */
class PermissionsActivity : ComponentActivity() {
    private class Item(val label: String, val done: () -> Boolean, val request: () -> Unit)

    private var refresh by mutableIntStateOf(0)
    private var running = false
    private val asked = HashSet<String>()

    private val runtimeRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh++
        if (running) window.decorView.post { next() }
    }

    private val runtimePermissions: List<String> = buildList {
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.BLUETOOTH_CONNECT)
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.ANSWER_PHONE_CALLS)
        add(Manifest.permission.READ_CALENDAR)
        add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33) {
            add(Manifest.permission.POST_NOTIFICATIONS)
            add(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private val listeners: List<ComponentName> by lazy {
        listOf(
            ComponentName(this, com.akira.island.service.NotifListener::class.java),
            ComponentName(this, com.hoisly.launcher.controlcenter.NotifListener::class.java),
            ComponentName(this, IslandListenerService::class.java),
        )
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun listenerEnabled(c: ComponentName): Boolean =
        getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(c)

    private fun open(action: String, withPackage: Boolean = true) {
        val intent = Intent(action)
        if (withPackage) intent.data = Uri.parse("package:$packageName")
        runCatching { startActivity(intent) }
            .onFailure { runCatching { startActivity(Intent(action)) } }
    }

    private fun items(): List<Item> = buildList {
        add(Item("Izin dasar", { runtimePermissions.all(::granted) }) {
            runtimeRequest.launch(runtimePermissions.toTypedArray())
        })
        add(Item("Akses semua file", { Environment.isExternalStorageManager() }) {
            open(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        })
        add(Item("Tampil di atas aplikasi lain", { Settings.canDrawOverlays(this@PermissionsActivity) }) {
            open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        })
        add(Item("Ubah setelan sistem", { Settings.System.canWrite(this@PermissionsActivity) }) {
            open(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        })
        add(Item("Jangan Ganggu", { getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted }) {
            open(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, false)
        })
        listeners.forEachIndexed { i, c ->
            add(Item("Akses notifikasi ${i + 1}/${listeners.size}", { listenerEnabled(c) }) {
                val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, c.flattenToString())
                runCatching { startActivity(detail) }
                    .onFailure { open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, false) }
            })
        }
        add(Item("Aksesibilitas", { Perms.accessibility(this@PermissionsActivity) }) {
            open(Settings.ACTION_ACCESSIBILITY_SETTINGS, false)
        })
        add(Item("Baterai tanpa batasan", { Perms.batteryUnrestricted(this@PermissionsActivity) }) {
            Perms.openBattery(this@PermissionsActivity)
        })
    }

    /** Opens the next missing item once; a refused item is not repeated until the button is tapped again. */
    private fun next() {
        val item = items().firstOrNull { !it.done() && it.label !in asked }
        if (item == null) {
            running = false
        } else {
            asked += item.label
            item.request()
        }
    }

    private fun start() {
        asked.clear()
        running = true
        lifecycleScope.launch {
            if (Shell.available()) grantWithShizuku()
            refresh++
            next()
        }
    }

    private suspend fun grantWithShizuku() {
        val pkg = packageName
        runtimePermissions.forEach { Shell.run("pm grant $pkg $it") }
        Shell.run("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
        listOf("MANAGE_EXTERNAL_STORAGE", "SYSTEM_ALERT_WINDOW", "WRITE_SETTINGS")
            .forEach { Shell.run("appops set $pkg $it allow") }
        Shell.run("cmd notification allow_dnd $pkg")
        listeners.forEach { Shell.run("cmd notification allow_listener ${it.flattenToString()}") }
        Shell.run("cmd deviceidle whitelist +$pkg")
        val a11y = ComponentName(this, com.akira.island.service.IslandService::class.java).flattenToString()
        if (!Perms.accessibility(this)) {
            Shell.run(
                "cur=\$(settings get secure enabled_accessibility_services); " +
                    "case \"\$cur\" in null|'') new='$a11y' ;; *) new=\"\$cur:$a11y\" ;; esac; " +
                    "settings put secure enabled_accessibility_services \"\$new\"; " +
                    "settings put secure accessibility_enabled 1",
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refresh++
        // Returning from a system settings page: continue with the next missing item.
        if (running) window.decorView.postDelayed({ if (running && hasWindowFocus()) next() }, 500)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
            IosStandalone {
                val tick = refresh
                SettingsPage(title = "Perizinan", onBack = { finish() }) {
                    item {
                        SettingsCard {
                            NavRow(Icons.Rounded.DoneAll, "Izinkan Semua", ::start)
                        }
                        SectionGap()
                        SettingsCard {
                            items().forEach { item ->
                                val done = tick >= 0 && item.done()
                                SwitchRow(item.label, done, { on -> if (on) item.request() })
                            }
                        }
                        SectionFooter("Terkunci? Info aplikasi → ⋮ → Izinkan setelan terbatas.")
                        SettingsCard {
                            NavRow(Icons.Rounded.Info, "Info aplikasi", { Perms.openAppDetails(this@PermissionsActivity) })
                        }
                        SectionGap()
                    }
                }
            }
         }}
    }
}
