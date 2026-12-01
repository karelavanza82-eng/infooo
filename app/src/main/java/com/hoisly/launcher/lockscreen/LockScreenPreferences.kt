package com.hoisly.launcher.lockscreen

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Settings of the Hoisly lock screen.
 *
 * The lock screen has ONE fixed look (the "iOS Glass" preset). The only things the user can change
 * are the wallpaper and how bright / see-through the glass clock is. Security is not touched:
 * PIN, pattern and biometrics stay with Android. The optional Shizuku lock only blocks navigation.
 */
data class LockScreenPreferences(
    val enabled: Boolean = false,
    /** Wallpaper picked by the user; empty = the system wallpaper. */
    val wallpaperUri: String = "",
    /** 0 = almost fully transparent glass clock, 1 = bright solid white clock. */
    val clockBrightness: Float = DEFAULT_CLOCK_BRIGHTNESS,
    /**
     * How far (dp) the date + clock block is moved DOWN from the top. The clock keeps its exact size and
     * shape; only its height on the screen changes, so the Dynamic Island no longer covers it.
     */
    val clockOffsetY: Float = DEFAULT_CLOCK_OFFSET_Y,
    /** While the lock screen is up, block Home/Recents/Back through the shared Hoisly Shizuku grant. */
    val shizukuLock: Boolean = false,
) {
    fun normalized(): LockScreenPreferences = copy(
        clockBrightness = clockBrightness.coerceIn(MIN_CLOCK_BRIGHTNESS, MAX_CLOCK_BRIGHTNESS),
        clockOffsetY = clockOffsetY.coerceIn(MIN_CLOCK_OFFSET_Y, MAX_CLOCK_OFFSET_Y),
    )

    companion object {
        private const val FILE = "hoisly_lockscreen"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WALLPAPER = "v2_wallpaper_uri"
        private const val KEY_BRIGHTNESS = "v3_clock_brightness"
        private const val KEY_CLOCK_OFFSET = "v4_clock_offset_y"
        private const val KEY_SHIZUKU_LOCK = "shizuku_lock"
        private const val LEGACY_KEY_PIN_HASH = "hoisly_pin_hash"

        private val mutable = MutableStateFlow(LockScreenPreferences())
        val state: StateFlow<LockScreenPreferences> = mutable
        @Volatile private var initialized = false

        /** Short diagnostic of the last attempt to show the lock screen (shown in settings). */
        val lastLaunch = MutableStateFlow("No attempt since the app was opened")

        /** True while the Hoisly lock screen is on screen. */
        @Volatile var visible = false

        /** True from the moment the lock screen was shown until the device is unlocked or the screen turns off. */
        @Volatile var sessionActive = false

        /**
         * Until this uptime (ms) the Recents/Home guard stands down. Set right before the lock screen
         * hands over to the secure camera or the wallpaper picker, which legitimately cover it.
         */
        @Volatile var guardPausedUntil = 0L

        fun pauseGuard(ms: Long = 90_000L) { guardPausedUntil = android.os.SystemClock.uptimeMillis() + ms }
        fun resumeGuard() { guardPausedUntil = 0L }
        fun guardPaused(): Boolean = android.os.SystemClock.uptimeMillis() < guardPausedUntil

        @Synchronized
        fun init(context: Context) {
            if (initialized) return
            val p = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            val d = LockScreenPreferences()
            mutable.value = LockScreenPreferences(
                enabled = p.getBoolean(KEY_ENABLED, d.enabled),
                wallpaperUri = p.getString(KEY_WALLPAPER, d.wallpaperUri) ?: d.wallpaperUri,
                clockBrightness = p.getFloat(KEY_BRIGHTNESS, d.clockBrightness),
                clockOffsetY = p.getFloat(KEY_CLOCK_OFFSET, d.clockOffsetY),
                shizukuLock = p.getBoolean(KEY_SHIZUKU_LOCK, d.shizukuLock),
            ).normalized()
            // The Hoisly-only PIN was removed: drop any stored hash.
            if (p.contains(LEGACY_KEY_PIN_HASH)) p.edit().remove(LEGACY_KEY_PIN_HASH).apply()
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
        fun reset(context: Context) = update(context) { LockScreenPreferences(enabled = it.enabled, shizukuLock = it.shizukuLock) }

        private fun write(context: Context, n: LockScreenPreferences) {
            context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, n.enabled)
                .putString(KEY_WALLPAPER, n.wallpaperUri)
                .putFloat(KEY_BRIGHTNESS, n.clockBrightness)
                .putFloat(KEY_CLOCK_OFFSET, n.clockOffsetY)
                .putBoolean(KEY_SHIZUKU_LOCK, n.shizukuLock)
                .apply()
        }
    }
}

const val MIN_CLOCK_BRIGHTNESS = 0f
const val MAX_CLOCK_BRIGHTNESS = 1f
/** Matches the see-through glass clock of the "PRESET V11 iOS GLASS" reference. */
const val DEFAULT_CLOCK_BRIGHTNESS = 0.35f

/** Range of the clock height setting, in dp moved down from the top. 0 = the old (highest) position. */
const val MIN_CLOCK_OFFSET_Y = 0f
const val MAX_CLOCK_OFFSET_Y = 120f
const val DEFAULT_CLOCK_OFFSET_Y = 24f
