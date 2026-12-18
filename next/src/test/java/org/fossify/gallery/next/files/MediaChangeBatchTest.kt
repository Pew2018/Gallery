package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MediaChangeBatchTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun replaceMoveKeepsBothIncomingFiles() {
        val primary = temp.newFolder("primary")
        val srcA = File(primary, "srcA").also { it.mkdirs() }
        val srcB = File(primary, "srcB").also { it.mkdirs() }
        val dest = File(primary, "dest").also { it.mkdirs() }
        val a = File(srcA, "IMG.jpg").also { it.writeText("A") }
        val b = File(srcB, "IMG.jpg").also { it.writeText("B") }
        val old = File(dest, "IMG.jpg").also { it.writeText("OLD") }
        val ids = listOf(a, b, old).map { normalizeAbsolutePath(it.absolutePath) }
        val snapshot = snapshot(ids.map { media(it) })
        val executor = FileMediaChangeExecutor(normalizeAbsolutePath(primary.absolutePath))
        val (result, _) = executor.apply(
            MediaChange.Move(
                paths = listOf(ids[0], ids[1]),
                destinationFolder = normalizeAbsolutePath(dest.absolutePath),
                conflicts = ConflictPolicy.Replace,
            ),
            snapshot,
        )
        assertTrue(result.ok)
        assertFalse(a.exists())
        assertFalse(b.exists())
        val files = dest.listFiles()!!.filter { it.isFile && !it.name.startsWith(".") }
        assertEquals(setOf("A", "B"), files.map { it.readText() }.toSet())
        assertEquals(1, result.renamedCount)
        assertTrue(files.any { it.name == "IMG.jpg" })
        assertTrue(files.none { it.readText() == "OLD" })
    }

    @Test
    fun replaceCopyWritesTheNewBytesUnderTheOriginalName() {
        val primary = temp.newFolder("primary")
        val src = File(primary, "src").also { it.mkdirs() }
        val dest = File(primary, "dest").also { it.mkdirs() }
        val incoming = File(src, "IMG.jpg").also { it.writeText("NEW") }
        File(dest, "IMG.jpg").writeText("OLD")
        val snapshot = snapshot(emptyList())
        val executor = FileMediaChangeExecutor(normalizeAbsolutePath(primary.absolutePath))
        val (result, _) = executor.apply(
            MediaChange.Copy(
                paths = listOf(normalizeAbsolutePath(incoming.absolutePath)),
                destinationFolder = normalizeAbsolutePath(dest.absolutePath),
                conflicts = ConflictPolicy.Replace,
            ),
            snapshot,
        )
        assertTrue(result.ok)
        assertEquals("NEW", incoming.readText())
        val files = dest.listFiles()!!.filter { it.isFile && !it.name.startsWith(".") }
        assertEquals(listOf("IMG.jpg"), files.map { it.name })
        assertEquals("NEW", files.single().readText())
        assertEquals(0, result.renamedCount)
    }

    @Test
    fun moveAndCopyKeepNestedSameNames() {
        val primary = temp.newFolder("primary")
        val parent = File(primary, "Albums").also { it.mkdirs() }
        val album = File(parent, "Trip").also { it.mkdirs() }
        File(album, "top.jpg").writeText("top")
        File(album, "Day1").mkdirs()
        File(album, "Day2").mkdirs()
        File(album, "Day1/a.jpg").writeText("one")
        File(album, "Day2/a.jpg").writeText("two")
        val destParent = File(primary, "Elsewhere").also { it.mkdirs() }
        val items = listOf(
            media(normalizeAbsolutePath(File(album, "top.jpg").absolutePath)),
            media(normalizeAbsolutePath(File(album, "Day1/a.jpg").absolutePath)),
            media(normalizeAbsolutePath(File(album, "Day2/a.jpg").absolutePath)),
        )
        val snapshot = snapshot(items)
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val executor = FileMediaChangeExecutor(primaryPath)
        val source = normalizeAbsolutePath(album.absolutePath)
        val (moved, effect) = executor.apply(
            MediaChange.MoveFolder(source, normalizeAbsolutePath(destParent.absolutePath)),
            snapshot,
        )
        assertTrue(moved.ok)
        val movedRoot = File(destParent, "Trip")
        assertEquals("top", File(movedRoot, "top.jpg").readText())
        assertEquals("one", File(movedRoot, "Day1/a.jpg").readText())
        assertEquals("two", File(movedRoot, "Day2/a.jpg").readText())
        assertFalse(album.exists())
        assertTrue(effect!!.pathRemap.containsKey(source))
        val nested = items[1].id
        assertTrue(effect.pathRemap.containsKey(nested))
        assertTrue(effect.pathRemap.getValue(nested).endsWith("/Trip/Day1/a.jpg"))

        val user = FileFolderUserStore(temp.newFolder("user"))
        user.setHidden(listOf(nested), hidden = true)
        user.remapPaths(effect.pathRemap)
        assertTrue(user.isHidden(effect.pathRemap.getValue(nested)))

        val favorites = FileFavoriteStore(temp.newFolder("fav"))
        favorites.setFile(nested, true)
        favorites.remapPaths(effect.pathRemap)
        assertTrue(favorites.isFileFavorite(effect.pathRemap.getValue(nested)))

        val copySource = movedRoot
        val copyParent = File(primary, "Copies").also { it.mkdirs() }
        val copyItems = listOf(
            media(normalizeAbsolutePath(File(copySource, "top.jpg").absolutePath)),
            media(normalizeAbsolutePath(File(copySource, "Day1/a.jpg").absolutePath)),
            media(normalizeAbsolutePath(File(copySource, "Day2/a.jpg").absolutePath)),
        )
        val (copied, _) = executor.apply(
            MediaChange.CopyFolder(
                normalizeAbsolutePath(copySource.absolutePath),
                normalizeAbsolutePath(copyParent.absolutePath),
            ),
            snapshot(copyItems),
        )
        assertTrue(copied.ok)
        assertNullMessage(copied.messageRes)
        val copiedRoot = File(copyParent, "Trip")
        assertEquals("top", File(copiedRoot, "top.jpg").readText())
        assertEquals("one", File(copiedRoot, "Day1/a.jpg").readText())
        assertEquals("two", File(copiedRoot, "Day2/a.jpg").readText())
        assertTrue(File(copySource, "top.jpg").isFile)
        assertTrue(File(copySource, "Day1/a.jpg").isFile)
    }

    @Test
    fun moveIntoAnExistingAlbumFails() {
        val primary = temp.newFolder("primary")
        val parent = File(primary, "Albums").also { it.mkdirs() }
        val album = File(parent, "Trip").also { it.mkdirs() }
        File(album, "a.jpg").writeText("a")
        val destParent = File(primary, "Elsewhere").also { it.mkdirs() }
        File(destParent, "Trip").mkdirs()
        val id = normalizeAbsolutePath(File(album, "a.jpg").absolutePath)
        val (result, effect) = FileMediaChangeExecutor(normalizeAbsolutePath(primary.absolutePath)).apply(
            MediaChange.MoveFolder(
                normalizeAbsolutePath(album.absolutePath),
                normalizeAbsolutePath(destParent.absolutePath),
            ),
            snapshot(listOf(media(id))),
        )
        assertFalse(result.ok)
        assertEquals(org.fossify.gallery.next.R.string.error_dest_exists, result.messageRes)
        assertEquals(null, effect)
        assertTrue(File(album, "a.jpg").isFile)
    }

    private fun assertNullMessage(messageRes: Int?) {
        assertEquals(null, messageRes)
    }

    private fun snapshot(items: List<MediaItem>) = IndexSnapshot(
        generation = 1L,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = AccessLevel.AllFiles,
        complete = true,
        scannedAt = 1L,
    )

    private fun media(id: String) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = id.substringBeforeLast('/'),
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1,
        modifiedAt = 1,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
