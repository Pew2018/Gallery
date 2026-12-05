package org.fossify.gallery.next.backup

import java.io.File
import kotlinx.coroutines.test.runTest
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.files.buildIndexSnapshot
import org.fossify.gallery.next.files.mergeMediaSources
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.scanIndex
import org.fossify.gallery.next.media.FakeMediaStoreQuery
import org.fossify.gallery.next.media.MediaStoreRow
import org.fossify.gallery.next.userdata.LOAD_PRIORITY_PHASE2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LoadPriorityTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun defaultPriorityMatchesPhase2Scan() = runTest {
        val root = temp.newFolder("root")
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val query = FakeMediaStoreQuery(
            images = listOf(
                MediaStoreRow(
                    absolutePath = "/sdcard/DCIM/a.jpg",
                    displayName = "a.jpg",
                    mime = "image/jpeg",
                    sizeBytes = 10L,
                    modifiedAt = 20L,
                    takenAt = 30L,
                    durationMs = null,
                    mediaStoreId = 7L,
                ),
            ),
        )
        val phase2 = scanIndex(
            access = access,
            generation = 4L,
            mediaStoreQuery = query,
            roots = listOf(root),
            scannedAt = 11L,
        )
        val viaSpeed = scanForLoadPriority(
            priority = loadPriorityFromStored("speed"),
            access = access,
            generation = 4L,
            mediaStoreQuery = query,
            roots = listOf(root),
            scannedAt = 11L,
        )
        val viaAccuracy = scanForLoadPriority(
            priority = loadPriorityFromStored("accuracy"),
            access = access,
            generation = 4L,
            mediaStoreQuery = query,
            roots = listOf(root),
            scannedAt = 11L,
        )
        assertEquals(LoadPriority.Phase2, loadPriorityFromStored(LOAD_PRIORITY_PHASE2))
        assertEquals(LoadPriority.Phase2, loadPriorityFromStored("speed"))
        assertEquals(LoadPriority.Phase2, loadPriorityFromStored("accuracy"))
        assertEquals(LoadPriority.Phase2, loadPriorityFromStored(null))
        assertEquals(listOf(LoadPriority.Phase2), LoadPriority.entries.toList())
        assertEquals(phase2, viaSpeed)
        assertEquals(phase2, viaAccuracy)
    }

    @Test
    fun mediaStoreOnlyWouldDropFilesystemEntries() {
        val query = FakeMediaStoreQuery(
            images = listOf(
                MediaStoreRow(
                    absolutePath = "/sdcard/DCIM/a.jpg",
                    displayName = "a.jpg",
                    mime = "image/jpeg",
                    sizeBytes = 1L,
                    modifiedAt = 1L,
                    takenAt = 2L,
                    durationMs = null,
                    mediaStoreId = 1L,
                ),
            ),
        )
        val filesystemOnly = MediaItem(
            id = "/sdcard/secret/b.jpg",
            displayName = "b.jpg",
            folderPath = "/sdcard/secret",
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = 3L,
            modifiedAt = 3L,
            takenAt = null,
            durationMs = null,
            mediaStoreId = null,
            underNomedia = true,
        )
        val phase2 = buildIndexSnapshot(
            access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false),
            mediaStoreQuery = query,
            filesystemItems = listOf(filesystemOnly),
            generation = 1L,
            scannedAt = 1L,
        )
        val mediaOnly = buildIndexSnapshot(
            access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false),
            mediaStoreQuery = query,
            filesystemItems = listOf(filesystemOnly),
            generation = 1L,
            scannedAt = 1L,
        )
        assertTrue(phase2.items.any { it.id == "/sdcard/secret/b.jpg" })
        assertTrue(mediaOnly.items.none { it.id == "/sdcard/secret/b.jpg" })
        assertNotEquals(phase2.items.map { it.id }.toSet(), mediaOnly.items.map { it.id }.toSet())
    }

    @Test
    fun filesystemPreferredFieldsWouldDifferFromPhase2Merge() {
        val mediaStore = MediaItem(
            id = "/sdcard/DCIM/a.jpg",
            displayName = "a.jpg",
            folderPath = "/sdcard/DCIM",
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = 10L,
            modifiedAt = 100L,
            takenAt = 50L,
            durationMs = null,
            mediaStoreId = 9L,
            underNomedia = false,
        )
        val filesystem = mediaStore.copy(
            mime = "image/png",
            takenAt = 9L,
            mediaStoreId = null,
            underNomedia = true,
        )
        val phase2 = mergeMediaSources(listOf(mediaStore), listOf(filesystem)).single()
        assertEquals("image/jpeg", phase2.mime)
        assertEquals(50L, phase2.takenAt)
        assertNotEquals(phase2.mime, filesystem.mime)
        assertNotEquals(phase2.takenAt, filesystem.takenAt)
    }

    @Test
    fun scanUsesTheSuppliedRootAndDoesNotReadADatabase() = runTest {
        val root: File = temp.newFolder("media")
        File(root, LEGACY_DATABASE_NAME).writeBytes(byteArrayOf(1, 2, 3))
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val snapshot = scanForLoadPriority(
            priority = LoadPriority.Phase2,
            access = access,
            generation = 1L,
            mediaStoreQuery = FakeMediaStoreQuery(),
            roots = listOf(root),
            scannedAt = 1L,
        )
        assertTrue(snapshot.items.none { it.id.endsWith(LEGACY_DATABASE_NAME) })
        assertTrue(File(root, LEGACY_DATABASE_NAME).isFile)
    }
}
