package org.fossify.gallery.next.security

import kotlinx.serialization.Serializable
import org.fossify.gallery.next.files.MediaChange

/** Six locks sharing one credential. Names are the JSON keys in `locks.json`. */
@Serializable
enum class LockKind {
    App,
    Hidden,
    ExcludedVisible,
    Delete,
    Favorites,
    PhotoConfigs,
}

@Serializable
enum class LockMethod {
    Off,
    Pin,
    Pattern,
    Biometric,
}

/** Backup credential required whenever [LockMethod.Biometric] is saved. */
@Serializable
enum class BackupMethod {
    Pin,
    Pattern,
}

@Serializable
data class LockConfig(
    val method: LockMethod = LockMethod.Off,
    val pin: String? = null,
    val pattern: List<Int>? = null,
    val biometricBackup: BackupMethod? = null,
)

const val LOCKS_SCHEMA_VERSION = 2

/** Schema 1 stored a separate [LockConfig] for each [LockKind]. */
const val LOCKS_SCHEMA_V1 = 1
const val MIN_PIN_LENGTH = 4
const val MAX_PIN_LENGTH = 8
const val MIN_PATTERN_LENGTH = 4
const val PATTERN_DOT_COUNT = 9

/** Hidden-item reveal window. The instant `unlockedAt + duration` is already expired. */
const val HIDDEN_REVEAL_DURATION_MS = 5L * 60L * 1000L

/** Other locks stay unlocked until the process dies. */
const val PROCESS_UNLOCK_DURATION_MS = Long.MAX_VALUE

fun locksOff(): Map<LockKind, LockConfig> =
    LockKind.entries.associateWith { LockConfig() }

fun Map<LockKind, LockConfig>.lockOf(kind: LockKind): LockConfig = this[kind] ?: LockConfig()

val LockConfig.isEngaged: Boolean
    get() = method != LockMethod.Off

fun isValidPin(pin: String): Boolean =
    pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

fun isValidPattern(pattern: List<Int>): Boolean {
    if (pattern.size < MIN_PATTERN_LENGTH) return false
    if (pattern.size != pattern.distinct().size) return false
    return pattern.all { it in 0 until PATTERN_DOT_COUNT }
}

/**
 * Drops extra secrets so a saved config matches its method.
 * Biometric without a backup PIN or pattern is rejected.
 */
fun LockConfig.canonical(): LockConfig? {
    return when (method) {
        LockMethod.Off -> LockConfig()
        LockMethod.Pin -> {
            val value = pin
            if (value == null || !isValidPin(value)) {
                null
            } else {
                LockConfig(method = LockMethod.Pin, pin = value)
            }
        }
        LockMethod.Pattern -> {
            val value = pattern
            if (value == null || !isValidPattern(value)) {
                null
            } else {
                LockConfig(method = LockMethod.Pattern, pattern = value)
            }
        }
        LockMethod.Biometric -> when (biometricBackup) {
            BackupMethod.Pin -> {
                val value = pin
                if (value == null || !isValidPin(value)) {
                    null
                } else {
                    LockConfig(
                        method = LockMethod.Biometric,
                        pin = value,
                        biometricBackup = BackupMethod.Pin,
                    )
                }
            }
            BackupMethod.Pattern -> {
                val value = pattern
                if (value == null || !isValidPattern(value)) {
                    null
                } else {
                    LockConfig(
                        method = LockMethod.Biometric,
                        pattern = value,
                        biometricBackup = BackupMethod.Pattern,
                    )
                }
            }
            null -> null
        }
    }
}

fun LockConfig.acceptsPin(pin: String): Boolean = when (method) {
    LockMethod.Pin -> this.pin == pin
    LockMethod.Biometric -> biometricBackup == BackupMethod.Pin && this.pin == pin
    else -> false
}

fun LockConfig.acceptsPattern(pattern: List<Int>): Boolean = when (method) {
    LockMethod.Pattern -> this.pattern == pattern
    LockMethod.Biometric -> biometricBackup == BackupMethod.Pattern && this.pattern == pattern
    else -> false
}

fun unlockDurationMs(kind: LockKind): Long = when (kind) {
    LockKind.Hidden -> HIDDEN_REVEAL_DURATION_MS
    LockKind.App,
    LockKind.ExcludedVisible,
    LockKind.Delete,
    LockKind.Favorites,
    LockKind.PhotoConfigs,
    -> PROCESS_UNLOCK_DURATION_MS
}

/**
 * True while `now` is inside `[unlockedAt, unlockedAt + durationMs)`.
 * The expiry moment itself is not valid.
 */
fun isUnlockValid(now: Long, unlockedAt: Long, durationMs: Long): Boolean {
    if (durationMs <= 0L) return false
    if (now < unlockedAt) return false
    val elapsed = now - unlockedAt
    if (elapsed < 0L) return false
    return elapsed < durationMs
}

/** A lock that is Off never blocks, even if a previous session still says unlocked. */
fun accessBlocked(config: LockConfig, unlocked: Boolean): Boolean = config.isEngaged && !unlocked

/**
 * Hidden items stay hidden unless that lock is engaged and the session is still inside
 * the 5-minute window. Off matches the phase 7 filter exactly.
 */
fun shouldRevealHidden(config: LockConfig, unlocked: Boolean): Boolean =
    config.isEngaged && unlocked

/** Display-only. Does not remove anything from the snapshot. */
fun displayHiddenPaths(hiddenPaths: Set<String>, revealHidden: Boolean): Set<String> =
    if (revealHidden) emptySet() else hiddenPaths

fun isDeleteChange(change: MediaChange): Boolean = when (change) {
    is MediaChange.DeleteToRecycle,
    is MediaChange.DeletePermanently,
    is MediaChange.DeleteEmptyFolders,
    is MediaChange.DeleteFoldersToRecycle,
    -> true
    else -> false
}

fun isExclusionChange(change: MediaChange): Boolean =
    change is MediaChange.Exclude || change is MediaChange.Unexclude

/** Lock that must be unlocked before [change] runs, or null when it can run now. */
fun changeBlocked(
    change: MediaChange,
    locks: Map<LockKind, LockConfig>,
    unlocked: (LockKind) -> Boolean,
): LockKind? {
    if (isDeleteChange(change) && accessBlocked(locks.lockOf(LockKind.Delete), unlocked(LockKind.Delete))) {
        return LockKind.Delete
    }
    if (change is MediaChange.Unhide &&
        accessBlocked(locks.lockOf(LockKind.Hidden), unlocked(LockKind.Hidden))
    ) {
        return LockKind.Hidden
    }
    if (isExclusionChange(change) &&
        accessBlocked(locks.lockOf(LockKind.ExcludedVisible), unlocked(LockKind.ExcludedVisible))
    ) {
        return LockKind.ExcludedVisible
    }
    return null
}
