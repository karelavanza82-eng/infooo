package com.hoisly.launcher.lockscreen

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

/**
 * Sidik jari / wajah lewat BiometricPrompt resmi Android. Hoisly tidak pernah membaca data biometrik,
 * dan hanya membuka kunci Hoisly, bukan kunci sistem. Wajah muncul hanya bila HP menyediakannya untuk aplikasi.
 */
internal object HoislyBiometric {
    private const val AUTH = BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun isAvailable(context: Context): Boolean = runCatching {
        context.getSystemService(BiometricManager::class.java)?.canAuthenticate(AUTH) == BiometricManager.BIOMETRIC_SUCCESS
    }.getOrDefault(false)

    fun authenticate(context: Context, signal: CancellationSignal, onSuccess: () -> Unit) {
        runCatching {
            val executor = context.mainExecutor
            BiometricPrompt.Builder(context)
                .setTitle("Hoisly")
                .setSubtitle("Fingerprint or Face ID")
                .setAllowedAuthenticators(AUTH)
                .setNegativeButton("Use Passcode", executor) { _, _ -> }
                .build()
                .authenticate(signal, executor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                })
        }
    }
}
