package org.fossify.gallery.next.security

/**
 * Unlock timestamps for the current process only. Nothing here is written to disk.
 * Hidden reveal expires [HIDDEN_REVEAL_DURATION_MS] after [grant]; other kinds last
 * until the process is gone.
 */
class UnlockSession {
    private val unlockedAt = HashMap<LockKind, Long>()

    fun grant(kind: LockKind, now: Long) {
        unlockedAt[kind] = now
    }

    fun isUnlocked(kind: LockKind, now: Long): Boolean {
        val at = unlockedAt[kind] ?: return false
        return isUnlockValid(now, at, unlockDurationMs(kind))
    }

    /** Expiry instant. Process-scoped locks use [Long.MAX_VALUE]. Null if never granted. */
    fun unlockUntil(kind: LockKind): Long? {
        val at = unlockedAt[kind] ?: return null
        val duration = unlockDurationMs(kind)
        if (duration == Long.MAX_VALUE) return Long.MAX_VALUE
        val until = at + duration
        if (until < at) return Long.MAX_VALUE
        return until
    }
}
