package org.fossify.gallery.next.security

/** How a system biometric prompt ended, apart from success. */
internal enum class BiometricStop {
    /** The negative button: the user asked for the backup PIN or pattern. */
    Fallback,
    /** The prompt was dismissed. Stay on the unlock surface. */
    Dismiss,
    /** The sensor or the service failed. */
    Failure,
}

/**
 * Platform codes for [androidx.biometric.BiometricPrompt]. The authenticator
 * passes those constants through here so the three endings stay testable.
 */
internal const val BIOMETRIC_ERROR_CANCELED = 5
internal const val BIOMETRIC_ERROR_USER_CANCELED = 10
internal const val BIOMETRIC_ERROR_NEGATIVE_BUTTON = 13

internal fun biometricStop(errorCode: Int): BiometricStop = when (errorCode) {
    BIOMETRIC_ERROR_NEGATIVE_BUTTON -> BiometricStop.Fallback
    BIOMETRIC_ERROR_USER_CANCELED, BIOMETRIC_ERROR_CANCELED -> BiometricStop.Dismiss
    else -> BiometricStop.Failure
}
