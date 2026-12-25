package com.hoisly.launcher.lockscreen

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** App-level convenience gate only. It is not Android Keyguard and cannot secure the device. */
object HoislyPinSecurity {
    private const val PREFS = "hoisly_lockscreen_pin"
    private const val SALT = "pin_salt_v1"
    private const val HASH = "pin_hash_v1"
    private const val ENABLED = "pin_gate_enabled_v1"
    private const val ITERATIONS = 180_000
    private const val KEY_BITS = 256

    fun isConfigured(context: Context): Boolean = prefs(context).contains(HASH)

    /**
     * Whether the Hoisly PIN gate should be shown during Lock Screen unlock.
     * Defaults to true to preserve the existing behavior for current installations.
     * Turning this off never deletes the saved PIN hash or salt.
     */
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(ENABLED, enabled).apply()
    }

    fun length(context: Context): Int = prefs(context).getInt("pin_length", 4)

    private fun bootCount(context: Context): Int =
        android.provider.Settings.Global.getInt(context.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0)

    fun markPasscodeEntered(context: Context) {
        prefs(context).edit().putInt("passcode_boot", bootCount(context)).apply()
    }

    fun passcodeEnteredThisBoot(context: Context): Boolean = prefs(context).getInt("passcode_boot", -1) == bootCount(context)

    fun setPin(context: Context, pin: String) {
        require(pin.length in 4..6 && pin.all(Char::isDigit))
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val hash = derive(pin, salt)
        prefs(context).edit()
            .putString(SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putInt("pin_length", pin.length)
            .putString(HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verify(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val salt = p.getString(SALT, null)?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() } ?: return false
        val expected = p.getString(HASH, null)?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() } ?: return false
        return MessageDigest.isEqual(expected, derive(pin, salt))
    }

    fun clear(context: Context) { prefs(context).edit().remove(SALT).remove(HASH).apply() }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
}
