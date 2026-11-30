package org.fossify.gallery.helpers

import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReplacementBoundsTest {
    private fun medium(id: Int) = Medium().apply {
        name = "$id.jpg"
        path = "/album/$id.jpg"
        taken = id.toLong()
    }

    private fun list(vararg ids: Int): List<ThumbnailItem> = ids.map(::medium)

    private fun boundsOf(old: List<ThumbnailItem>, new: List<ThumbnailItem>) =
        MediaUpdatePolicy.replacementBounds(old, new)

    @Test
    fun identicalListsHaveNoChangedWindow() {
        val bounds = boundsOf(list(1, 2, 3), list(1, 2, 3))
        assertEquals(3, bounds.prefix)
        assertEquals(0, bounds.suffix)
        assertEquals(0, bounds.removedCount(3))
        assertEquals(0, bounds.insertedCount(3))
        assertFalse(bounds.isWholeList)
    }

    @Test
    fun aHeadInsertKeepsTheTailAsSuffix() {
        val bounds = boundsOf(list(3, 4, 5), list(1, 2, 3, 4, 5))
        assertEquals(0, bounds.prefix)
        assertEquals(3, bounds.suffix)
        assertEquals(0, bounds.removedCount(3))
        assertEquals(2, bounds.insertedCount(5))
        assertFalse(bounds.isWholeList)
    }

    @Test
    fun aTailAppendKeepsTheWholePrefix() {
        val bounds = boundsOf(list(1, 2), list(1, 2, 3, 4))
        assertEquals(2, bounds.prefix)
        assertEquals(0, bounds.suffix)
        assertEquals(2, bounds.insertedCount(4))
        assertEquals(0, bounds.removedCount(2))
    }

    @Test
    fun aMiddleRemovalOnlyTouchesItsWindow() {
        val bounds = boundsOf(list(1, 2, 3, 4, 5), list(1, 5))
        assertEquals(1, bounds.prefix)
        assertEquals(1, bounds.suffix)
        assertEquals(3, bounds.removedCount(5))
        assertEquals(0, bounds.insertedCount(2))
    }

    @Test
    fun aCompletelyDifferentListIsAWholeListReplacement() {
        val bounds = boundsOf(list(1, 2), list(3, 4))
        assertTrue(bounds.isWholeList)
    }

    @Test
    fun boundsAlwaysDescribeAValidWindow() {
        val random = Random(7)
        repeat(200) {
            val oldIds = (0 until random.nextInt(0, 40)).map { random.nextInt(0, 60) }.distinct()
            val newIds = (0 until random.nextInt(0, 40)).map { random.nextInt(0, 60) }.distinct()
            val old = oldIds.map(::medium)
            val new = newIds.map(::medium)
            val bounds = boundsOf(old, new)
            assertTrue(bounds.prefix in 0..minOf(old.size, new.size))
            assertTrue(bounds.suffix in 0..(minOf(old.size, new.size) - bounds.prefix))
            // Everything outside the window must be positionally identical.
            for (i in 0 until bounds.prefix) {
                assertEquals(old[i].path, new[i].path)
            }
            for (i in 1..bounds.suffix) {
                assertEquals(old[old.size - i].path, new[new.size - i].path)
            }
            assertTrue(bounds.removedCount(old.size) <= old.size)
            assertTrue(bounds.insertedCount(new.size) <= new.size)
        }
    }
}
