package org.fossify.gallery.next.index

import org.fossify.gallery.next.access.AccessLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexSnapshotReadyTest {

    @Test
    fun coldStartPlaceholderIsNotPublished() {
        val placeholder = IndexSnapshot(
            generation = 0L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 0L,
        )
        assertFalse(placeholder.isPublished())
    }

    @Test
    fun hydrateOrScanSnapshotIsPublished() {
        val fromCache = IndexSnapshot(
            generation = 3L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 10L,
        )
        assertTrue(fromCache.isPublished())

        val scannedEmpty = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 1L,
        )
        assertTrue(scannedEmpty.isPublished())
    }
}
