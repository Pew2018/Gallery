package org.fossify.gallery.helpers

/**
 * Decides when the album grid may publish a new card list during a scan.
 *
 * The grid used to re-publish every 8 changed cards, which produced up to seven adapter
 * commits per scan and therefore seven rounds of card rebinds. Once the grid already shows
 * albums there is nothing to gain from publishing mid-scan: counts and covers are corrected
 * once at the final commit. Only a very long scan gets a safety refresh, and an empty grid
 * (first run) still fills progressively so the user is not staring at a blank page.
 */
internal class DirectoryBatchPublisher(
    private val minChangedCardsForEmptyGrid: Int = 8,
    private val safetyIntervalMs: Long = 5_000L,
) {
    private var lastPublishedAtMs = 0L

    fun shouldPublish(
        nowMs: Long,
        changedCards: Int,
        hasVisibleAlbums: Boolean,
        isFinal: Boolean = false,
    ): Boolean {
        if (isFinal) {
            lastPublishedAtMs = nowMs
            return changedCards > 0
        }
        if (changedCards <= 0) return false
        if (!hasVisibleAlbums) {
            // First run: fill the grid while it is still empty.
            if (changedCards >= minChangedCardsForEmptyGrid) {
                lastPublishedAtMs = nowMs
                return true
            }
            return false
        }
        if (lastPublishedAtMs == 0L) {
            lastPublishedAtMs = nowMs
            return false
        }
        if (nowMs - lastPublishedAtMs >= safetyIntervalMs) {
            lastPublishedAtMs = nowMs
            return true
        }
        return false
    }

    /** Called when the catalog was published outside of a scan (refresh, sort, filter). */
    fun onPublished(nowMs: Long) {
        lastPublishedAtMs = nowMs
    }
}
