package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.R
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * "Fix capture date" reports what the disk did (D079).
 *
 * The action used to patch the row whether or not the EXIF write landed, which showed a date
 * the file did not have. These pin the three outcomes: written, refused, and no editor at all.
 */
class FixTakenAtTest {
    @get:Rule
    val temp = TemporaryFolder()

    private class FakeEditor(private val writes: Boolean) : ImageFileEditor {
        val written = mutableListOf<File>()
        override fun rotateInPlace(file: File, degreesClockwise: Int) = false
        override fun resizeInPlace(file: File, maxWidth: Int, maxHeight: Int) = false
        override fun writeTakenAt(file: File, takenAtEpochMs: Long): Boolean {
            written.add(file)
            return writes
        }
    }

    private fun item(path: String, kind: MediaKind = MediaKind.Image, takenAt: Long? = null): MediaItem {
        val file = File(path)
        return MediaItem(
            id = normalizeAbsolutePath(path),
            displayName = file.name,
            folderPath = normalizeAbsolutePath(file.parent ?: path),
            mime = "image/jpeg",
            kind = kind,
            sizeBytes = 1L,
            modifiedAt = 1L,
            takenAt = takenAt,
            durationMs = null,
            mediaStoreId = null,
            underNomedia = false,
        )
    }

    private fun snapshotOf(items: List<MediaItem>): IndexSnapshot = IndexSnapshot(
        generation = 1L,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = AccessLevel.AllFiles,
        complete = true,
        scannedAt = 1L,
    )

    @Test
    fun stampsTheChosenInstantAndPatchesTheRow() {
        val primary = temp.newFolder("primary")
        val path = File(File(primary, "DCIM"), "a.jpg").apply { parentFile?.mkdirs() }.absolutePath
        val editor = FakeEditor(writes = true)
        val executor = FileMediaChangeExecutor(primary.absolutePath, imageEditor = editor)
        val chosen = 1_700_000_040_000L

        val (result, effect) = executor.apply(
            MediaChange.FixTakenAt(listOf(path), chosen),
            snapshotOf(listOf(item(path, takenAt = 1L))),
        )

        assertTrue(result.ok)
        assertEquals(listOf(File(path)), editor.written)
        val upserted = effect?.upserted.orEmpty()
        assertEquals(1, upserted.size)
        assertEquals(chosen, upserted.first().takenAt)
    }

    @Test
    fun aRefusedWriteIsAFailureAndLeavesTheRowAlone() {
        val primary = temp.newFolder("primary")
        val path = File(primary, "b.jpg").absolutePath
        val executor = FileMediaChangeExecutor(
            primary.absolutePath,
            imageEditor = FakeEditor(writes = false),
        )

        val (result, effect) = executor.apply(
            MediaChange.FixTakenAt(listOf(path), 1_700_000_040_000L),
            snapshotOf(listOf(item(path, takenAt = 42L))),
        )

        assertFalse(result.ok)
        assertNotNull(result.messageRes)
        assertTrue(effect?.upserted.orEmpty().isEmpty())
    }

    @Test
    fun noEditorAndAVideoBothCountAsFailures() {        val primary = temp.newFolder("primary")
        val still = File(primary, "c.jpg").absolutePath
        val video = File(primary, "d.mp4").absolutePath
        val executor = FileMediaChangeExecutor(primary.absolutePath, imageEditor = null)

        val (result, _) = executor.apply(
            MediaChange.FixTakenAt(listOf(still, video), 1_700_000_040_000L),
            snapshotOf(
                listOf(
                    item(still),
                    item(video, kind = MediaKind.Video),
                ),
            ),
        )

        assertFalse(result.ok)
        // Nothing was written, so the whole change reports "couldn't fix the capture date".
        assertEquals(R.string.error_taken_failed, result.messageRes)
    }

    @Test
    fun alsoStampsTheModifiedTimeOnlyWhenAsked() {
        val primary = temp.newFolder("primary")
        val path = File(File(primary, "DCIM"), "e.jpg").apply {
            parentFile?.mkdirs()
            writeText("x")
        }.absolutePath
        val chosen = 1_700_000_040_000L
        val executor = FileMediaChangeExecutor(primary.absolutePath, imageEditor = FakeEditor(true))
        val before = snapshotOf(listOf(item(path, takenAt = 1L)))

        val (_, untouched) = executor.apply(MediaChange.FixTakenAt(listOf(path), chosen), before)
        assertEquals(1L, untouched?.upserted?.first()?.modifiedAt)

        val (result, moved) = executor.apply(
            MediaChange.FixTakenAt(listOf(path), chosen, setModifiedTime = true),
            before,
        )
        assertTrue(result.ok)
        // The row follows the file, so a grid sorting by date modified moves the photo too.
        assertEquals(chosen, moved?.upserted?.first()?.modifiedAt)
        assertEquals(chosen, File(path).lastModified())
    }
}
