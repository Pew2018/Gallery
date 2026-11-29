package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumRescanPolicyTest {
    private fun decide(
        isFirstLoad: Boolean = false,
        hasVisibleAlbums: Boolean = true,
        lastScanAtMs: Long = 1_000L,
        nowMs: Long = 5_000L,
        revisionAtLastScan: Long = 3L,
        revisionNow: Long = 3L,
        isManual: Boolean = false,
        isExternalIntent: Boolean = false,
    ) = AlbumRescanPolicy.decide(
        isFirstLoad, hasVisibleAlbums, lastScanAtMs, nowMs,
        revisionAtLastScan, revisionNow, isManual, isExternalIntent
    )

    @Test
    fun freshGridWithUnchangedContentDoesNotScan() {
        assertEquals(AlbumRescanPolicy.Trigger.NONE, decide())
        assertFalse(AlbumRescanPolicy.shouldScan(AlbumRescanPolicy.Trigger.NONE))
    }

    @Test
    fun firstLoadAlwaysScans() {
        assertEquals(AlbumRescanPolicy.Trigger.FIRST_LOAD, decide(isFirstLoad = true))
        assertEquals(AlbumRescanPolicy.Trigger.FIRST_LOAD, decide(hasVisibleAlbums = false))
    }

    @Test
    fun contentRevisionForcesAScan() {
        assertEquals(AlbumRescanPolicy.Trigger.CONTENT_REVISION, decide(revisionNow = 4L))
    }

    @Test
    fun staleCatalogRescansAfterTheInterval() {
        assertEquals(AlbumRescanPolicy.Trigger.INTERVAL, decide(
            lastScanAtMs = 0L + 1_000L,
            nowMs = 1_000L + AlbumRescanPolicy.RESUME_MIN_INTERVAL_MS,
            revisionAtLastScan = 3L,
            revisionNow = 3L,
        ))
        assertEquals(AlbumRescanPolicy.Trigger.NONE, decide(
            lastScanAtMs = 1_000L,
            nowMs = 1_000L + AlbumRescanPolicy.RESUME_MIN_INTERVAL_MS - 1,
        ))
    }

    @Test
    fun manualRefreshAndExternalIntentsBypassTheGate() {
        assertEquals(AlbumRescanPolicy.Trigger.MANUAL, decide(isManual = true))
        assertEquals(AlbumRescanPolicy.Trigger.EXTERNAL, decide(isExternalIntent = true))
        assertTrue(AlbumRescanPolicy.shouldScan(AlbumRescanPolicy.Trigger.MANUAL))
    }

    @Test
    fun unknownScanBookkeepingFallsBackToScanning() {
        assertEquals(AlbumRescanPolicy.Trigger.FIRST_LOAD, decide(lastScanAtMs = 0L))
        assertEquals(AlbumRescanPolicy.Trigger.FIRST_LOAD, decide(revisionAtLastScan = -1L))
    }
}
