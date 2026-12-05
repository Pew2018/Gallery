package org.fossify.gallery.next.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreAllPathsTest {
    @Test
    fun restoreAllUsesStableIdList() {
        val ids = listOf("/recycle/a.jpg", "/recycle/b.jpg", "/recycle/c.jpg")
        val change = MediaChange.RestoreFromRecycle(ids)
        assertEquals(ids, change.paths)
        assertTrue(change.paths.toSet().size == 3)
    }

    @Test
    fun deleteEmptyFoldersChangeCarriesPaths() {
        val change = MediaChange.DeleteEmptyFolders(listOf("/sdcard/Empty"))
        assertEquals(listOf("/sdcard/Empty"), change.folderPaths)
    }
}
