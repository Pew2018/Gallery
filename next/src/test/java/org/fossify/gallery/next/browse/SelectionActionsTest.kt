package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionActionsTest {

    @Test
    fun singleImageGetsEveryEditAction() {
        val actions = mediaSelectionActions(SelectionActionContext(images = 1, videos = 0, folders = 0, isRecycleBin = false))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Copy))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Move))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Share))
        assertTrue(actions.transfer.contains(ContentShortcutAction.OpenWith))
        assertTrue(actions.edit.contains(ContentShortcutAction.Rename))
        assertTrue(actions.edit.contains(ContentShortcutAction.Rotate))
        assertTrue(actions.info.contains(ContentShortcutAction.SetAs))
        assertEquals(0, actions.hiddenByVideo)
    }

    @Test
    fun videoInSelectionHidesPhotoOnlyEditsAndSaysSo() {
        val actions = mediaSelectionActions(SelectionActionContext(images = 2, videos = 1, folders = 0, isRecycleBin = false))
        assertFalse(actions.edit.contains(ContentShortcutAction.Rotate))
        assertFalse(actions.edit.contains(ContentShortcutAction.Resize))
        assertFalse(actions.edit.contains(ContentShortcutAction.FixTakenAt))
        // Transfer actions survive: a mixed selection still copies and shares.
        assertTrue(actions.transfer.contains(ContentShortcutAction.Copy))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Share))
        assertEquals(3, actions.hiddenByVideo)
    }

    @Test
    fun multiSelectionDropsSingleItemActions() {
        val actions = mediaSelectionActions(SelectionActionContext(images = 3, videos = 0, folders = 0, isRecycleBin = false))
        assertFalse(actions.edit.contains(ContentShortcutAction.Rename))
        assertFalse(actions.info.contains(ContentShortcutAction.SetAs))
        assertFalse(actions.info.contains(ContentShortcutAction.Print))
    }

    @Test
    fun recycleBinOffersRestoreAsTransferAndDeleteAsDanger() {
        val actions = mediaSelectionActions(SelectionActionContext(images = 2, videos = 0, folders = 0, isRecycleBin = true))
        // Restore is recoverable, so it sits with the transfer group rather than in the
        // danger group next to "delete permanently".
        assertEquals(listOf(ContentShortcutAction.Restore), actions.transfer)
        assertEquals(listOf(ContentShortcutAction.Delete), actions.danger)
        assertTrue(actions.select.isEmpty())
        assertTrue(actions.edit.isEmpty())
    }

    @Test
    fun groupTapSelectsOrClearsTheWholeGroup() {
        val ids = listOf("a", "b", "c")
        assertEquals(setOf("a", "b", "c"), groupSelectionTarget(ids, emptySet()))
        assertEquals(setOf("a", "b", "c", "x"), groupSelectionTarget(ids, setOf("x")))
        // Fully selected group toggles off, leaving the rest alone.
        assertEquals(
            setOf("x"),
            groupSelectionTarget(ids, setOf("a", "b", "c", "x")),
        )
        // Partially selected group completes, and the rest stays.
        assertEquals(
            setOf("a", "b", "c", "x"),
            groupSelectionTarget(ids, setOf("b", "x")),
        )
        assertEquals(setOf("x"), groupSelectionTarget(emptyList(), setOf("x")))
    }

    @Test
    fun folderSelectionOffersTransferAndDelete() {
        val actions = folderSelectionActions(SelectionActionContext(images = 0, videos = 0, folders = 2, isRecycleBin = false))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Copy))
        assertTrue(actions.transfer.contains(ContentShortcutAction.Move))
        assertTrue(actions.danger.contains(ContentShortcutAction.Delete))
        assertEquals(listOf(ContentShortcutAction.Delete), actions.danger)
        // Share is a media action; a folder selection must not offer it.
        assertFalse(actions.transfer.contains(ContentShortcutAction.Share))
    }

    @Test
    fun albumPageRoutesToFolderActionsEvenWithoutCounts() {
        val actions = selectionActionsFor(
            SelectionActionContext(images = 0, videos = 0, folders = 1, isRecycleBin = false, albumPage = true),
        )
        assertTrue(actions.transfer.contains(ContentShortcutAction.Move))
    }

    @Test
    fun unsupportedStillHidesRotateAndResize() {
        val actions = mediaSelectionActions(
            SelectionActionContext(
                images = 2,
                videos = 0,
                folders = 0,
                isRecycleBin = false,
                hasUnsupportedStill = true,
            ),
        )
        assertFalse(actions.edit.contains(ContentShortcutAction.Rotate))
        assertFalse(actions.edit.contains(ContentShortcutAction.Resize))
        assertTrue(actions.edit.contains(ContentShortcutAction.FixTakenAt))
        assertEquals(0, actions.hiddenByVideo)
    }

    @Test
    fun emptyContextHasNothing() {
        val actions = mediaSelectionActions(SelectionActionContext(images = 0, videos = 0, folders = 0, isRecycleBin = false))
        assertTrue(actions.transfer.isEmpty())
        assertTrue(actions.edit.isEmpty())
    }

    @Test
    fun primaryActionsNeverContainTheRemovedThree() {
        assertFalse(PRIMARY_SELECTION_ACTIONS.contains(ContentShortcutAction.Copy))
        assertFalse(PRIMARY_SELECTION_ACTIONS.contains(ContentShortcutAction.Move))
        assertFalse(PRIMARY_SELECTION_ACTIONS.contains(ContentShortcutAction.Share))
    }
}
