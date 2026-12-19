package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderHiddenTest {
    @Test
    fun directHiddenMatchesNormalizedPath() {
        val hidden = setOf("/sdcard/Trip")
        assertTrue(isDirectlyHiddenFolder("/sdcard/Trip", hidden))
        assertTrue(isDirectlyHiddenFolder("/sdcard/Trip/", hidden))
        assertTrue(isDirectlyHiddenFolder("/sdcard//Day/../Trip", hidden))
    }

    @Test
    fun ancestorHiddenFolderIsNotDirectlyHidden() {
        val hidden = setOf("/sdcard/Parent")
        assertFalse(isDirectlyHiddenFolder("/sdcard/Parent/Child", hidden))
    }

    @Test
    fun siblingWithSharedNamePrefixIsNotHidden() {
        val hidden = setOf("/sdcard/Trip")
        assertFalse(isDirectlyHiddenFolder("/sdcard/Trip2", hidden))
    }

    @Test
    fun emptyHiddenSetHasNoHiddenPaths() {
        assertFalse(isDirectlyHiddenFolder("/sdcard/Trip", emptySet()))
        val split = splitHiddenSelectedFolders(listOf("/a", "/b"), emptySet())
        assertEquals(emptyList<String>(), split.directlyHidden)
        assertEquals(listOf("/a", "/b"), split.other)
    }

    @Test
    fun splitKeepsInputOrderAndOnlyDirectEntries() {
        val paths = listOf(
            "/sdcard/Visible",
            "/sdcard/Trip",
            "/sdcard/Parent/Child",
            "/sdcard/Other",
        )
        val hidden = setOf("/sdcard/Parent", "/sdcard/Other", "/sdcard/Trip")
        val split = splitHiddenSelectedFolders(paths, hidden)
        assertEquals(listOf("/sdcard/Trip", "/sdcard/Other"), split.directlyHidden)
        assertEquals(listOf("/sdcard/Visible", "/sdcard/Parent/Child"), split.other)
    }

    @Test
    fun hiddenFolderPathsKeepsOnlyExistingFoldersSorted() {
        val hidden = setOf(
            "/sdcard/Trip/photo.jpg",
            "/sdcard/Trip2",
            "/sdcard/Trip",
            "/sdcard/Gone",
            "/sdcard/Parent/Child",
            "/sdcard/Parent",
        )
        val folders = listOf(
            "/sdcard/Parent/",
            "/sdcard/Trip/",
            "/sdcard/Trip2",
            "/sdcard/Visible",
        )
        assertEquals(
            listOf("/sdcard/Parent", "/sdcard/Trip", "/sdcard/Trip2"),
            hiddenFolderPaths(hidden, folders),
        )
    }

    @Test
    fun hiddenFolderPathsLeavesOutAncestorCoveredChildrenAndMedia() {
        val hidden = setOf("/sdcard/Parent", "/sdcard/DCIM/a.jpg")
        val folders = listOf("/sdcard/Parent", "/sdcard/Parent/Child", "/sdcard/DCIM")
        assertEquals(listOf("/sdcard/Parent"), hiddenFolderPaths(hidden, folders))
        assertTrue(hiddenFolderPaths(emptySet(), folders).isEmpty())
        assertTrue(hiddenFolderPaths(hidden, emptyList()).isEmpty())
    }

    @Test
    fun splitNormalizesBeforeComparing() {
        val split = splitHiddenSelectedFolders(
            listOf("/sdcard/Trip/", "/sdcard/Day"),
            setOf("/sdcard//Trip", "/sdcard/Day/"),
        )
        assertEquals(listOf("/sdcard/Trip/", "/sdcard/Day"), split.directlyHidden)
        assertTrue(split.other.isEmpty())
    }
}
