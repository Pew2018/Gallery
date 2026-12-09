package org.fossify.gallery.next.ui

import org.fossify.gallery.next.ui.settings.dispatchSettingsUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackStackTest {

    @Test
    fun homeIsASingleActivity() {
        assertEquals(listOf(SettingsPage.Home), settingsActivityStack(SettingsPage.Home))
    }

    @Test
    fun eachSectionSitsOnHome() {
        listOf(
            SettingsPage.Appearance,
            SettingsPage.Browse,
            SettingsPage.View,
            SettingsPage.Security,
            SettingsPage.Data,
        ).forEach { page ->
            assertEquals(listOf(SettingsPage.Home, page), settingsActivityStack(page))
        }
    }

    @Test
    fun themeColorsSitsOnAppearanceThenHome() {
        assertEquals(
            listOf(SettingsPage.Home, SettingsPage.Appearance, SettingsPage.ThemeColors),
            settingsActivityStack(SettingsPage.ThemeColors),
        )
    }

    @Test
    fun arrowWithoutAControllerUsesOnBack() {
        var popped = false
        dispatchSettingsUp(controller = null) { popped = true }
        assertTrue(popped)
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
    fun unboundControllerDoesNotPopThePage() {
        var popped = false
        dispatchSettingsUp(HierarchicalDismissController()) { popped = true }
        assertFalse(popped)
    }
}
