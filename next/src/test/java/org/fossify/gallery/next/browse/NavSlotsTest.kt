package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Test

class NavSlotsTest {

    @Test
    fun emptyOrTooSmallFallsBackToDefault() {
        assertEquals(DEFAULT_NAV_SLOTS, sanitizeNavSlots(emptyList()))
        assertEquals(DEFAULT_NAV_SLOTS, sanitizeNavSlots(listOf("Albums")))
        assertEquals(DEFAULT_NAV_SLOTS, sanitizeNavSlots(listOf("")))
        assertEquals(DEFAULT_NAV_SLOTS, sanitizeNavSlots(listOf("Nope")))
    }

    @Test
    fun dropsUnknownAndDuplicatesAndCapsAtFour() {
        assertEquals(
            listOf(HomeNavSlot.Photos, HomeNavSlot.Albums),
            sanitizeNavSlots(listOf("Photos", "Photos", "Nope", "Albums")),
        )
        assertEquals(
            listOf(HomeNavSlot.All, HomeNavSlot.Favorites, HomeNavSlot.Photos, HomeNavSlot.Albums),
            sanitizeNavSlots(
                listOf("All", "Favorites", "Photos", "Albums", "All"),
            ),
        )
    }

    @Test
    fun toggleRespectsMinAndMax() {
        val two = listOf(HomeNavSlot.Albums, HomeNavSlot.All)
        assertEquals(two, toggleNavSlot(two, HomeNavSlot.Albums, enabled = false))
        assertEquals(
            listOf(HomeNavSlot.Albums, HomeNavSlot.All, HomeNavSlot.Favorites),
            toggleNavSlot(two, HomeNavSlot.Favorites, enabled = true),
        )
        assertEquals(
            DEFAULT_NAV_SLOTS,
            toggleNavSlot(DEFAULT_NAV_SLOTS, HomeNavSlot.Albums, enabled = true),
        )
        val added = toggleNavSlot(DEFAULT_NAV_SLOTS, HomeNavSlot.Photos, enabled = false)
        assertEquals(
            listOf(HomeNavSlot.Albums, HomeNavSlot.All, HomeNavSlot.Favorites),
            added,
        )
    }

    @Test
    fun moveReordersAndIgnoresEnds() {
        val start = listOf(HomeNavSlot.Albums, HomeNavSlot.All, HomeNavSlot.Photos)
        assertEquals(
            listOf(HomeNavSlot.All, HomeNavSlot.Albums, HomeNavSlot.Photos),
            moveNavSlot(start, index = 0, delta = 1),
        )
        assertEquals(start, moveNavSlot(start, index = 0, delta = -1))
        assertEquals(start, moveNavSlot(start, index = 3, delta = 1))
    }
}
