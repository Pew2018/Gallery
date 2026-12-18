package org.fossify.gallery.next.userdata

import java.io.File
import org.fossify.gallery.next.files.toRecyclePath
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

    @Test
    fun removeFilesDropsTheWholeBatchInOneWrite() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/DCIM/a.jpg", true)
        store.setFile("/sdcard/DCIM/b.jpg", true)
        store.setFile("/sdcard/DCIM/keep.jpg", true)

        store.removeFiles(listOf("/sdcard/DCIM/a.jpg", "/sdcard/DCIM//b.jpg", "/nope.jpg"))

        val reloaded = FileFavoriteStore(dir)
        assertEquals(setOf("/sdcard/DCIM/keep.jpg"), reloaded.state.value.files)
        assertTrue(reloaded.isFileFavorite("/sdcard/DCIM/keep.jpg"))
    }

    @Test
    fun removeFilesOnAnEmptySetDoesNotTouchTheFile() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/DCIM/a.jpg", true)
        val file = File(dir, FileFavoriteStore.FILE_NAME)
        val stamp = file.lastModified()

        store.removeFiles(emptyList())

        assertEquals(stamp, file.lastModified())
        assertTrue(store.isFileFavorite("/sdcard/DCIM/a.jpg"))
    }

    @Test
    fun removeFoldersDropsPathsAndAddedAtInOneWrite() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFile("/sdcard/DCIM/a.jpg", true)
        store.setFolder("/sdcard/DCIM/", true)
        store.setFolder("/sdcard/Movies", true)
        store.setFolder("/sdcard/Pictures", true)
        val picturesAdded = store.state.value.folderAddedAt.getValue("/sdcard/Pictures")

        store.removeFolders(listOf("/sdcard/DCIM/", "/sdcard//Movies", "/nope"))

        val reloaded = FileFavoriteStore(dir)
        assertEquals(setOf("/sdcard/Pictures"), reloaded.state.value.folders)
        assertEquals(picturesAdded, reloaded.state.value.folderAddedAt["/sdcard/Pictures"])
        assertFalse(reloaded.state.value.folderAddedAt.containsKey("/sdcard/DCIM"))
        assertFalse(reloaded.state.value.folderAddedAt.containsKey("/sdcard/Movies"))
        assertTrue(reloaded.isFileFavorite("/sdcard/DCIM/a.jpg"))
    }

    @Test
    fun removeFoldersOnAnEmptySetDoesNotTouchTheFile() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFolder("/sdcard/DCIM", true)
        val file = File(dir, FileFavoriteStore.FILE_NAME)
        val stamp = file.lastModified()

        store.removeFolders(emptyList())

        assertEquals(stamp, file.lastModified())
        assertTrue(store.isFolderFavorite("/sdcard/DCIM"))
    }

    @Test
    fun emptyRecycleRemovalDropsTheRemappedFavorite() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        val original = "/storage/emulated/0/DCIM/a.jpg"
        store.setFile(original, true)
        val recycled = toRecyclePath("/storage/emulated/0", original)
        store.remapPaths(mapOf(original to recycled))
        assertTrue(store.isFileFavorite(recycled))
        store.removeFiles(setOf(recycled))
        assertFalse(store.isFileFavorite(recycled))
        assertFalse(store.isFileFavorite(original))
    }

    @Test
    fun removeFoldersIgnoresUnknownPaths() {
        val dir = temp.newFolder("userdata")
        val store = FileFavoriteStore(dir)
        store.setFolder("/sdcard/DCIM", true)
        val file = File(dir, FileFavoriteStore.FILE_NAME)
        val stamp = file.lastModified()

        store.removeFolders(listOf("/sdcard/Nope"))

        assertEquals(stamp, file.lastModified())
        assertEquals(setOf("/sdcard/DCIM"), store.state.value.folders)
    }
}
