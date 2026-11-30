package org.fossify.gallery.helpers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectoryBatchPublisherTest {
    @Test
    fun emptyGridStillFillsProgressively() {
        val publisher = DirectoryBatchPublisher()
        assertFalse(publisher.shouldPublish(1_000L, 3, hasVisibleAlbums = false))
        assertTrue(publisher.shouldPublish(1_100L, 8, hasVisibleAlbums = false))
    }

    @Test
    fun aVisibleGridPublishesOnlyAtTheFinalCommit() {
        val publisher = DirectoryBatchPublisher()
        publisher.onPublished(1_000L)
        assertFalse(publisher.shouldPublish(1_100L, 8, hasVisibleAlbums = true))
        assertFalse(publisher.shouldPublish(1_400L, 40, hasVisibleAlbums = true))
        assertTrue(publisher.shouldPublish(2_000L, 41, hasVisibleAlbums = true, isFinal = true))
    }

    @Test
    fun aVeryLongScanGetsASafetyRefresh() {
        val publisher = DirectoryBatchPublisher()
        publisher.onPublished(1_000L)
        assertFalse(publisher.shouldPublish(5_000L, 10, hasVisibleAlbums = true))
        assertTrue(publisher.shouldPublish(6_000L, 12, hasVisibleAlbums = true))
        assertFalse(publisher.shouldPublish(6_100L, 13, hasVisibleAlbums = true))
    }

    @Test
    fun nothingChangedMeansNothingPublished() {
        val publisher = DirectoryBatchPublisher()
        assertFalse(publisher.shouldPublish(1_000L, 0, hasVisibleAlbums = false))
        assertFalse(publisher.shouldPublish(1_000L, 0, hasVisibleAlbums = true, isFinal = true))
    }

    @Test
    fun firstScanAfterLaunchDoesNotPublishBeforeTheGridExists() {
        val publisher = DirectoryBatchPublisher()
        // lastPublishedAt == 0 marks "never published": a visible grid still waits.
        assertFalse(publisher.shouldPublish(9_000L, 4, hasVisibleAlbums = true))
        assertTrue(publisher.shouldPublish(9_100L, 4, hasVisibleAlbums = true, isFinal = true))
    }
}
