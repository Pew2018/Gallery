package org.fossify.gallery.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MediumSignatureTest {
    private fun medium(
        path: String = "/album/IMG_1.jpg",
        modified: Long = 1_700_000_000_000L,
        size: Long = 2_048L,
    ) = Medium().apply {
        name = path.substringAfterLast('/')
        this.path = path
        this.modified = modified
        this.size = size
    }

    @Test
    fun subSecondPrecisionDoesNotChangeTheSignature() {
        val indexed = medium(modified = 1_700_000_000_000L) // MediaStore: DATE_MODIFIED * 1000
        val physical = medium(modified = 1_700_000_000_321L) // File.lastModified()
        assertEquals(indexed.getSignature(), physical.getSignature())
    }

    @Test
    fun realContentChangesStillChangeTheSignature() {
        val base = medium()
        assertNotEquals(base.getSignature(), medium(size = 4_096L).getSignature())
        assertNotEquals(base.getSignature(), medium(modified = 1_700_000_001_000L).getSignature())
        assertNotEquals(base.getSignature(), medium(path = "/album/IMG_2.jpg").getSignature())
    }

    @Test
    fun zeroModifiedFallsBackToTheFileTimestamp() {
        val missing = medium(modified = 0L)
        val alsoMissing = medium(modified = 0L, size = 2_048L)
        assertEquals(missing.getSignature(), alsoMissing.getSignature())
    }
}
