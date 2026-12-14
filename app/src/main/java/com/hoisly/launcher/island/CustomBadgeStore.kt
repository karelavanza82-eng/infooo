package com.hoisly.launcher.island

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** User-defined visual badge counts, stored separately from Android notification totals. */
object CustomBadgeStore {
    private const val PREFS = "hoisly_custom_badges"
    private val mutable = MutableStateFlow<Map<String, Long>>(emptyMap())
    val counts: StateFlow<Map<String, Long>> = mutable

    @Synchronized fun load(context: Context) {
        val values = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            .mapNotNull { (key, value) -> (value as? Long)?.takeIf { it >= 0L }?.let { key to it } }
            .toMap()
        mutable.value = values
    }

    @Synchronized fun set(context: Context, key: String, value: Long?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (value == null) prefs.edit().remove(key).apply() else prefs.edit().putLong(key, value.coerceAtMost(999_999_999L)).apply()
        mutable.value = prefs.all.mapNotNull { (name, stored) ->
            (stored as? Long)?.takeIf { it >= 0L }?.let { name to it }
        }.toMap()
    }
}
