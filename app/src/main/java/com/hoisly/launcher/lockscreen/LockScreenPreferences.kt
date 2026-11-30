package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings of the Hoisly lock screen.
 *
 * The lock screen has ONE fixed look (the "iOS Glass" preset). The only things the user can change
 * are the wallpaper and how bright / see-through the glass clock is. Security is not touched:
 * PIN, pattern and biometrics stay with Android.
 */
data class LockScreenPreferences(
    val enabled: Boolean = false,
    /** Wallpaper picked by the user; empty = the system wallpaper. */
    val wallpaperUri: String = "",
    /** 0 = almost fully transparent glass clock, 1 = bright solid white clock. */
    val clockBrightness: Float = DEFAULT_CLOCK_BRIGHTNESS,
    /** SHA-256 digest for the optional Hoisly-only PIN (not Android device security). */
    val pinHash: String = "",
) {
    fun normalized(): LockScreenPreferences = copy(
        clockBrightness = clockBrightness.coerceIn(MIN_CLOCK_BRIGHTNESS, MAX_CLOCK_BRIGHTNESS),
    )

    companion object {
        private const val FILE = "hoisly_lockscreen"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WALLPAPER = "v2_wallpaper_uri"
        private const val KEY_BRIGHTNESS = "v3_clock_brightness"
        private const val KEY_PIN_HASH = "hoisly_pin_hash"

        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        /** Short diagnostic of the last attempt to show the lock screen (shown in settings). */
        val lastLaunch = MutableStateFlow("No attempt since the app was opened")

        /** True while the Hoisly lock screen is on screen. */
        @Volatile var visible = false

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val d = LockScreenPreferences()
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean(KEY_ENABLED, d.enabled),
                wallpaperUri = p.getString(KEY_WALLPAPER, d.wallpaperUri) ?: d.wallpaperUri,
                clockBrightness = p.getFloat(KEY_BRIGHTNESS, d.clockBrightness),
                pinHash = p.getString(KEY_PIN_HASH, "") ?: "",
            ).normalized()
            initialized = true
        }

        @Synchronized
        fun update(context: Context, change: (LockScreenPreferences) -> LockScreenPreferences) {
            init(context)
            val n = change(mutable.value).normalized()
            if (n == mutable.value) return
            mutable.value = n
            write(context, n)
        }

        /** Back to the default look (system wallpaper, default clock brightness); keeps the on/off switch. */
        fun reset(context: Context) = update(context) { LockScreenPreferences(enabled = it.enabled, pinHash = it.pinHash) }

        fun hashPin(pin: String): String = java.security.MessageDigest.getInstance("SHA-256")
            .digest(pin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        fun pinMatches(pin: String, hash: String): Boolean = hash.isNotBlank() && hashPin(pin) == hash

        private fun write(context: Context, n: LockScreenPreferences) {
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, n.enabled)
                .putString(KEY_WALLPAPER, n.wallpaperUri)
                .putFloat(KEY_BRIGHTNESS, n.clockBrightness)
                .putString(KEY_PIN_HASH, n.pinHash)
                .apply()
        }
    }
}

const val MIN_CLOCK_BRIGHTNESS = 0f
const val MAX_CLOCK_BRIGHTNESS = 1f
/** Matches the see-through glass clock of the "PRESET V11 iOS GLASS" reference. */
const val DEFAULT_CLOCK_BRIGHTNESS = 0.35f
