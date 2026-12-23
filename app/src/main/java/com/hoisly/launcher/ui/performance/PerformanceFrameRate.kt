package com.hoisly.launcher.ui.performance

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View

/**
 * Keeps the display at its highest refresh rate while the Performance mode effect plays, so a 120 Hz screen is
 * not left at 60 Hz (or lower) by the system's adaptive refresh logic. Released as soon as the effect ends.
 * Every call is guarded: a device that refuses the request just keeps its normal rate.
 */
internal object PerformanceFrameRate {
    fun request(view: View, on: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 35) {
                view.requestedFrameRate =
                    if (on) View.REQUESTED_FRAME_RATE_CATEGORY_HIGH else View.REQUESTED_FRAME_RATE_CATEGORY_NO_PREFERENCE
            }
            val window = view.context.findActivity()?.window ?: return@runCatching
            // Home always asks for the highest rate; other windows only while the effect runs.
            val hold = on || view.context.findActivity() is com.hoisly.launcher.MainActivity
            val best = if (hold) (view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f) else 0f
            val attrs = window.attributes
            if (attrs.preferredRefreshRate != best) {
                attrs.preferredRefreshRate = best
                window.attributes = attrs
            }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
