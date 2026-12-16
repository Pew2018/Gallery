package org.fossify.gallery.next.ui

import org.fossify.gallery.next.security.BackupMethod
import org.fossify.gallery.next.security.BiometricStop
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockMethod

internal enum class UnlockPhase {
    Landing,
    Pin,
    Pattern,
    Waiting,
}

internal data class UnlockModel(
    val phase: UnlockPhase = UnlockPhase.Landing,
    val backup: Boolean = false,
    val failed: Boolean = false,
)

/** What the surface shows before the user has done anything. */
internal fun initialUnlock(config: LockConfig): UnlockModel = when (config.method) {
    LockMethod.Pin -> UnlockModel(phase = UnlockPhase.Pin)
    LockMethod.Pattern -> UnlockModel(phase = UnlockPhase.Pattern)
    else -> UnlockModel()
}

/** Start the credential this config asks for. Biometric waits for the system sheet. */
internal fun UnlockModel.begin(config: LockConfig): UnlockModel {
    if (config.method == LockMethod.Off) return this
    return showCredential(config, backup = false, failed = false)
}

/** Leave biometric for the saved backup PIN or pattern. */
internal fun UnlockModel.fallback(config: LockConfig): UnlockModel =
    showCredential(config, backup = true, failed = false)

internal fun UnlockModel.afterBiometric(stop: BiometricStop, config: LockConfig): UnlockModel =
    when (stop) {
        BiometricStop.Dismiss -> copy(phase = UnlockPhase.Landing, failed = false)
        BiometricStop.Fallback -> fallback(config)
        BiometricStop.Failure -> copy(phase = UnlockPhase.Landing, failed = true)
    }

private fun showCredential(config: LockConfig, backup: Boolean, failed: Boolean): UnlockModel {
    val phase = when {
        !backup && config.method == LockMethod.Biometric -> UnlockPhase.Waiting
        config.method == LockMethod.Pattern && !backup -> UnlockPhase.Pattern
        backup && config.biometricBackup == BackupMethod.Pattern -> UnlockPhase.Pattern
        else -> UnlockPhase.Pin
    }
    val usingBackup = backup || config.method != LockMethod.Biometric
    return UnlockModel(phase = phase, backup = usingBackup, failed = failed)
}
