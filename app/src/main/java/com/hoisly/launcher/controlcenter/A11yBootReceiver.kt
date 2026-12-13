package com.hoisly.launcher.controlcenter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Boot, app update and screen-on: puts the accessibility service back and restarts the Shizuku watchdog. */
class A11yBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        A11yKeeper.ensure(context)
    }
}
