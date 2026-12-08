package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Where a settings-search result wants to land INSIDE a screen, not just on the screen. The search sets [pending]
 * and navigates; the target screen reads it once, opens the right dialog / sheet and calls [consume].
 */
object SettingsDeepLink {
    const val ICON_PACK = "icon_pack"
    const val LOCK_WIDGETS = "lock_widgets"
    const val LOCK_STUDIO = "lock_studio"

    var pending: String? by mutableStateOf(null)
        private set

    fun request(target: String) { pending = target }

    /** True (and cleared) when [target] was requested. */
    fun consume(target: String): Boolean {
        if (pending != target) return false
        pending = null
        return true
    }
}
