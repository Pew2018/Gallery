package org.fossify.gallery.next.index

import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.media.ExternalMediaNotice
import org.fossify.gallery.next.media.MediaStoreChangeQuery
import org.fossify.gallery.next.media.MediaStoreRow
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMediaRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun temporaryPrimary(): File = temporaryFolder.newFolder("primary")


    @Test
    fun expiredScanResultIsDiscarded() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val releaseFirst = Channel<Unit>(capacity = 1)

        var calls = 0
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) {
                    releaseFirst.receive()
                    snapshot(generation, folderName = "stale", access = access.level)
                } else {
                    snapshot(generation, folderName = "fresh", access = access.level)
                }
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        repository.refresh()
        scope.advanceUntilIdle()

        releaseFirst.trySend(Unit)
        scope.advanceUntilIdle()

        assertEquals("fresh", repository.snapshot.value.folders.single().name)
        assertEquals(2L, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun laterCancelledScanDoesNotReplaceCompletedEarlierSnapshot() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val secondGate = Channel<Unit>(capacity = 1)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) {
                    snapshot(generation, folderName = "kept", access = access.level)
                } else {
                    secondGate.receive()
                    snapshot(generation, folderName = "should-not-appear", access = access.level)
                }
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals("kept", repository.snapshot.value.folders.single().name)
        val keptGeneration = repository.snapshot.value.generation

        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        repository.cancel()
        secondGate.trySend(Unit)
        scope.advanceUntilIdle()

        assertEquals("kept", repository.snapshot.value.folders.single().name)
        assertEquals(keptGeneration, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun hydrateShowsCacheThenRefreshKeepsItUntilNewScanCompletes() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        cache.write(snapshot(generation = 7L, folderName = "cached", access = AccessLevel.Media))
        val gate = Channel<Unit>(capacity = 1)

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                gate.receive()
                snapshot(generation, folderName = "new", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
        )

        repository.hydrate(access)
        assertEquals("cached", repository.snapshot.value.folders.single().name)
        assertEquals(7L, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)

        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)
        assertEquals("cached", repository.snapshot.value.folders.single().name)

        gate.trySend(Unit)
        scope.advanceUntilIdle()
        assertEquals("new", repository.snapshot.value.folders.single().name)
        assertEquals(8L, repository.snapshot.value.generation)
        assertEquals("new", cache.read()!!.folders.single().name)
    }

    @Test
    fun applyChangePublishesPatchedSnapshotAndBumpsGeneration() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val primary = temporaryPrimary()
        val dcim = java.io.File(primary, "DCIM").also { it.mkdirs() }
        val file = java.io.File(dcim, "a.jpg").also { it.writeText("img") }
        val item = MediaItem(
            id = org.fossify.gallery.next.index.normalizeAbsolutePath(file.absolutePath),
            displayName = "a.jpg",
            folderPath = org.fossify.gallery.next.index.normalizeAbsolutePath(dcim.absolutePath),
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = file.length(),
            modifiedAt = 1L,
            takenAt = null,
            durationMs = null,
            mediaStoreId = null,
            underNomedia = false,
        )
        val initial = IndexSnapshot(
            generation = 1L,
            folders = aggregateFolders(listOf(item)),
            items = listOf(item),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val cache = MemorySnapshotCache()
        cache.write(initial)
        val executor = org.fossify.gallery.next.files.FileMediaChangeExecutor(
            primaryStorage = org.fossify.gallery.next.index.normalizeAbsolutePath(primary.absolutePath),
        )
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> initial.copy(generation = generation) },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeExecutor = executor,
        )
        repository.hydrate(access)
        assertEquals(1, repository.snapshot.value.items.size)

        val result = repository.applyChange(
            org.fossify.gallery.next.files.MediaChange.DeleteToRecycle(listOf(item.id)),
        )
        assertTrue(result.ok)
        assertFalse(file.exists())
        assertEquals(2L, repository.snapshot.value.generation)
        assertTrue(
            repository.snapshot.value.items.all {
                org.fossify.gallery.next.files.isUnderRecycle(
                    it.id,
                    org.fossify.gallery.next.files.recycleRoot(
                        org.fossify.gallery.next.index.normalizeAbsolutePath(primary.absolutePath),
                    ),
                )
            },
        )
        assertEquals(2L, cache.read()!!.generation)
    }

    @Test
    fun hydrateRejectsRicherCachedAccess() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        cache.write(snapshot(generation = 3L, folderName = "secret", access = AccessLevel.AllFiles))

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> snapshot(generation, folderName = "media", access = access.level) },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
        )

        repository.hydrate(access)
        assertTrue(repository.snapshot.value.folders.isEmpty())
    }

    @Test
    fun hydrateDoesNotOverwriteAPublishedScan() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        cache.write(snapshot(generation = 9L, folderName = "stale-cache", access = AccessLevel.Media))

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> snapshot(generation, folderName = "live", access = access.level) },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals("live", repository.snapshot.value.folders.single().name)

        // A hydrate that arrives late must not roll the visible rows back to the cache.
        repository.hydrate(access)
        assertEquals("live", repository.snapshot.value.folders.single().name)
    }

    /**
     * The cold-start stall: a refresh that lands mid-scan used to cancel the scan, and the
     * 1 s MediaStore debounce turned that into a loop where nothing ever published.
     */
    @Test
    fun refreshDuringScanRunsOneFollowUpPassInsteadOfCancellingIt() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val firstGate = Channel<Unit>(capacity = 1)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) firstGate.receive()
                snapshot(generation, folderName = "pass-$calls", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        // Three notifications while the first pass is still running.
        repository.refresh()
        repository.refresh()
        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals(1, calls)

        firstGate.trySend(Unit)
        scope.advanceUntilIdle()

        // One coalesced follow-up pass, not one per notification, and never a cancel.
        assertEquals(2, calls)
        assertEquals("pass-2", repository.snapshot.value.folders.single().name)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun failedScanKeepsPreviousSnapshotAndStopsScanning() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) throw IllegalStateException("cursor window full")
                snapshot(generation, folderName = "recovered", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        // A failed scan must not escape the worker (it used to take the process down) and
        // must not leave the page stuck on the load gate.
        assertFalse(repository.isScanning.value)
        assertFalse(repository.snapshot.value.isPublished())

        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals("recovered", repository.snapshot.value.folders.single().name)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun externalChangeDuringScanShowsTheRowWithoutTouchingGenerationOrCache() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        val gate = Channel<Unit>(capacity = 1)
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(mediaRow("/sdcard/Camera/new.jpg", id = 9L, modifiedAt = 5_000L, takenAt = 5L))
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls > 1) gate.receive()
                snapshot(generation, folderName = "kept", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeQuery = query,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        val generation = repository.snapshot.value.generation
        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)
        assertEquals(2, calls)

        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(9L)))
        scope.advanceUntilIdle()

        assertEquals(generation, repository.snapshot.value.generation)
        assertEquals(2, calls)
        assertTrue(repository.isScanning.value)
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })
        assertTrue(cache.read()!!.items.none { it.id == "/sdcard/Camera/new.jpg" })

        gate.trySend(Unit)
        scope.advanceUntilIdle()
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })
        assertEquals(5L, repository.snapshot.value.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt)
        assertTrue(cache.read()!!.items.none { it.id == "/sdcard/Camera/new.jpg" })
    }

    @Test
    fun laterScanReplacesTheCapturedRowWithItsOwn() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(mediaRow("/sdcard/Camera/new.jpg", id = 9L, modifiedAt = 5_000L, takenAt = 5L))
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) {
                    snapshot(generation, folderName = "kept", access = access.level)
                } else {
                    val base = snapshot(generation, folderName = "kept", access = access.level)
                    val confirmed = base.items.single().copy(
                        id = "/sdcard/Camera/new.jpg",
                        displayName = "new.jpg",
                        folderPath = "/sdcard/Camera",
                        takenAt = 99L,
                        modifiedAt = 9_000L,
                        mediaStoreId = 9L,
                    )
                    val items = base.items + confirmed
                    base.copy(items = items, folders = aggregateFolders(items))
                }
            },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeQuery = query,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(9L)))
        scope.advanceUntilIdle()
        assertEquals(5L, repository.snapshot.value.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt)

        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals(99L, repository.snapshot.value.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt)
        assertEquals(99L, cache.read()!!.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt)
    }

    @Test
    fun scanStartedAfterCaptureDropsARowItDoesNotContain() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(mediaRow("/sdcard/Camera/gone.jpg", id = 4L))
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                snapshot(generation, folderName = "kept", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
            changeQuery = query,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(4L)))
        scope.advanceUntilIdle()
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/gone.jpg" })

        repository.refresh()
        scope.advanceUntilIdle()
        assertEquals(2, calls)
        assertTrue(repository.snapshot.value.items.none { it.id == "/sdcard/Camera/gone.jpg" })
    }

    @Test
    fun patchPersistsWithoutAnUnrelatedCapturedRow() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val primary = temporaryPrimary()
        val dcim = java.io.File(primary, "DCIM").also { it.mkdirs() }
        val file = java.io.File(dcim, "a.jpg").also { it.writeText("img") }
        val item = MediaItem(
            id = normalizeAbsolutePath(file.absolutePath),
            displayName = "a.jpg",
            folderPath = normalizeAbsolutePath(dcim.absolutePath),
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = file.length(),
            modifiedAt = 1L,
            takenAt = null,
            durationMs = null,
            mediaStoreId = null,
            underNomedia = false,
        )
        val initial = IndexSnapshot(
            generation = 1L,
            folders = aggregateFolders(listOf(item)),
            items = listOf(item),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val cache = MemorySnapshotCache()
        cache.write(initial)
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(mediaRow("/sdcard/Camera/new.jpg", id = 9L, modifiedAt = 8_000L))
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> initial.copy(generation = generation) },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeExecutor = org.fossify.gallery.next.files.FileMediaChangeExecutor(
                primaryStorage = normalizeAbsolutePath(primary.absolutePath),
            ),
            changeQuery = query,
        )
        repository.hydrate(access)
        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(9L)))
        scope.advanceUntilIdle()

        val result = repository.applyChange(
            org.fossify.gallery.next.files.MediaChange.DeleteToRecycle(listOf(item.id)),
        )
        assertTrue(result.ok)
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })
        assertTrue(repository.snapshot.value.items.none { it.id == item.id })
        assertTrue(cache.read()!!.items.none { it.id == "/sdcard/Camera/new.jpg" })
    }

    @Test
    fun excludedPrefixIsNotInserted() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val users = FileFolderUserStore(temporaryFolder.newFolder("user"))
        users.setExcluded(listOf("/sdcard/Private"), excluded = true)
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(
            mediaRow("/sdcard/Private/secret.jpg", id = 1L),
            mediaRow("/sdcard/DCIM/new.jpg", id = 2L, modifiedAt = 50L),
        )
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> snapshot(generation, folderName = "kept", access = access.level) },
            scope = scope,
            dispatcher = dispatcher,
            changeQuery = query,
            folderUserStore = users,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(1L, 2L)))
        scope.advanceUntilIdle()

        val ids = repository.snapshot.value.items.map { it.id }
        assertTrue("/sdcard/DCIM/new.jpg" in ids)
        assertTrue(ids.none { it.startsWith("/sdcard/Private") })
    }

    private fun mediaRow(
        path: String,
        id: Long,
        modifiedAt: Long = 5_000L,
        takenAt: Long? = null,
    ) = MediaStoreRow(
        absolutePath = path,
        displayName = path.substringAfterLast('/'),
        mime = "image/jpeg",
        sizeBytes = 10L,
        modifiedAt = modifiedAt,
        takenAt = takenAt,
        durationMs = null,
        mediaStoreId = id,
    )

    private fun snapshot(generation: Long, folderName: String, access: AccessLevel): IndexSnapshot {
        val folderPath = "/sdcard/$folderName"
        val item = MediaItem(
            id = "$folderPath/a.jpg",
            displayName = "a.jpg",
            folderPath = folderPath,
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = 1L,
            modifiedAt = 1L,
            takenAt = null,
            durationMs = null,
            mediaStoreId = 1L,
            underNomedia = false,
        )
        return IndexSnapshot(
            generation = generation,
            folders = aggregateFolders(listOf(item)),
            items = listOf(item),
            accessLevel = access,
            complete = true,
            scannedAt = 1L,
        )
    }
}

private class FakeMediaStoreChangeQuery : MediaStoreChangeQuery {
    var images: List<MediaStoreRow> = emptyList()

    override fun queryImagesByIds(ids: List<Long>): List<MediaStoreRow> =
        images.filter { it.mediaStoreId in ids }

    override fun queryVideosByIds(ids: List<Long>): List<MediaStoreRow> = emptyList()

    override fun queryImagesAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> = emptyList()

    override fun queryVideosAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> = emptyList()
}
