package org.fossify.gallery.helpers

/**
 * Keeps an album card's cover stable while a catalog scan is still running.
 *
 * `createDirectoryFromMedia` derives a default cover from the media it was given. During a
 * progressive scan the grid is re-published several times, and a card whose folder had not
 * been re-read yet still shows the cached cover - so the visible cover could swap on its own
 * while the user was just looking at the grid.
 *
 * Rule: a default cover only moves at the scan's final commit. An empty computed cover is
 * always taken immediately, so an album that really became empty never keeps a ghost cover.
 */
internal object AlbumCoverPolicy {
    fun resolve(
        computedCover: String,
        previousCover: String,
        scanComplete: Boolean,
        hasCustomCover: Boolean,
    ): String = when {
        // A user-picked cover is authoritative at any stage.
        hasCustomCover -> computedCover
        // Emptied albums must not keep showing a removed picture.
        computedCover.isEmpty() -> computedCover
        scanComplete -> computedCover
        previousCover.isEmpty() -> computedCover
        else -> previousCover
    }

    /** True when the resolved cover differs from what the scan computed and must be applied later. */
    fun defersUpdate(computedCover: String, resolvedCover: String): Boolean =
        resolvedCover != computedCover
}
