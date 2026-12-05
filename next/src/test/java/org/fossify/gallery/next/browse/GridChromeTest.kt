package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridChromeTest {

    @Test
    fun pinchOutReducesColumnsAndPinchInIncreasesThem() {
        assertEquals(2, columnsForPinch(startColumns = 4, zoom = 2f))
        assertEquals(6, columnsForPinch(startColumns = 3, zoom = 0.4f))
        assertEquals(4, columnsForPinch(startColumns = 4, zoom = 1f))
        assertEquals(3, columnsForPinch(startColumns = 4, zoom = 1.4f))
        assertEquals(2, columnsForPinch(startColumns = 2, zoom = 3f))
        assertEquals(4, columnsForPinch(startColumns = 4, zoom = Float.NaN))
    }

    @Test
    fun firstVisibleSlotWalksBackToGroupKey() {
        val slots = lazySlots(
            groups = listOf(
                GroupSpan(key = "2024-11-25", count = 2),
                GroupSpan(key = "2024-11-26", count = 1),
            ),
            showHeaders = true,
        )
        assertEquals(5, slots.size)
        assertEquals("2024-11-25", dateKeyForFirstVisible(slots, firstVisibleIndex = 2))
        assertEquals("2024-11-26", dateKeyForFirstVisible(slots, firstVisibleIndex = 3))
        assertNull(dateKeyForFirstVisible(emptyList(), 0))
    }

    @Test
    fun scrubMapsFractionToGroupAndLazyIndex() {
        val groups = listOf(
            GroupSpan(key = "2024-01", count = 3),
            GroupSpan(key = "2024-02", count = 2),
            GroupSpan(key = "2024-03", count = 1),
        )
        assertEquals(0, groupIndexForScrub(0f, groups.size))
        assertEquals(2, groupIndexForScrub(1f, groups.size))
        assertEquals(1, groupIndexForScrub(0.5f, groups.size))
        assertEquals(0, lazyIndexForGroup(groups, groupIndex = 0, showHeaders = true))
        assertEquals(4, lazyIndexForGroup(groups, groupIndex = 1, showHeaders = true))
        assertEquals(3, lazyIndexForGroup(groups, groupIndex = 1, showHeaders = false))
    }

    @Test
    fun dateModesAreOnlyDayAndMonth() {
        assertEquals(true, isDateGroupMode(ContentGroupMode.ModifiedDay))
        assertEquals(true, isDateGroupMode(ContentGroupMode.TakenMonth))
        assertEquals(false, isDateGroupMode(ContentGroupMode.None))
        assertEquals(false, isDateGroupMode(ContentGroupMode.Folder))
    }
}
