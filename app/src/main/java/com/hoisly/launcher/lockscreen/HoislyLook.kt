package com.hoisly.launcher.lockscreen

import android.content.Context

/** Tampilan bawaan Hoisly (jam tinggi panjang, kaca transparan): dipasang sekali untuk lock screen dan NC. */
object HoislyLook {
    fun applyOnce(c: Context) {
        runCatching {
            val flag = c.getSharedPreferences("hoisly_look", Context.MODE_PRIVATE)
            if (flag.getBoolean("v251", false)) return
            val weight = weightAt(0.65f)
            LockScreenPreferences.update(c) { it.copy(clockFont = "tall", clockStretchY = 3f, clockWeight = weight, clockDepth = true) }
            NotificationCenterPreferences.update(c) { it.copy(clockFont = "tall", clockStretchY = 3f, clockWeight = weight, clockDepth = true) }
            ClockGlassParams.load(c)
            ClockGlassParams.amount = 0.1f
            ClockGlassParams.bright = 1f
            ClockGlassParams.widen = MAX_WIDEN_PX
            ClockGlassParams.save(c)
            flag.edit().putBoolean("v251", true).apply()
        }.onFailure { android.util.Log.w("Hoisly", "default look failed", it) }
    }
}
