package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.HomeNavSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavSlotLabelsTest {

    @Test
    fun selectedSlotAlwaysShowsItsLabel() {
        assertTrue(showNavSlotLabel(selected = true, availableWidthDp = 200f, fontScale = 2f))
        assertTrue(showNavSlotLabel(selected = true, availableWidthDp = 360f, fontScale = 1f))
        assertTrue(
            showNavSlotLabel(
                selected = true,
                availableWidthDp = Float.NaN,
                fontScale = Float.NaN,
            ),
        )
        assertTrue(
            showNavSlotLabel(
                selected = true,
                availableWidthDp = Float.POSITIVE_INFINITY,
                fontScale = 1.3f,
            ),
        )
    }

    @Test
    fun unselectedSlotShowsLabelWhenThePaneIsWideAndTheFontIsNotLarge() {
        assertTrue(showNavSlotLabel(selected = false, availableWidthDp = 360f, fontScale = 1f))
        assertTrue(showNavSlotLabel(selected = false, availableWidthDp = 800f, fontScale = 1.29f))
        assertTrue(
            showNavSlotLabel(
                selected = false,
                availableWidthDp = Float.POSITIVE_INFINITY,
                fontScale = 1f,
            ),
        )
    }

    @Test
    fun unselectedSlotDropsLabelOnANarrowPaneOrALargeFont() {
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 359.9f, fontScale = 1f))
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 0f, fontScale = 1f))
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = -20f, fontScale = 1f))
        assertFalse(
            showNavSlotLabel(
                selected = false,
                availableWidthDp = Float.NEGATIVE_INFINITY,
                fontScale = 1f,
            ),
        )
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 800f, fontScale = 1.3f))
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 800f, fontScale = 1.5f))
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 320f, fontScale = 2f))
        assertFalse(
            showNavSlotLabel(
                selected = false,
                availableWidthDp = Float.POSITIVE_INFINITY,
                fontScale = 1.3f,
            ),
        )
    }

    @Test
    fun nonFiniteWidthOrFontHidesUnselectedLabels() {
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = Float.NaN, fontScale = 1f))
        assertFalse(
            showNavSlotLabel(
                selected = false,
                availableWidthDp = 400f,
                fontScale = Float.NaN,
            ),
        )
        assertFalse(
            showNavSlotLabel(
                selected = false,
                availableWidthDp = 400f,
                fontScale = Float.POSITIVE_INFINITY,
            ),
        )
    }

    @Test
    fun fluentTabsAlwaysCarryALabelForEverySlot() {
        // Docked Fluent TabBar always shows text, so every slot keeps a non-empty label
        // regardless of pane width or font scale, with search last.
        val slots = listOf(HomeNavSlot.Albums, HomeNavSlot.All, HomeNavSlot.Favorites, HomeNavSlot.Photos)
        val labels = listOf("Albums", "All", "Favorites", "Photos")
        val tabs = fluentNavTabs(slots, labels, "Search", HomeNavSlot.Favorites, searchSelected = false)
        assertEquals(labels + "Search", tabs.map { it.title })
        assertTrue(tabs.all { it.title.isNotBlank() })
        assertEquals(2, fluentBottomBarSelectedIndex(tabs))
        // The M3E label-hiding rule stays specific to the M3E docked bar.
        assertTrue(showNavSlotLabel(selected = true, availableWidthDp = 200f, fontScale = 2f))
        assertFalse(showNavSlotLabel(selected = false, availableWidthDp = 359.9f, fontScale = 1f))
    }
}
