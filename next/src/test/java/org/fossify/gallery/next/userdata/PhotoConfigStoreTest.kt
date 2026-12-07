package org.fossify.gallery.next.userdata

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PhotoConfigStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun saveAndDeleteRoundTrip() {
        val dir = temp.newFolder("userdata")
        val store = FilePhotoConfigStore(dir)
        val saved = store.save(
            PhotoConfigDraft(
                id = "trip",
                name = " 假期 ",
                sources = listOf(
                    PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/DCIM"),
                    PhotoSource(kind = PhotoSourceKind.FavoritedFiles),
                ),
            ),
        )
        assertNotNull(saved)
        assertEquals("trip", saved!!.id)
        assertEquals("假期", saved.name)

        val reloaded = FilePhotoConfigStore(dir)
        val again = reloaded.get("trip")
        assertEquals("假期", again?.name)
        assertEquals(PhotoSourceKind.FavoritedFiles, again?.sources?.first()?.kind)
        assertEquals("/sdcard/DCIM", again?.sources?.last()?.path)

        reloaded.delete("trip")
        assertNull(FilePhotoConfigStore(dir).get("trip"))
        assertTrue(FilePhotoConfigStore(dir).configs.value.isEmpty())
    }

    @Test
    fun persistedJsonStoresSourcesNotMediaIds() {
        val dir = temp.newFolder("userdata")
        val store = FilePhotoConfigStore(dir)
        val mediaId = "/sdcard/DCIM/IMG_0001.jpg"
        store.save(
            PhotoConfigDraft(
                id = "cfg",
                name = "来源",
                sources = listOf(
                    PhotoSource(kind = PhotoSourceKind.Folder, path = "/sdcard/DCIM"),
                    PhotoSource(kind = PhotoSourceKind.FavoritedFiles),
                ),
            ),
        )
        val text = File(dir, FilePhotoConfigStore.FILE_NAME).readText()
        assertTrue(text.contains("\"sources\""))
        assertTrue(text.contains("/sdcard/DCIM"))
        assertTrue(text.contains("FavoritedFiles"))
        assertFalse(text.contains(mediaId))
        assertFalse(text.contains("\"items\""))
        assertFalse(text.contains("mediaIds"))
        assertFalse(text.contains("mediaStoreId"))
        assertFalse(text.contains("favorite_file"))
    }

    @Test
    fun lastOpenedIdPersistsAndClearsWithDelete() {
        val dir = temp.newFolder("userdata")
        val store = FilePhotoConfigStore(dir)
        store.save(PhotoConfigDraft(id = "a", name = "A", sources = emptyList()))
        store.save(PhotoConfigDraft(id = "b", name = "B", sources = emptyList()))
        assertNull(store.lastOpenedId.value)

        store.setLastOpenedId("b")
        assertEquals("b", store.lastOpenedId.value)
        assertEquals("b", FilePhotoConfigStore(dir).lastOpenedId.value)

        store.setLastOpenedId("missing")
        assertNull(store.lastOpenedId.value)

        store.setLastOpenedId("a")
        store.delete("a")
        assertNull(store.lastOpenedId.value)
        assertEquals("B", FilePhotoConfigStore(dir).get("b")?.name)
        assertNull(FilePhotoConfigStore(dir).lastOpenedId.value)
    }

    @Test
    fun saveRequiresNameAndAtLeastOneSource() {
        assertEquals(
            setOf(PhotoConfigSaveError.NameEmpty, PhotoConfigSaveError.NoSources),
            photoConfigSaveErrors("  ", 0),
        )
        assertEquals(setOf(PhotoConfigSaveError.NameEmpty), photoConfigSaveErrors("", 2))
        assertEquals(setOf(PhotoConfigSaveError.NoSources), photoConfigSaveErrors("假期", 0))
        assertTrue(photoConfigSaveErrors("假期", 1).isEmpty())
    }

    @Test
    fun sourceLabelsUseFolderNamesAndKeepFavorites() {
        val labels = photoConfigSourceLabels(
            sources = listOf(
                PhotoSource(kind = PhotoSourceKind.FavoritedFiles),
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/storage/emulated/0/DCIM"),
                PhotoSource(kind = PhotoSourceKind.Folder, path = "/storage/AAAA-BBBB/DCIM"),
            ),
            folderNameByPath = mapOf(
                "/storage/emulated/0/DCIM" to "DCIM",
                "/storage/AAAA-BBBB/DCIM" to "DCIM",
            ),
            favoritesLabel = "已收藏的文件",
        )
        assertEquals(listOf("已收藏的文件", "DCIM", "DCIM"), labels)
        assertEquals("/storage/emulated/0", folderParentPath("/storage/emulated/0/DCIM"))
        assertEquals("/storage/AAAA-BBBB", folderParentPath("/storage/AAAA-BBBB/DCIM/"))
    }
}
