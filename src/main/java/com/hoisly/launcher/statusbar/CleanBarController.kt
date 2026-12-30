package com.hoisly.launcher.statusbar

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

/** CleanBar's status-bar engine hosted by Hoisly. Shizuku therefore authorizes com.hoisly.launcher. */
object CleanBarController {
    private const val REQUEST_CODE = 7462
    private const val PREFS = "hoisly_cleanbar_engine"
    private const val BACKUP_DONE = "backup_done"
    private const val BACKUP_POLICY = "backup_policy"
    private const val BACKUP_POLICY_EXISTS = "backup_policy_exists"
    private val blacklistTables = listOf("secure", "system", "global")
    private val blacklistKey = "icon_blacklist"
    private val cleanBarSlots = listOf(
        "battery", "clock", "time", "wifi", "mobile", "phone_signal", "data_connection", "vpn",
        "airplane", "hotspot", "alarm_clock", "volume", "headset", "wireless_headset",
        "bluetooth_handsfree_battery", "bluetooth", "location", "gps", "zen", "cast", "nfc",
        "micphone", "call_record", "privacy_mode", "sync_failing", "sync_active", "camera", "mute", "managed_profile"
    )

    fun shizukuRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    fun hasPermission(): Boolean = shizukuRunning() && runCatching {
        !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestPermission() {
        if (shizukuRunning() && !runCatching { Shizuku.isPreV11() }.getOrDefault(true)) {
            runCatching { Shizuku.requestPermission(REQUEST_CODE) }
        }
    }

    fun requestCode(): Int = REQUEST_CODE

    /** Runs CleanBar's global SystemUI/immersive sequence and verifies the policy was applied. */
    fun apply(context: Context, hide: Boolean): Result<Unit> = runCatching {
        check(hasPermission()) { "Shizuku belum aktif atau izin Hoisly belum diberikan" }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (hide) {
            if (!prefs.getBoolean(BACKUP_DONE, false)) captureOriginalSettings(prefs)
            // CleanBar sequence: clear demo/disable state, then disable system slots and apply global immersive policy.
            runShell("am broadcast -a com.android.systemui.demo -e command exit", allowFailure = true)
            runShell("cmd statusbar send-disable-flag none", allowFailure = true)
            runShell(com.hoisly.launcher.controlcenter.ShadeBlock.cleanBarCommand(true), allowFailure = true)
            runShell("settings put global policy_control 'immersive.status=*'")
            val policy = runShell("settings get global policy_control")
            check(policy.contains("immersive.status")) { "System Android tidak menerapkan immersive.status" }
            blacklistTables.forEach { table ->
                val previous = runShell("settings get $table $blacklistKey", allowFailure = true)
                val existing = previous.takeUnless { it.isBlank() || it == "null" }.orEmpty()
                val merged = (existing.split(',').filter { it.isNotBlank() } + cleanBarSlots).distinct().joinToString(",")
                runShell("settings put $table $blacklistKey ${quote(merged)}", allowFailure = true)
            }
            // A successful settings write alone is not enough: require the global policy read-back.
            prefs.edit().putBoolean("active", true).commit()
            startUninstallGuard(context.packageName, prefs)
        } else {
            runShell("touch $GUARD_OFF; [ -f $GUARD_PID ] && kill \$(cat $GUARD_PID) 2>/dev/null; rm -f $GUARD_PID", allowFailure = true)
            restoreOriginalSettings(prefs)
            runShell(com.hoisly.launcher.controlcenter.ShadeBlock.cleanBarCommand(false), allowFailure = true)
            runShell("cmd statusbar send-disable-flag-2 none", allowFailure = true)
            runShell("am broadcast -a com.android.systemui.demo -e command exit", allowFailure = true)
            prefs.edit().putBoolean("active", false).commit()
        }
        Unit
    }

    /** Menyalakan ulang penjaga uninstall bila status bar sedang disembunyikan. */
    fun ensureGuard(context: Context) {
        if (!isActive(context) || !hasPermission()) return
        runCatching { startUninstallGuard(context.packageName, context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)) }
    }

    /** Cadangan bisa berisi sisa Hoisly lama (hapus lalu pasang lagi); jangan dipulihkan sebagai "asli". */
    private fun originalPolicy(value: String): String = if (value.contains("immersive.status=*")) "" else value
    private fun originalIcons(value: String): String {
        val slots = value.split(',').filter { it.isNotBlank() }
        return if (slots.containsAll(cleanBarSlots)) (slots - cleanBarSlots.toSet()).joinToString(",") else value
    }

    private const val GUARD = "/data/local/tmp/hoisly_clean.sh"
    private const val GUARD_PID = "/data/local/tmp/hoisly_clean.pid"
    private const val GUARD_OFF = "/data/local/tmp/hoisly_clean.off"

    /**
     * Skrip kecil milik shell (bukan milik Hoisly): kalau Hoisly dihapus, pengaturan sistem yang diubah
     * dikembalikan lalu skrip selesai. Hanya hidup selama Shizuku hidup (hilang setelah HP dimulai ulang).
     */
    private fun startUninstallGuard(pkg: String, prefs: android.content.SharedPreferences) {
        fun restore(table: String, key: String, existed: Boolean, value: String) =
            if (existed) "settings put $table $key ${quote(value)}" else "settings delete $table $key"
        val restoreLines = buildList {
            val oldPolicy = originalPolicy(prefs.getString(BACKUP_POLICY, "").orEmpty())
            add(restore("global", "policy_control", oldPolicy.isNotBlank(), oldPolicy))
            blacklistTables.forEach {
                val icons = originalIcons(prefs.getString("backup_$it", "").orEmpty())
                add(restore(it, blacklistKey, icons.isNotBlank(), icons))
            }
            add("settings put global heads_up_notifications_enabled 1")
            add("cmd statusbar send-disable-flag none")
            add("cmd statusbar send-disable-flag-2 none")
        }.joinToString("\n")
        val script = "echo \$\$ > $GUARD_PID\n" +
            "while pm path $pkg >/dev/null 2>&1; do\n  [ -f $GUARD_OFF ] && exit 0\n  sleep 3\ndone\n" +
            "$restoreLines\nrm -f $GUARD_PID $GUARD\n"
        runShell(
            "rm -f $GUARD_OFF; [ -f $GUARD_PID ] && kill \$(cat $GUARD_PID) 2>/dev/null; " +
                "cat > $GUARD <<'HOISLY_EOF'\n$script\nHOISLY_EOF\n" +
                "(setsid sh $GUARD >/dev/null 2>&1 </dev/null &)",
            allowFailure = true,
        )
    }

    fun isActive(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("active", false)

    private fun captureOriginalSettings(prefs: android.content.SharedPreferences) {
        val policy = runShell("settings get global policy_control", allowFailure = true)
        val edit = prefs.edit()
            .putBoolean(BACKUP_DONE, true)
            .putBoolean(BACKUP_POLICY_EXISTS, policy.isNotBlank() && policy != "null")
            .putString(BACKUP_POLICY, policy.takeUnless { it == "null" }.orEmpty())
        blacklistTables.forEach { table ->
            val value = runShell("settings get $table $blacklistKey", allowFailure = true)
            edit.putBoolean("backup_${table}_exists", value.isNotBlank() && value != "null")
                .putString("backup_${table}", value.takeUnless { it == "null" }.orEmpty())
        }
        check(edit.commit()) { "Tidak dapat menyimpan cadangan pengaturan Android" }
    }

    private fun restoreOriginalSettings(prefs: android.content.SharedPreferences) {
        if (prefs.getBoolean(BACKUP_DONE, false)) {
            val policy = originalPolicy(prefs.getString(BACKUP_POLICY, "").orEmpty())
            if (policy.isNotBlank()) {
                runShell("settings put global policy_control ${quote(policy)}", allowFailure = true)
            } else runShell("settings delete global policy_control", allowFailure = true)
            blacklistTables.forEach { table ->
                val icons = originalIcons(prefs.getString("backup_$table", "").orEmpty())
                if (icons.isNotBlank()) {
                    runShell("settings put $table $blacklistKey ${quote(icons)}", allowFailure = true)
                } else runShell("settings delete $table $blacklistKey", allowFailure = true)
            }
            prefs.edit().clear().putBoolean("active", false).commit()
        }
    }

    private fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun runShell(command: String, allowFailure: Boolean = false): String {
        check(hasPermission()) { "Izin Shizuku Hoisly tidak tersedia" }
        val process = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
            .invoke(null, arrayOf("sh", "-c", command), null, null) as Process
        try {
            val stdout = StringBuilder()
            val stderr = StringBuilder()
            BufferedReader(InputStreamReader(process.inputStream)).use { it.forEachLine { line -> stdout.append(line).append('\n') } }
            BufferedReader(InputStreamReader(process.errorStream)).use { it.forEachLine { line -> stderr.append(line).append('\n') } }
            val code = process.waitFor()
            if (!allowFailure) check(code == 0) { stderr.toString().trim().ifBlank { "Perintah gagal: $command (exit $code)" } }
            return stdout.toString().trim()
        } finally { process.destroy() }
    }
}
