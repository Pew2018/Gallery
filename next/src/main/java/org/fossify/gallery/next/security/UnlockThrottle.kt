package org.fossify.gallery.next.security

/**
 * Failed-attempt lockout for the unlock prompt.
 *
 * The prompt used to accept unlimited guesses: a four-digit PIN is 10 000
 * combinations and a pattern pad is small enough to sweep by hand. Four free
 * attempts, then a doubling wait that stops at five minutes. Pure functions so
 * the schedule is unit tested rather than eyeballed.
 */

/** Attempts allowed back to back before the first wait. */
const val UNLOCK_FREE_ATTEMPTS = 4

/** First wait, doubled per further failure. */
const val UNLOCK_LOCKOUT_STEP_MS = 30_000L

/** Longest wait; also the ceiling for absurd failure counts. */
const val UNLOCK_LOCKOUT_MAX_MS = 5 * 60_000L

/** How long to wait after [failures] consecutive wrong credentials. */
fun unlockLockoutMs(failures: Int): Long {
    if (failures <= UNLOCK_FREE_ATTEMPTS) return 0L
    val steps = (failures - UNLOCK_FREE_ATTEMPTS).coerceAtMost(5)
    var wait = UNLOCK_LOCKOUT_STEP_MS
    repeat(steps - 1) {
        wait = (wait * 2).coerceAtMost(UNLOCK_LOCKOUT_MAX_MS)
    }
    return wait.coerceAtMost(UNLOCK_LOCKOUT_MAX_MS)
}

/** True while [now] is still inside the lockout that ends at [lockedUntil]. */
fun unlockLocked(now: Long, lockedUntil: Long): Boolean = now < lockedUntil

/** Whole seconds left, rounded up, for the countdown label. */
fun unlockLockoutSecondsLeft(now: Long, lockedUntil: Long): Int {
    val left = lockedUntil - now
    if (left <= 0L) return 0
    return ((left + 999L) / 1000L).toInt()
}

/**
 * Process-wide failure count.
 *
 * It has to outlive one prompt: closing the sheet and reopening it used to hand
 * the guesser a fresh budget. Only a successful unlock clears it.
 */
object UnlockAttempts {
    private var failures = 0
    private var lockedUntil = 0L

    @Synchronized
    fun lockedUntil(): Long = lockedUntil

    /** Counts one wrong credential and returns the new lockout deadline. */
    @Synchronized
    fun registerFailure(now: Long): Long {
        failures += 1
        val wait = unlockLockoutMs(failures)
        if (wait > 0L) lockedUntil = now + wait
        return lockedUntil
    }

    @Synchronized
    fun clear() {
        failures = 0
        lockedUntil = 0L
    }
}

