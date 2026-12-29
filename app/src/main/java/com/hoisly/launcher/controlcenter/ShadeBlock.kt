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
        }
    }

    /** Dipakai CleanBar, yang menjalankan perintahnya sendiri. */
    fun cleanBarCommand(active: Boolean): String {
        cleanBar = active
        return command().also { sent = it }
    }
}
