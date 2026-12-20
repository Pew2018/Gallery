package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryBottomBarTest {

    @Test
    fun toolbarWidthMatchesThe56DpIndicator() {
        // 56dp slot + 8dp padding each side. 48dp intrinsics would be 16dp short per item.
        assertEquals(128f, galleryNavToolbarWidth(2).value, 0.01f)
        assertEquals(184f, galleryNavToolbarWidth(3).value, 0.01f)
        assertEquals(240f, galleryNavToolbarWidth(4).value, 0.01f)
        assertEquals(56f, NavSlotWidth.value, 0.01f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun toolbarWidthRejectsANegativeCount() {
        galleryNavToolbarWidth(-1)
    }

    @Test
    fun onlyM3EWithFloatingEnabledOverlaysContent() {
        assertEquals(
            BottomBarPlacement.Overlay,
            galleryBottomBarPlacement(ThemeStyle.Material3Expressive, floatingBottomBar = true),
        )
        assertEquals(
            BottomBarPlacement.InFlow,
            galleryBottomBarPlacement(ThemeStyle.Material3Expressive, floatingBottomBar = false),
        )
        // M2 always pins its bottom navigation, whatever the persisted flag says.
        assertEquals(
            BottomBarPlacement.InFlow,
            galleryBottomBarPlacement(ThemeStyle.Material2, floatingBottomBar = true),
        )
        assertEquals(
            BottomBarPlacement.InFlow,
            galleryBottomBarPlacement(ThemeStyle.Material2, floatingBottomBar = false),
        )
    }

    @Test
    fun fluentFollowsTheFloatingBarSwitchInBothDirections() {
        // Fluent offers both forms: floating capsule when the switch is on, docked TabBar when off.
        assertEquals(
            BottomBarPlacement.Overlay,
            galleryBottomBarPlacement(ThemeStyle.Fluent, floatingBottomBar = true),
        )
        assertEquals(
            BottomBarPlacement.InFlow,
            galleryBottomBarPlacement(ThemeStyle.Fluent, floatingBottomBar = false),
        )
    }

    @Test
    fun fluentTabModelListsEverySlotThenSearch() {
        val slots = listOf(HomeNavSlot.Albums, HomeNavSlot.All, HomeNavSlot.Photos)
        val labels = listOf("Albums", "All", "Photos")
        val tabs = fluentNavTabs(
            slots = slots,
            labels = labels,
            searchLabel = "Search",
            selected = HomeNavSlot.All,
            searchSelected = false,
        )
        assertEquals(4, tabs.size)
        assertEquals(labels + "Search", tabs.map { it.title })
        assertEquals(listOf(false, true, false, false), tabs.map { it.selected })
        assertEquals(1, fluentBottomBarSelectedIndex(tabs))
        assertTrue(tabs.last().isSearch)
        assertTrue(tabs.dropLast(1).none { it.isSearch })

        val searchTabs = fluentNavTabs(slots, labels, "Search", null, searchSelected = true)
        assertEquals(3, fluentBottomBarSelectedIndex(searchTabs))
        assertEquals(-1, fluentBottomBarSelectedIndex(fluentNavTabs(slots, labels, "Search", null, false)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun fluentTabModelRejectsMismatchedLabels() {
        fluentNavTabs(
            slots = listOf(HomeNavSlot.Albums, HomeNavSlot.All),
            labels = listOf("Albums"),
            searchLabel = "Search",
            selected = null,
            searchSelected = false,
        )
    }
}
