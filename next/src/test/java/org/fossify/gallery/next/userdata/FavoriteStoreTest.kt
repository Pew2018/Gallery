package org.fossify.gallery.next.userdata

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FavoriteStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun filesAndFoldersRoundTrip() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard//DCIM/a.jpg", true)
        store.setFile("/sdcard/DCIM/b.jpg", true)
        store.setFolder("/sdcard/DCIM/", true)
        store.setFile("/sdcard/DCIM/b.jpg", false)

        val reloaded = FileFavoriteStore(dir)
        assertTrue(reloaded.isFileFavorite("/sdcard/DCIM/a.jpg"))
        assertFalse(reloaded.isFileFavorite("/sdcard/DCIM/b.jpg"))
        assertTrue(reloaded.isFolderFavorite("/sdcard/DCIM"))
        assertEquals(setOf("/sdcard/DCIM/a.jpg"), reloaded.state.value.files)
        assertEquals(setOf("/sdcard/DCIM"), reloaded.state.value.folders)

        val text = File(dir, FileFavoriteStore.FILE_NAME).readText()
        assertTrue(text.contains("/sdcard/DCIM/a.jpg"))
        assertTrue(text.contains("/sdcard/DCIM"))
        assertFalse(text.contains("/sdcard/DCIM/b.jpg"))
    }
}
