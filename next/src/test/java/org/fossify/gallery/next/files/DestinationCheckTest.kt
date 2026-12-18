package org.fossify.gallery.next.files

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DestinationCheckTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("dest-check").toFile()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun dir(name: String): File = File(root, name).apply { mkdirs() }

    @Test
    fun missingDestinationIsReportedAndNotCreated() {
        val missing = "${root.absolutePath}/Pictrues"
        val check = validateDestination(missing, listOf("${root.absolutePath}/a.jpg"), move = false)
        assertEquals(DestinationProblem.Missing, check.problem)
        assertFalse(check.ok)
        // The whole point: validating must never invent the folder.
        assertFalse(File(missing).exists())
    }

    @Test
    fun fileIsNotADirectory() {
        val file = File(root, "photo.jpg").apply { writeText("x") }
        val check = validateDestination(file.absolutePath, emptyList(), move = false)
        assertEquals(DestinationProblem.NotDirectory, check.problem)
    }

    @Test
    fun movingIntoItsOwnSubfolderIsRefused() {
        val source = dir("Album")
        val child = File(source, "Inner").apply { mkdirs() }
        val check = validateDestination(child.absolutePath, listOf(source.absolutePath), move = true)
        assertEquals(DestinationProblem.Descendant, check.problem)
    }

    @Test
    fun moveIntoTheSameParentIsRefusedButCopyIsAllowed() {
        val folder = dir("Camera")
        val source = File(folder, "a.jpg").apply { writeText("x") }
        assertEquals(
            DestinationProblem.SameParent,
            validateDestination(folder.absolutePath, listOf(source.absolutePath), move = true).problem,
        )
        assertTrue(
            validateDestination(folder.absolutePath, listOf(source.absolutePath), move = false).ok,
        )
    }

    @Test
    fun recycleBinCannotBeADestination() {
        val recycle = dir("recycle")
        val target = File(recycle, "2026").apply { mkdirs() }
        val check = validateDestination(
            target.absolutePath,
            listOf("${root.absolutePath}/x.jpg"),
            move = false,
            recycleRoot = recycle.absolutePath,
        )
        assertEquals(DestinationProblem.InRecycle, check.problem)
    }

    @Test
    fun lowSpaceIsReportedWithNumbers() {
        val target = dir("Target")
        val check = validateDestination(
            target.absolutePath,
            listOf("${root.absolutePath}/x.jpg"),
            move = false,
            neededBytes = Long.MAX_VALUE,
        )
        assertEquals(DestinationProblem.LowSpace, check.problem)
        assertTrue(check.freeBytes >= 0L)
    }

    @Test
    fun volumeRootKeepsStorageAndEmulatedSegments() {
        assertEquals("/storage/emulated/0", volumeRootOf("/storage/emulated/0/DCIM/Camera/a.jpg"))
        assertEquals("/sdcard", volumeRootOf("/sdcard/x"))
        // Same volume, different folders: a move between them is a rename, not a copy.
        assertEquals(
            volumeRootOf("/storage/emulated/0/DCIM/a.jpg"),
            volumeRootOf("/storage/emulated/0/Pictures/b.jpg"),
        )
        assertEquals("/mnt/media_rw/ABCD-1234", volumeRootOf("/mnt/media_rw/ABCD-1234/DCIM/a.jpg"))
    }

    @Test
    fun sdCardDcimAndPicturesAreTheSameVolume() {
        val dcim = "/storage/ABCD-1234/DCIM/Camera/a.jpg"
        val pictures = "/storage/ABCD-1234/Pictures/b.jpg"
        assertEquals("/storage/ABCD-1234", volumeRootOf(dcim))
        assertEquals(volumeRootOf(dcim), volumeRootOf(pictures))
        val parent = dir("Volume")
        val source = File(parent, "a.jpg").apply { writeText("x") }
        val target = dir("Volume/Dest")
        assertTrue(
            validateDestination(target.absolutePath, listOf(source.absolutePath), move = true).ok,
        )
    }

    @Test
    fun descendantCheckIsInclusive() {
        assertTrue(isDescendantPath("/a/b/c", "/a/b"))
        assertTrue(isDescendantPath("/a/b", "/a/b"))
        assertFalse(isDescendantPath("/a/bc", "/a/b"))
    }

    @Test
    fun createFolderValidatesTheName() {
        val parent = dir("Parent").absolutePath
        assertEquals(CreateFolderResult.EmptyName, createFolder(parent, "  "))
        assertEquals(CreateFolderResult.InvalidName, createFolder(parent, "a/b"))
        assertEquals(CreateFolderResult.InvalidName, createFolder(parent, ".."))
        val created = createFolder(parent, "Trip")
        assertTrue(created is CreateFolderResult.Created)
        val createdPath = (created as CreateFolderResult.Created).path
        assertTrue(File(createdPath).isDirectory)
        assertEquals(CreateFolderResult.AlreadyExists, createFolder(parent, "Trip"))
    }

    @Test
    fun conflictPolicyDefaultsToRenameAndResolvesTargets() {
        val folder = dir("Dest")
        val existing = File(folder, "a.jpg").apply { writeText("old") }
        val desired = File(folder, "a.jpg")
        // Rename keeps both: the incoming file gets a numbered name.
        assertEquals("a (1).jpg", resolveTarget(desired, ConflictPolicy.Rename)?.name)
        assertEquals(null, resolveTarget(desired, ConflictPolicy.Skip))
        assertEquals(existing, resolveTarget(desired, ConflictPolicy.Replace))
        assertEquals(
            DestinationProblem.None,
            validateDestination(folder.absolutePath, listOf("${root.absolutePath}/x.jpg"), move = false).problem,
        )
    }

    @Test
    fun findConflictsListsOnlyExistingNames() {
        val folder = dir("Names")
        File(folder, "a.jpg").writeText("x")
        val names = findConflicts(folder, listOf("a.jpg", "b.jpg"))
        assertEquals(listOf("a.jpg"), names)
    }
}
