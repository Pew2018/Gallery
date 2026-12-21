package org.fossify.gallery.next.ui

import java.io.File
import java.io.RandomAccessFile
import org.fossify.gallery.next.backup.THUMB_CACHE_DIR_NAME
import org.fossify.gallery.next.backup.clearThumbnailCache
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_DEFAULT_MB
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VideoThumbnailDiskCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun keyChangesWithIdentityAndVersion() {
        val base = videoThumbCacheKey("/storage/DCIM/a.mp4", 1000L, 2048L)
        assertEquals(base, videoThumbCacheKey("/storage/DCIM/a.mp4", 1000L, 2048L))
        assertNotEquals(base, videoThumbCacheKey("/storage/DCIM/b.mp4", 1000L, 2048L))
        assertNotEquals(base, videoThumbCacheKey("/storage/DCIM/a.mp4", 2000L, 2048L))
        assertNotEquals(base, videoThumbCacheKey("/storage/DCIM/a.mp4", 1000L, 4096L))
        // A new encoding/first-frame rule retires old entries by bumping the version.
        assertNotEquals(base, videoThumbCacheKey("/storage/DCIM/a.mp4", 1000L, 2048L, version = 2))
    }

    @Test
    fun fileNameIsStableSafeAndCollisionResistant() {
        val a = videoThumbFileName(videoThumbCacheKey("/a/b c.mp4", 1L, 2L))
        val b = videoThumbFileName(videoThumbCacheKey("/a/b c.mp4", 1L, 2L))
        val c = videoThumbFileName(videoThumbCacheKey("/a/b d.mp4", 1L, 2L))
        assertEquals(a, b)
        assertNotEquals(a, c)
        assertTrue(a.endsWith(".thumb"))
        assertEquals(64 + ".thumb".length, a.length)
        assertTrue(a.all { it.isLetterOrDigit() || it == '.' })
    }

    @Test
    fun cacheLivesUnderTheThumbsDirectoryClearedBySettings() {
        val filesDir = temp.newFolder("files")
        val dir = videoThumbnailCacheDir(filesDir)
        assertEquals(File(File(filesDir, THUMB_CACHE_DIR_NAME), VIDEO_THUMB_CACHE_DIR), dir)
        assertTrue(writeVideoThumbnail(dir, "k", byteArrayOf(1, 2, 3), limitBytes = 1024))
        assertTrue(videoThumbFile(dir, "k").isFile)
        // The settings "clear thumbnail cache" action removes video covers with everything else.
        assertEquals(1, clearThumbnailCache(filesDir).removedFiles)
        assertFalse(videoThumbFile(dir, "k").exists())
    }

    @Test
    fun writeThenReadRoundTripsAndTouchesForLru() {
        val dir = temp.newFolder("video")
        val bytes = ByteArray(128) { it.toByte() }
        assertTrue(writeVideoThumbnail(dir, "key", bytes, limitBytes = 1024 * 1024, nowMs = 1_000_000L))
        val file = videoThumbFile(dir, "key")
        assertEquals(1_000_000L, file.lastModified())

        val read = readVideoThumbnailBytes(dir, "key", nowMs = 5_000_000L)
        assertNotNull(read)
        assertArrayEquals(bytes, read)
        // A hit refreshes mtime so the next eviction treats it as recently used.
        assertEquals(5_000_000L, file.lastModified())
    }

    @Test
    fun emptyAndOversizedEntriesAreNeverWritten() {
        val dir = temp.newFolder("video")
        assertFalse(writeVideoThumbnail(dir, "empty", ByteArray(0), limitBytes = 1024))
        assertFalse(
            writeVideoThumbnail(
                dir,
                "huge",
                ByteArray(VIDEO_THUMB_MAX_ENTRY_BYTES + 1),
                limitBytes = 1024 * 1024,
            ),
        )
        assertFalse(videoThumbFile(dir, "empty").exists())
        assertFalse(videoThumbFile(dir, "huge").exists())
    }

    @Test
    fun corruptOrOversizedEntriesAreDroppedOnRead() {
        val dir = temp.newFolder("video")
        val file = videoThumbFile(dir, "bad")
        file.writeBytes(ByteArray(VIDEO_THUMB_MAX_ENTRY_BYTES + 5))
        assertNull(readVideoThumbnailBytes(dir, "bad"))
        assertFalse("a corrupt entry must not stay to be read again", file.exists())

        assertNull(readVideoThumbnailBytes(dir, "missing"))
    }

    @Test
    fun evictionRemovesOldestUntilWithinLimit() {
        val dir = temp.newFolder("video")
        for ((key, mtime) in listOf("old" to 1_000_000L, "mid" to 2_000_000L, "new" to 3_000_000L)) {
            assertTrue(writeVideoThumbnail(dir, key, ByteArray(100), limitBytes = 1024, nowMs = mtime))
        }
        assertEquals(300L, videoThumbnailCacheBytes(dir))

        assertEquals(1, evictVideoThumbnails(dir, limitBytes = 200))
        assertFalse(videoThumbFile(dir, "old").exists())
        assertTrue(videoThumbFile(dir, "mid").exists())
        assertTrue(videoThumbFile(dir, "new").exists())

        // Already inside the budget: nothing is touched.
        assertEquals(0, evictVideoThumbnails(dir, limitBytes = 200))
        assertEquals(2, evictVideoThumbnails(dir, limitBytes = 50))
        assertEquals(0L, videoThumbnailCacheBytes(dir))
    }

    @Test
    fun freshlyWrittenEntryIsNotEvictedByItsOwnWrite() {
        val dir = temp.newFolder("video")
        assertTrue(writeVideoThumbnail(dir, "old", ByteArray(100), limitBytes = 1024, nowMs = 1_000_000L))
        // Limit smaller than one entry: the old entry goes, the new one stays (best effort).
        assertTrue(writeVideoThumbnail(dir, "fresh", ByteArray(100), limitBytes = 50, nowMs = 2_000_000L))
        assertFalse(videoThumbFile(dir, "old").exists())
        assertTrue(videoThumbFile(dir, "fresh").exists())
    }

    @Test
    fun limitIsClampedToFiftyMegabytesThroughThreeGigabytesWithA300MbDefault() {
        assertEquals(300, VIDEO_THUMBNAIL_CACHE_LIMIT_DEFAULT_MB)
        assertEquals(50, clampVideoThumbnailCacheLimitMb(0))
        assertEquals(50, clampVideoThumbnailCacheLimitMb(49))
        assertEquals(300, clampVideoThumbnailCacheLimitMb(300))
        assertEquals(3072, clampVideoThumbnailCacheLimitMb(3073))
        assertEquals(3072, clampVideoThumbnailCacheLimitMb(Int.MAX_VALUE))
        assertEquals(50L * 1024 * 1024, videoThumbnailCacheLimitBytes(10))
        assertEquals(3072L * 1024 * 1024, videoThumbnailCacheLimitBytes(9999))
        assertEquals(300L * 1024 * 1024, videoThumbnailCacheLimitBytes(300))
    }
    @Test
    fun limitComesFromUserdataAppSettingsWithThe300MbDefault() {
        val filesDir = temp.newFolder("files-limit")
        assertEquals(300L * 1024 * 1024, videoThumbnailCacheLimitBytesFor(filesDir))

        val userDir = File(filesDir, "userdata").apply { mkdirs() }
        File(userDir, "app_settings.json").writeText(
            """{"schemaVersion":1,"videoThumbnailCacheLimitMb":500}""",
        )
        // The cache lives under filesDir/thumbs but the setting lives in userdata.
        assertEquals(500L * 1024 * 1024, videoThumbnailCacheLimitBytesFor(filesDir))
    }

    @Test
    fun trimmingAfterALimitChangeOrRestoreEvictsOverBudgetEntries() {
        val filesDir = temp.newFolder("files-trim")
        val dir = videoThumbnailCacheDir(filesDir).apply { mkdirs() }
        val oldest = File(dir, "oldest.thumb")
        val newest = File(dir, "newest.thumb")
        // Sparse files: 2 x 30 MB exceeds the 50 MB lower bound without writing 60 MB to disk.
        RandomAccessFile(oldest, "rw").use { it.setLength(30L * 1024 * 1024) }
        RandomAccessFile(newest, "rw").use { it.setLength(30L * 1024 * 1024) }
        oldest.setLastModified(1_000_000L)
        newest.setLastModified(2_000_000L)
        assertEquals(60L * 1024 * 1024, videoThumbnailCacheBytes(dir))

        assertEquals(1, trimVideoThumbnailCache(filesDir, 50))
        assertFalse(oldest.exists())
        assertTrue(newest.exists())
        assertEquals(30L * 1024 * 1024, videoThumbnailCacheBytes(dir))
        // Already inside the restored budget: a second pass leaves it alone.
        assertEquals(0, trimVideoThumbnailCache(filesDir, 50))
    }

}
