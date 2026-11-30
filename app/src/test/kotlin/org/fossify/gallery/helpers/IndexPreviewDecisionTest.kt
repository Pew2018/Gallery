package org.fossify.gallery.helpers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexPreviewDecisionTest {
    @Test
    fun aCachedFirstFrameSuppressesTheUnsortedIndexSlice() {
        assertFalse(IndexPreviewDecision.shouldPublishEarlySlice(hasCachePreviewRows = true))
    }

    @Test
    fun aColdOpenStillGetsAnEarlySlice() {
        assertTrue(IndexPreviewDecision.shouldPublishEarlySlice(hasCachePreviewRows = false))
    }
}
