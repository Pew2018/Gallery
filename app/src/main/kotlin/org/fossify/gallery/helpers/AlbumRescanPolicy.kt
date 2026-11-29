package org.fossify.gallery.helpers

/**
 * Decides whether returning to the album grid must start a new catalog scan.
 *
 * The grid used to rescan every directory on every `onResume`, which meant that opening a
 * folder and coming back re-read the whole library and re-published all 49 cards - the
 * covers were then rebound while the user had done nothing. A resume only needs a scan when
 * the process has never loaded the grid, when file content actually changed, or when the
 * catalog is older than [RESUME_MIN_INTERVAL_MS].
 *
 * Pure function so the policy stays testable without an Activity.
 */
internal object AlbumRescanPolicy {
    /** Upper bound on how stale the album grid may get without an external content signal. */
    const val RESUME_MIN_INTERVAL_MS = 30_000L

    enum class Trigger { FIRST_LOAD, CONTENT_REVISION, INTERVAL, MANUAL, EXTERNAL, NONE }

    fun decide(
        isFirstLoad: Boolean,
        hasVisibleAlbums: Boolean,
        lastScanAtMs: Long,
        nowMs: Long,
        revisionAtLastScan: Long,
        revisionNow: Long,
        isManual: Boolean,
        isExternalIntent: Boolean,
    ): Trigger = when {
        isManual -> Trigger.MANUAL
        // Pickers and third-party intents must always observe the current library.
        isExternalIntent -> Trigger.EXTERNAL
        isFirstLoad || !hasVisibleAlbums -> Trigger.FIRST_LOAD
        lastScanAtMs <= 0L || revisionAtLastScan < 0L -> Trigger.FIRST_LOAD
        revisionNow != revisionAtLastScan -> Trigger.CONTENT_REVISION
        nowMs - lastScanAtMs >= RESUME_MIN_INTERVAL_MS -> Trigger.INTERVAL
        else -> Trigger.NONE
    }

    fun shouldScan(trigger: Trigger): Boolean = trigger != Trigger.NONE
}
