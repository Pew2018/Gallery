package org.fossify.gallery.next.ui

import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.junit.Assert.assertEquals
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
}
