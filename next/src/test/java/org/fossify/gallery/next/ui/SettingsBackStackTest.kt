package org.fossify.gallery.next.ui

import org.fossify.gallery.next.ui.settings.dispatchSettingsUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackStackTest {

    @Test
    fun homeUsesTheEntryPointAndIsNotACard() {
        assertEquals(SettingsRootBackMode.PredictiveLayer, settingsRootBackMode(predictiveLayer = true))
        assertEquals(SettingsRootBackMode.SystemCommit, settingsRootBackMode(predictiveLayer = false))
        val home = splitSettingsStack(listOf("Home"))
        assertEquals("Home", home.top)
        assertNull(home.underlay)
        assertFalse(home.topIsCard)
        assertEquals(BackDismissStyle.Card, home.dismissStyle)
    }

    @Test
    fun eachSubpageShiftsOverHome() {
        listOf("Appearance", "Browse", "View", "Security", "Data").forEach { page ->
            val split = splitSettingsStack(listOf("Home", page))
            assertEquals(page, split.top)
            assertEquals("Home", split.underlay)
            assertTrue(split.topIsCard)
            assertEquals(BackDismissStyle.ActivityShift, split.dismissStyle)
        }
    }

    @Test
    fun themeColorsBackRevealsAppearanceThenHome() {
        val colors = splitSettingsStack(listOf("Home", "Appearance", "ThemeColors"))
        assertEquals("ThemeColors", colors.top)
        assertEquals("Appearance", colors.underlay)
        assertTrue(colors.topIsCard)
        assertEquals(BackDismissStyle.ActivityShift, colors.dismissStyle)

        val appearance = splitSettingsStack(listOf("Home", "Appearance"))
        assertEquals("Appearance", appearance.top)
        assertEquals("Home", appearance.underlay)
        assertTrue(appearance.topIsCard)

        val home = splitSettingsStack(listOf("Home"))
        assertEquals("Home", home.top)
        assertNull(home.underlay)
        assertFalse(home.topIsCard)
    }

    @Test
    fun settingsStackNeverUsesSiblingSlide() {
        val stacks = listOf(
            listOf("Home"),
            listOf("Home", "Browse"),
            listOf("Home", "Appearance", "ThemeColors"),
        )
        stacks.forEach { stack ->
            val style = splitSettingsStack(stack).dismissStyle
            if (stack.size == 1) {
                assertEquals(BackDismissStyle.Card, style)
            } else {
                assertEquals(BackDismissStyle.ActivityShift, style)
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyStackIsRejected() {
        splitSettingsStack(emptyList<String>())
    }

    @Test
    fun arrowAndCardShareTheController() {
        val controller = HierarchicalDismissController()
        var settled = false
        var popped = false
        controller.bind { settled = true }
        dispatchSettingsUp(controller) { popped = true }
        assertTrue(settled)
        assertFalse(popped)
    }

    @Test
    fun arrowWithoutAControllerUsesOnBack() {
        var popped = false
        dispatchSettingsUp(controller = null) { popped = true }
        assertTrue(popped)
    }

    @Test
    fun unboundControllerDoesNotPopThePage() {
        var popped = false
        dispatchSettingsUp(HierarchicalDismissController()) { popped = true }
        assertFalse(popped)
    }
}
