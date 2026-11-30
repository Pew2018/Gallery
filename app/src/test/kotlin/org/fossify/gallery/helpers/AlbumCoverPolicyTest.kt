package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumCoverPolicyTest {
    private fun resolve(
        computed: String = "/folder/new.jpg",
        previous: String = "/folder/old.jpg",
        scanComplete: Boolean = false,
        custom: Boolean = false,
    ) = AlbumCoverPolicy.resolve(computed, previous, scanComplete, custom)

    @Test
    fun runningScanKeepsTheCoverThatIsAlreadyOnScreen() {
        assertEquals("/folder/old.jpg", resolve())
        assertTrue(AlbumCoverPolicy.defersUpdate("/folder/new.jpg", resolve()))
    }

    @Test
    fun theFinalCommitAppliesTheNewCoverOnce() {
        assertEquals("/folder/new.jpg", resolve(scanComplete = true))
        assertFalse(AlbumCoverPolicy.defersUpdate("/folder/new.jpg", resolve(scanComplete = true)))
    }

    @Test
    fun aCustomCoverIsNeverDeferred() {
        assertEquals("/folder/new.jpg", resolve(custom = true))
    }

    @Test
    fun anEmptiedAlbumLosesItsCoverImmediately() {
        assertEquals("", resolve(computed = ""))
    }

    @Test
    fun aCardWithoutAnyCoverFillsOnTheFirstScanPass() {
        assertEquals("/folder/new.jpg", resolve(previous = ""))
    }
}
