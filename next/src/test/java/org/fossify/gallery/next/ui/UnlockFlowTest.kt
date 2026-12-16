package org.fossify.gallery.next.ui

import org.fossify.gallery.next.security.BIOMETRIC_ERROR_CANCELED
import org.fossify.gallery.next.security.BIOMETRIC_ERROR_NEGATIVE_BUTTON
import org.fossify.gallery.next.security.BIOMETRIC_ERROR_USER_CANCELED
import org.fossify.gallery.next.security.BackupMethod
import org.fossify.gallery.next.security.BiometricStop
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.security.biometricStop
import org.junit.Assert.assertEquals
import org.junit.Test

class UnlockFlowTest {

    @Test
    fun biometricStopSeparatesFallbackDismissAndFailure() {
        assertEquals(BiometricStop.Fallback, biometricStop(BIOMETRIC_ERROR_NEGATIVE_BUTTON))
        assertEquals(BiometricStop.Dismiss, biometricStop(BIOMETRIC_ERROR_USER_CANCELED))
        assertEquals(BiometricStop.Dismiss, biometricStop(BIOMETRIC_ERROR_CANCELED))
        assertEquals(BiometricStop.Failure, biometricStop(7))
    }

    @Test
    fun pinAndPatternStartOnTheirCredential() {
        assertEquals(UnlockPhase.Pin, initialUnlock(LockConfig(method = LockMethod.Pin)).phase)
        assertEquals(UnlockPhase.Pattern, initialUnlock(LockConfig(method = LockMethod.Pattern)).phase)
        assertEquals(UnlockPhase.Landing, initialUnlock(LockConfig(method = LockMethod.Biometric)).phase)
    }

    @Test
    fun biometricBeginsOnTheSystemPrompt() {
        val next = UnlockModel().begin(
            LockConfig(method = LockMethod.Biometric, biometricBackup = BackupMethod.Pin),
        )
        assertEquals(UnlockPhase.Waiting, next.phase)
        assertEquals(false, next.backup)
    }

    @Test
    fun dismissReturnsToTheLanding() {
        val waiting = UnlockModel(phase = UnlockPhase.Waiting)
        val next = waiting.afterBiometric(
            BiometricStop.Dismiss,
            LockConfig(method = LockMethod.Biometric, biometricBackup = BackupMethod.Pin),
        )
        assertEquals(UnlockPhase.Landing, next.phase)
        assertEquals(false, next.failed)
    }

    @Test
    fun negativeButtonOpensTheBackup() {
        val pin = UnlockModel(phase = UnlockPhase.Waiting).afterBiometric(
            BiometricStop.Fallback,
            LockConfig(method = LockMethod.Biometric, biometricBackup = BackupMethod.Pin),
        )
        assertEquals(UnlockPhase.Pin, pin.phase)
        assertEquals(true, pin.backup)
        val pattern = UnlockModel(phase = UnlockPhase.Waiting).afterBiometric(
            BiometricStop.Fallback,
            LockConfig(method = LockMethod.Biometric, biometricBackup = BackupMethod.Pattern),
        )
        assertEquals(UnlockPhase.Pattern, pattern.phase)
    }

    @Test
    fun failureStaysOnTheLandingForARetry() {
        val next = UnlockModel(phase = UnlockPhase.Waiting).afterBiometric(
            BiometricStop.Failure,
            LockConfig(method = LockMethod.Biometric, biometricBackup = BackupMethod.Pin),
        )
        assertEquals(UnlockPhase.Landing, next.phase)
        assertEquals(true, next.failed)
        assertEquals(false, next.backup)
    }
}
