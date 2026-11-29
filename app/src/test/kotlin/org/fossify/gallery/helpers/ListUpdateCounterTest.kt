package org.fossify.gallery.helpers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure counting behaviour of [ListUpdateCounter]; forwarding is exercised by the adapter tests. */
class ListUpdateCounterTest {
    @Test
    fun emptyDiffReportsNothing() {
        val counter = ListUpdateCounter()
        assertTrue(counter.isEmpty)
        assertEquals(0, counter.affectedSpan)
        assertEquals(-1, counter.firstAffectedPosition)
    }

    @Test
    fun countsEveryOperationType() {
        val counter = ListUpdateCounter()
        counter.onInserted(4, 3)
        counter.onRemoved(10, 2)
        counter.onMoved(1, 7)
        counter.onChanged(20, 5, null)

        assertEquals(3, counter.inserted)
        assertEquals(2, counter.removed)
        assertEquals(1, counter.moved)
        assertEquals(5, counter.changed)
        assertFalse(counter.isEmpty)
        assertEquals(1, counter.firstAffectedPosition)
        assertEquals(24, counter.lastAffectedPosition)
    }

    @Test
    fun zeroLengthRangesAreIgnored() {
        val counter = ListUpdateCounter()
        counter.onInserted(2, 0)
        counter.onRemoved(2, -1)
        counter.onChanged(2, 0, null)
        assertTrue(counter.isEmpty)
        assertEquals(-1, counter.firstAffectedPosition)
    }

    @Test
    fun spanCoversTheWholeInsertedRange() {
        val counter = ListUpdateCounter()
        counter.onInserted(100, 50)
        assertEquals(100, counter.firstAffectedPosition)
        assertEquals(149, counter.lastAffectedPosition)
        assertEquals(50, counter.affectedSpan)
    }
}
