package org.fossify.gallery.helpers

import org.fossify.commons.helpers.FAVORITES
import org.fossify.gallery.models.Directory
import org.junit.Assert.*
import org.junit.Test

class GalleryRefreshRecoveryTest {
    @Test fun failedAndTimedOutScansDoNotConsumeOrRestartChanges() {
        val gate = MediaChangeRetryGate()
        gate.scanStarted()
        gate.mediaChangedDuringScan()
        assertFalse(gate.scanFinished(success = false))
        assertTrue(gate.hasPending())
        gate.scanStarted() // a new attempt can reconcile the prior change
        assertTrue(gate.hasPending())
        assertFalse(gate.scanFinished(success = false)) // second failure retains it
        assertTrue(gate.hasPending())
        gate.scanStarted()
        assertFalse("A successful retry covers earlier changes", gate.scanFinished(success = true))
        assertFalse(gate.hasPending())
        gate.scanStarted()
        gate.mediaChangedDuringScan()
        assertTrue("A change during a successful scan warrants one catch-up", gate.scanFinished(success = true))
        assertFalse(gate.scanFinished(success = true))
    }

    @Test fun metadataChangesCoalesceAndLateResultsCannotApply() {
        val gate = DirectoryMetadataRebindGate()
        gate.enqueue(listOf("/a", "/a", "/b"))
        val first = gate.begin()!!
        assertEquals(setOf("/a", "/b"), first.paths)
        assertNull(gate.begin())
        gate.enqueue(listOf("/c"))
        assertTrue(gate.finish(first.id, applied = true))
        val second = gate.begin()!!
        assertEquals(setOf("/c"), second.paths)
        assertFalse(gate.finish(first.id, applied = true))
        gate.cancel()
        assertFalse(gate.isCurrent(second.id))
        assertFalse(gate.isLatest(second.id))
        assertEquals(setOf("/c"), gate.begin()!!.paths)
    }

    @Test fun metadataFailureAndTimeoutRetainPathsWithoutImmediateRetry() {
        val gate = DirectoryMetadataRebindGate()
        gate.enqueue(listOf("/hidden", "/normal"))
        val first = gate.begin()!!
        assertTrue(gate.finish(first.id, applied = false))
        assertTrue(gate.hasPending())
        val second = gate.begin()!!
        assertEquals(first.paths, second.paths)
        gate.cancel()
        assertFalse(gate.finish(second.id, applied = true))
    }

    private fun album(path: String, cover: String = "", count: Int = 5) =
        Directory().apply { this.path = path; name = "album"; tmb = cover; mediaCnt = count }

    private fun reconcile(cached: List<Directory>, fav: Long? = 1, deleted: Long? = 1,
                          showBin: Boolean = true, locked: Boolean = false,
                          favoritesMedia: Int = VirtualAlbumCounts.UNKNOWN,
                          recycleBinMedia: Int = VirtualAlbumCounts.UNKNOWN) =
        RootVirtualAlbumPolicy.reconcile(
            cached, fav, deleted, showBin, locked, false, "Favorites", "Recycle", LOCATION_INTERNAL,
            favoritesMedia, recycleBinMedia
        )

    @Test fun disabledRecycleBinIsNeverReaddedFromPreviousRows() {
        val output = reconcile(listOf(album("/a"), album(RECYCLE_BIN)), showBin = false)
        assertFalse(output.any { it.path == RECYCLE_BIN })
        assertTrue(output.any { it.path == FAVORITES })
    }

    @Test fun deletedFavoritesDisappearEvenIfCachedRowStillExists() {
        assertFalse(reconcile(listOf(album(FAVORITES, "/old.jpg")), fav = 0)
            .any { it.path == FAVORITES })
    }

    @Test fun protectedFavoriteCannotLeakOldThumbnailOrCount() {
        val entry = reconcile(listOf(album(FAVORITES, "/private.jpg", 17)), locked = true)
            .single { it.path == FAVORITES }
        assertEquals("", entry.tmb)
        assertEquals(0, entry.mediaCnt)
    }

    @Test fun hiddenFavoriteCoverIsNotReusedWhileHiddenMediaIsDisabled() {
        val entry = reconcile(listOf(album(FAVORITES, "/abc/.secret.jpg")))
            .single { it.path == FAVORITES }
        assertEquals("", entry.tmb)
    }

    @Test fun storedZeroIsRepairedFromTheAlbumTableCount() {
        // The album has media but the row still says 0, what an unreadable snapshot persisted.
        val output = reconcile(
            listOf(album(FAVORITES, "/cover.jpg", 0), album(RECYCLE_BIN, "/gone.jpg", 0)),
            favoritesMedia = 247, recycleBinMedia = 12
        )
        assertEquals(247, output.single { it.path == FAVORITES }.mediaCnt)
        assertEquals(247, output.single { it.path == FAVORITES }.subfoldersMediaCount)
        assertEquals(12, output.single { it.path == RECYCLE_BIN }.mediaCnt)
        assertEquals(12, output.single { it.path == RECYCLE_BIN }.subfoldersMediaCount)
    }

    @Test fun verifiedCountIsNotReplacedByTheTableCount() {
        val output = reconcile(listOf(album(FAVORITES, "/cover.jpg", 9)), favoritesMedia = 388)
        assertEquals("A completed scan outranks the relationship count", 9,
            output.single { it.path == FAVORITES }.mediaCnt)
    }

    @Test fun protectedAlbumNeverReceivesATableCount() {
        val entry = reconcile(listOf(album(FAVORITES, "/private.jpg", 0)), locked = true,
            favoritesMedia = 388)
            .single { it.path == FAVORITES }
        assertEquals(0, entry.mediaCnt)
        assertEquals(0, entry.subfoldersMediaCount)
    }

    @Test fun emptyAlbumStaysAtZeroWithoutACounter() {
        val entry = reconcile(listOf(album(FAVORITES, "", 0)), fav = 1, favoritesMedia = 0)
            .single { it.path == FAVORITES }
        assertEquals(0, entry.mediaCnt)
    }
}
