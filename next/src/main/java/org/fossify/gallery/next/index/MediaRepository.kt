package org.fossify.gallery.next.index

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.fossify.gallery.next.access.AccessLevel

interface MediaRepository {
    val snapshot: StateFlow<IndexSnapshot>
    val isScanning: StateFlow<Boolean>
    fun refresh()
    fun cancel()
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

    override fun refresh() = Unit

    override fun cancel() = Unit
}
