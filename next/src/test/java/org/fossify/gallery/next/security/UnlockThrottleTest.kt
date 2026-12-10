package org.fossify.gallery.next.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UnlockThrottleTest {

    @Before
    fun resetAttempts() {
        UnlockAttempts.clear()
    }

    @Test
    fun firstAttemptsAreFree() {
        assertEquals(0L, unlockLockoutMs(0))
        assertEquals(0L, unlockLockoutMs(UNLOCK_FREE_ATTEMPTS))
    }

    @Test
    fun waitDoublesFromTheFirstLockout() {
        assertEquals(30_000L, unlockLockoutMs(5))
        assertEquals(60_000L, unlockLockoutMs(6))
        assertEquals(120_000L, unlockLockoutMs(7))
        assertEquals(240_000L, unlockLockoutMs(8))
    }

    @Test
    fun waitStopsAtTheCap() {
        assertEquals(UNLOCK_LOCKOUT_MAX_MS, unlockLockoutMs(9))
        assertEquals(UNLOCK_LOCKOUT_MAX_MS, unlockLockoutMs(500))
    }

    @Test
    fun lockoutIsInclusiveOfTheEndInstant() {
        assertTrue(unlockLocked(1_000L, 30_000L))
        assertFalse(unlockLocked(30_000L, 30_000L))
        assertFalse(unlockLocked(31_000L, 30_000L))
    }

    @Test
    fun secondsLeftRoundsUp() {
        assertEquals(0, unlockLockoutSecondsLeft(1_000L, 1_000L))
        assertEquals(1, unlockLockoutSecondsLeft(999L, 1_000L))
        assertEquals(30, unlockLockoutSecondsLeft(0L, 30_000L))
        assertEquals(30, unlockLockoutSecondsLeft(1L, 30_000L))
    }

    @Test
    fun attemptsSurviveAPromptAndStartLockingAfterFour() {
        val now = 10_000L
        repeat(UNLOCK_FREE_ATTEMPTS) {
            assertEquals(0L, UnlockAttempts.registerFailure(now))
        }
        assertEquals(0L, UnlockAttempts.lockedUntil())
        assertEquals(now + 30_000L, UnlockAttempts.registerFailure(now))
        assertEquals(now + 30_000L, UnlockAttempts.lockedUntil())
    }

    @Test
    fun aSuccessfulUnlockClearsTheCount() {
        val now = 10_000L
        repeat(UNLOCK_FREE_ATTEMPTS + 1) { UnlockAttempts.registerFailure(now) }
        assertTrue(UnlockAttempts.lockedUntil() > 0L)
        UnlockAttempts.clear()
        assertEquals(0L, UnlockAttempts.lockedUntil())
        assertEquals(0L, UnlockAttempts.registerFailure(now))
    }
}
