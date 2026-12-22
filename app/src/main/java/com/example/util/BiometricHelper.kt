package com.example.util

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import com.example.R

/**
 * Pure platform BiometricPrompt helper (no androidx.biometric needed).
 * Works natively on Android 9–14+ including Android 14 under-display/side fingerprint & face unlock.
 */
object BiometricHelper {

    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(BiometricManager::class.java) ?: return false
            val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            } else {
                @Suppress("DEPRECATION")
                return manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            }
            return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }
        return false
    }

    fun showPrompt(
        activity: Activity,
        targetAppName: String,
        onSuccess: () -> Unit,
        onDismiss: () -> Unit = {}
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !isAvailable(activity)) {
            onDismiss()
            return null
        }

        val cancellationSignal = CancellationSignal()
        val builder = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.biometric_prompt_title, targetAppName))
            .setSubtitle(activity.getString(R.string.biometric_prompt_subtitle))
            .setNegativeButton(
                activity.getString(R.string.biometric_prompt_negative),
                activity.mainExecutor
            ) { _, _ -> onDismiss() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
        }

        val prompt = builder.build()
        prompt.authenticate(
            cancellationSignal,
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onDismiss()
                }
            }
        )
        return cancellationSignal
    }
}
