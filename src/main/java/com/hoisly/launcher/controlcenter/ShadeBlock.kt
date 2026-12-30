package com.hoisly.launcher.controlcenter

import kotlinx.coroutines.runBlocking

/**
 * Mematikan tarikan panel notifikasi bawaan lewat Shizuku, supaya usapan dari tepi atas hanya dipakai Hoisly.
 * `send-disable-flag` mengganti seluruh daftar flag sekaligus, jadi flag CleanBar harus ikut disertakan.
 */
object ShadeBlock {
    @Volatile private var block = false
    @Volatile private var cleanBar = false
    private var sent: String? = null
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()

    fun command(): String {
        val flags = buildList {
            if (cleanBar) addAll(listOf("system-icons", "clock", "notification-icons"))
            if (block) add("statusbar-expansion")
        }
        return "cmd statusbar send-disable-flag " + if (flags.isEmpty()) "none" else flags.joinToString(" ")
    }

    fun set(value: Boolean, cleanBarActive: Boolean) {
        if (value == block && cleanBarActive == cleanBar && sent == command()) return
        block = value
        cleanBar = cleanBarActive
        worker.execute {
            val cmd = command()
            if (cmd != sent && runBlocking { Shell.run(cmd) }) sent = cmd
            if (block) startUninstallGuard()
        }
    }

    /** Skrip milik shell: kalau Hoisly dihapus, tarikan panel bawaan diaktifkan lagi (selama Shizuku masih hidup). */
    private fun startUninstallGuard() {
        val pid = "/data/local/tmp/hoisly_shade.pid"
        val loop = "echo \$\$ > $pid; while pm path com.hoisly.launcher >/dev/null 2>&1; do sleep 3; done; " +
            "cmd statusbar send-disable-flag none; rm -f $pid"
        runBlocking {
            Shell.run("[ -f $pid ] && kill -0 \$(cat $pid) 2>/dev/null || (setsid sh -c '$loop' >/dev/null 2>&1 </dev/null &)")
        }
    }

    /** Dipakai CleanBar, yang menjalankan perintahnya sendiri. */
    fun cleanBarCommand(active: Boolean): String {
        cleanBar = active
        return command().also { sent = it }
    }
}
