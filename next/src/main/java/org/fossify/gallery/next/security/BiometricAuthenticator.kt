package org.fossify.gallery.next.security

import android.os.Handler
import android.os.Looper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import java.util.concurrent.Executor

/**
 * System biometric prompt. The negative button is the backup PIN or pattern,
 * which is drawn with Material 3 on our own page.
 */
class BiometricAuthenticator(
    private val activity: FragmentActivity,
) {
    private val mainExecutor = Executor { command ->
        Handler(Looper.getMainLooper()).post(command)
    }
    private var token = 0
    private var prompt: BiometricPrompt? = null

    fun canAuthenticate(): Boolean {
        val result = BiometricManager.from(activity).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun cancel() {
        token += 1
        prompt?.cancelAuthentication()
        prompt = null
    }

    fun authenticate(
        title: String,
        subtitle: String,
        negativeButton: String,
        onSuccess: () -> Unit,
        onNegative: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val current = ++token
        prompt?.cancelAuthentication()
        val next = BiometricPrompt(
            activity,
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (current != token) return
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (current != token) return
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        onNegative()
                    } else {
                        onError(errString.toString())
                    }
                }
            },
        )
        prompt = next
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButton)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        next.authenticate(info)
    }
}
