package org.fossify.gallery.next.userdata

import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FolderUserStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun pinAndCustomOrderSurviveReload() {
        val dir = temp.newFolder("userdata")
        val store = FileFolderUserStore(dir)
        store.setPinned("/sdcard/A", true)
        store.setCustomOrders(listOf("/sdcard/B", "/sdcard/A"))

        val reloaded = FileFolderUserStore(dir)
        val a = reloaded.record("/sdcard/A")
        assertTrue(a.pinned)
        assertEquals(1, a.customOrder)
        assertEquals(0, reloaded.record("/sdcard/B").customOrder)
    }

    @Test
    fun legacyCoverOverrideInJsonIsIgnored() {
        val dir = temp.newFolder("userdata-cover")
        File(dir, FileFolderUserStore.FILE_NAME).writeText(
            """
            {"schemaVersion":1,"folders":{"/sdcard/A":{"pinned":true,"customOrder":null,"coverOverride":"/sdcard/A/1.jpg"}},"hiddenPaths":[],"excludedPrefixes":[]}
            """.trimIndent(),
        )
        val store = FileFolderUserStore(dir)
        assertTrue(store.record("/sdcard/A").pinned)
        store.setPinned("/sdcard/A", true)
        val rewritten = File(dir, FileFolderUserStore.FILE_NAME).readText()
        assertFalse(rewritten.contains("coverOverride"))
    }

    @Test
    fun corruptFileYieldsEmpty() {
        val dir = temp.newFolder("userdata")
        File(dir, FileFolderUserStore.FILE_NAME).writeText("{not json")
        val store = FileFolderUserStore(dir)
        assertTrue(store.records.value.isEmpty())
    }

    @Test
    fun userFileIsNotIndexCacheFile() {
        val root = temp.newFolder("files")
        val userDir = File(root, "userdata").also { it.mkdirs() }
        val indexDir = File(root, "index").also { it.mkdirs() }
        FileFolderUserStore(userDir).setPinned("/sdcard/A", true)
        FileSnapshotCache(indexDir).write(
            IndexSnapshot(
                generation = 1,
                folders = listOf(Folder("/sdcard/A", "A", 1, null, 0)),
                items = emptyList(),
                accessLevel = AccessLevel.Media,
                complete = true,
                scannedAt = 1,
            ),
        )
        assertTrue(File(userDir, FileFolderUserStore.FILE_NAME).isFile)
        assertTrue(File(indexDir, "last_snapshot.json").isFile)
        assertNotEquals(
            File(userDir, FileFolderUserStore.FILE_NAME).canonicalPath,
            File(indexDir, "last_snapshot.json").canonicalPath,
        )
        // Refreshing index cache must not clear user data.
        assertTrue(FileFolderUserStore(userDir).record("/sdcard/A").pinned)
    }

    @Test
    fun moveCustomReorders() {
        val store = MemoryFolderUserStore()
        store.setCustomOrders(listOf("/a", "/b", "/c"))
        store.moveCustom("/c", -2)
        assertEquals(0, store.record("/c").customOrder)
        assertEquals(1, store.record("/a").customOrder)
        assertEquals(2, store.record("/b").customOrder)
    }

    @Test
    fun hiddenAndExcludedPersistAndRemapWithPaths() {
        val dir = temp.newFolder("userdata2")
        val store = FileFolderUserStore(dir)
        store.setPinned("/sdcard/Old", true)
        store.setHidden(listOf("/sdcard/Old/secret.jpg"), hidden = true)
        store.setExcluded(listOf("/sdcard/Skip"), excluded = true)

        store.remapPaths(
            mapOf(
                "/sdcard/Old" to "/sdcard/New",
                "/sdcard/Old/secret.jpg" to "/sdcard/New/secret.jpg",
            ),
        )

        val reloaded = FileFolderUserStore(dir)
        assertTrue(reloaded.record("/sdcard/New").pinned)
        assertTrue(reloaded.isHidden("/sdcard/New/secret.jpg"))
        assertEquals(listOf("/sdcard/Skip"), reloaded.state.value.excludedPrefixes)
        assertFalse(reloaded.record("/sdcard/Old").pinned)
    }

    @Test
    fun truncatedFoldersFileIsNotOverwritten() {
        val dir = temp.newFolder("broken")
        val file = File(dir, FileFolderUserStore.FILE_NAME)
        file.writeText("{")
        val before = file.readBytes()
        val store = FileFolderUserStore(dir)
        assertTrue(store.isUnreadable())
        store.setHidden(listOf("/sdcard/secret.jpg"), hidden = true)
        store.setPinned("/sdcard/A", pinned = true)
        store.replace(FolderUserState(hiddenPaths = setOf("/sdcard/other.jpg")))
        assertTrue(file.readBytes().contentEquals(before))
    }

    @Test
    fun unhideRemovesOnlyTheDirectPathAndPersists() {
        val dir = temp.newFolder("userdata-unhide")
        val store = FileFolderUserStore(dir)
        store.setHidden(
            listOf("/sdcard/Trip", "/sdcard/Trip/keep.jpg", "/sdcard/Parent", "/sdcard/Other"),
            hidden = true,
        )

        store.setHidden(listOf("/sdcard/Trip"), hidden = false)
        store.setHidden(listOf("/sdcard/Parent/Child"), hidden = false)

        val reloaded = FileFolderUserStore(dir)
        assertFalse(reloaded.isHidden("/sdcard/Trip"))
        assertTrue(reloaded.isHidden("/sdcard/Trip/keep.jpg"))
        assertTrue(reloaded.isHidden("/sdcard/Parent/Child"))
        assertTrue(reloaded.isHidden("/sdcard/Other"))
        assertEquals(
            setOf("/sdcard/Trip/keep.jpg", "/sdcard/Parent", "/sdcard/Other"),
            reloaded.state.value.hiddenPaths,
        )
    }

    @Test
    fun clearingAllFieldsRemovesRecord() {
        val store = MemoryFolderUserStore()
        store.setPinned("/a", true)
        store.setPinned("/a", false)
        assertFalse(store.records.value.containsKey("/a"))
    }
}
