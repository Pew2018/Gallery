package org.fossify.gallery.next.index

import org.fossify.gallery.next.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.MediaChangeResult
import org.fossify.gallery.next.media.ExternalMediaNotice

interface MediaRepository {
    val snapshot: StateFlow<IndexSnapshot>
    val isScanning: StateFlow<Boolean>
    suspend fun hydrate(currentAccess: AccessSnapshot)
    /** Starts a scan. A pass already in flight is kept; one follow-up pass is armed after it. */
    fun refresh()
    /**
     * A MediaStore change notification arrived. While a scan pass is in flight the pass itself
     * reads MediaStore after the change, so no follow-up is armed up front; a pass that still
     * misses a notified row arms one follow-up after it publishes. Otherwise scans like [refresh].
     */
    fun refreshFromContentChange()
    fun cancel()
    /**
     * Overlays MediaStore rows from [notice] onto the visible snapshot.
     * Does not bump the scan generation, cancel a running scan, or write the cache.
     */
    fun noteExternalChange(notice: ExternalMediaNotice)
    /**
     * Cold-start catch-up: overlays MediaStore rows added since the visible snapshot's scan
     * time. Runs after [hydrate] so new media shows without waiting for a notification or for
     * the full scan to finish. Same memory-only rules as [noteExternalChange].
     */
    suspend fun catchUpNewMedia()
    /** Single write entry for file ops. Patches the current complete snapshot; does not full-scan. */
    suspend fun applyChange(change: MediaChange): MediaChangeResult
}

/** Placeholder used until a real scanner lands in later 2.x steps. */
class EmptyMediaRepository(
    accessLevel: AccessLevel = AccessLevel.None,
    scannedAt: Long = 0L,
) : MediaRepository {
    private val state = MutableStateFlow(
        IndexSnapshot(
            generation = 0L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = accessLevel,
            complete = true,
            scannedAt = scannedAt,
        ),
    )
    private val scanning = MutableStateFlow(false)

    override val snapshot: StateFlow<IndexSnapshot> = state.asStateFlow()
    override val isScanning: StateFlow<Boolean> = scanning.asStateFlow()

    override suspend fun hydrate(currentAccess: AccessSnapshot) = Unit

    override fun refresh() = Unit

    override fun refreshFromContentChange() = Unit

    override fun cancel() = Unit

    override fun noteExternalChange(notice: ExternalMediaNotice) = Unit

    override suspend fun catchUpNewMedia() = Unit

    override suspend fun applyChange(change: MediaChange): MediaChangeResult {
        return MediaChangeResult(ok = false, messageRes = R.string.error_not_ready)
    }
}
