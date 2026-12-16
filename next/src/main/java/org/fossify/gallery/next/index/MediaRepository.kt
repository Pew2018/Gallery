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
    fun refresh()
    fun cancel()
    /**
     * Overlays MediaStore rows from [notice] onto the visible snapshot.
     * Does not bump the scan generation, cancel a running scan, or write the cache.
     */
    fun noteExternalChange(notice: ExternalMediaNotice)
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

    override fun cancel() = Unit

    override fun noteExternalChange(notice: ExternalMediaNotice) = Unit

    override suspend fun applyChange(change: MediaChange): MediaChangeResult {
        return MediaChangeResult(ok = false, messageRes = R.string.error_not_ready)
    }
}
