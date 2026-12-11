package org.fossify.gallery.next.index

import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SnapshotCacheTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun roundTripPreservesSnapshot() {
        val cache = FileSnapshotCache(temporaryFolder.root)
        val original = sampleSnapshot(generation = 4L, access = AccessLevel.AllFiles, underNomedia = true)
        cache.write(original)
        val restored = cache.read()!!
        assertEquals(original.generation, restored.generation)
        assertEquals(original.accessLevel, restored.accessLevel)
        assertEquals(original.items.single().id, restored.items.single().id)
        assertTrue(restored.items.single().underNomedia)
        assertEquals(original.folders.single().count, restored.folders.single().count)
        assertTrue(restored.complete)
    }

    @Test
    fun corruptFileIsCacheMiss() {
        val dir = temporaryFolder.root
        File(dir, FileSnapshotCache.FILE_NAME).writeText("{not-json")
        assertNull(FileSnapshotCache(dir).read())
    }

    @Test
    fun wrongCacheVersionIsMiss() {
        val dir = temporaryFolder.root
        File(dir, FileSnapshotCache.FILE_NAME).writeText(
            """{"cacheVersion":999,"generation":1,"accessLevel":"Media","complete":true,"scannedAt":1,"folders":[],"items":[]}""",
        )
        assertNull(FileSnapshotCache(dir).read())
    }

    @Test
    fun incompleteSnapshotIsNotWritten() {
        val cache = FileSnapshotCache(temporaryFolder.root)
        cache.write(sampleSnapshot(generation = 1L, access = AccessLevel.Media).copy(complete = false))
        assertNull(cache.read())
    }

    @Test
    fun writeLeavesThePreviousGoodFileWhenItCannotReplaceIt() {
        val dir = temporaryFolder.root
        val cache = FileSnapshotCache(dir)
        val first = sampleSnapshot(generation = 2L, access = AccessLevel.AllFiles)
        cache.write(first)
        assertEquals(2L, cache.read()?.generation)

        // A cache write runs inside the delete transaction: whatever happens here it must
        // come back without throwing, and it must not leave a half-written file behind.
        val readonly = temporaryFolder.newFolder("readonly")
        File(readonly, FileSnapshotCache.FILE_NAME).writeText("kept")
        readonly.setWritable(false)
        try {
            if (readonly.canWrite()) return // root or a filesystem that ignores the bit
            FileSnapshotCache(readonly).write(sampleSnapshot(generation = 3L, access = AccessLevel.AllFiles))
            assertEquals("kept", File(readonly, FileSnapshotCache.FILE_NAME).readText())
        } finally {
            readonly.setWritable(true)
        }
        assertEquals(0, dir.listFiles()!!.count { it.name.endsWith(".tmp") })
    }

    @Test
    fun cacheUsablePolicy() {
        assertTrue(
            isIndexCacheUsable(
                sampleSnapshot(1L, AccessLevel.Media),
                AccessSnapshot(AccessLevel.AllFiles, false),
            ),
        )
        assertFalse(
            isIndexCacheUsable(
                sampleSnapshot(1L, AccessLevel.AllFiles),
                AccessSnapshot(AccessLevel.Media, false),
            ),
        )
        assertFalse(
            isIndexCacheUsable(
                sampleSnapshot(1L, AccessLevel.Media),
                AccessSnapshot(AccessLevel.None, false),
            ),
        )
    }

    private fun sampleSnapshot(
        generation: Long,
        access: AccessLevel,
        underNomedia: Boolean = false,
    ): IndexSnapshot {
        val item = MediaItem(
            id = "/sdcard/DCIM/a.jpg",
            displayName = "a.jpg",
            folderPath = "/sdcard/DCIM",
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = 1L,
            modifiedAt = 2L,
            takenAt = 3L,
            durationMs = null,
            mediaStoreId = 9L,
            underNomedia = underNomedia,
        )
        return IndexSnapshot(
            generation = generation,
            folders = aggregateFolders(listOf(item)),
            items = listOf(item),
            accessLevel = access,
            complete = true,
            scannedAt = 10L,
        )
    }
}
