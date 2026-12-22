package org.fossify.gallery.next.index

import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.fossify.gallery.next.files.FileMediaChangeExecutor
import org.fossify.gallery.next.files.MediaChange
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

    @Test
    fun applyChangeKeepsPhotosAScanPublishedDuringTheExecutor() {
        val pool = Executors.newFixedThreadPool(2).asCoroutineDispatcher()
        val scope = CoroutineScope(pool + SupervisorJob())
        val scanEntered = CountDownLatch(1)
        val releaseScan = CountDownLatch(1)
        val executorEntered = CountDownLatch(1)
        val releaseExecutor = CountDownLatch(1)
        try {
            val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
            val primary = temporaryPrimary()
            val dcim = File(primary, "DCIM").also { it.mkdirs() }
            val file = File(dcim, "a.jpg").also { it.writeText("img") }
            val id = normalizeAbsolutePath(file.absolutePath)
            val folder = normalizeAbsolutePath(dcim.absolutePath)
            val item = MediaItem(
                id = id,
                displayName = "a.jpg",
                folderPath = folder,
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = file.length(),
                modifiedAt = 1L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = null,
                underNomedia = false,
            )
            val freshId = "$folder/fresh.jpg"
            val fresh = item.copy(id = freshId, displayName = "fresh.jpg")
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
            var calls = 0
            val repository = DefaultMediaRepository(
                accessReader = { access },
                scanner = { _, generation ->
                    calls += 1
                    if (calls == 1) {
                        scanEntered.countDown()
                        check(releaseScan.await(5, TimeUnit.SECONDS))
                    }
                    val items = listOf(item, fresh)
                    IndexSnapshot(
                        generation = generation,
                        folders = aggregateFolders(items),
                        items = items,
                        accessLevel = AccessLevel.AllFiles,
                        complete = true,
                        scannedAt = 2L,
                    )
                },
                scope = scope,
                dispatcher = pool,
                cache = cache,
                changeExecutor = FileMediaChangeExecutor(
                    primaryStorage = normalizeAbsolutePath(primary.absolutePath),
                    beforeApply = {
                        executorEntered.countDown()
                        check(releaseExecutor.await(5, TimeUnit.SECONDS))
                    },
                ),
            )
            runBlocking { repository.hydrate(access) }
            repository.refresh()
            assertTrue(scanEntered.await(5, TimeUnit.SECONDS))
            val apply = scope.async {
                repository.applyChange(MediaChange.DeletePermanently(listOf(id)))
            }
            assertTrue(executorEntered.await(5, TimeUnit.SECONDS))
            releaseScan.countDown()
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val snap = repository.snapshot.value
                if (snap.items.any { it.id == freshId } && !repository.isScanning.value) break
                Thread.sleep(20)
            }
            assertTrue(repository.snapshot.value.items.any { it.id == freshId })
            assertFalse(repository.isScanning.value)
            releaseExecutor.countDown()
            val result = runBlocking { withTimeout(5_000) { apply.await() } }
            assertTrue(result.ok)
            val ids = repository.snapshot.value.items.map { it.id }
            assertTrue(freshId in ids)
            assertTrue(id !in ids)
            assertFalse(file.exists())
        } finally {
            releaseScan.countDown()
            releaseExecutor.countDown()
            scope.cancel()
            pool.close()
        }
    }

    @Test
    fun coldStartCatchUpNewMediaShowsRowsAddedAfterTheCachedScan() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        cache.write(
            snapshot(
                generation = 7L,
                folderName = "cached",
                access = AccessLevel.AllFiles,
                scannedAt = 100_000L,
            ),
        )
        val query = FakeMediaStoreChangeQuery()
        query.imagesAddedSince = listOf(
            mediaRow("/sdcard/Camera/new.jpg", id = 9L, modifiedAt = 50_000L, takenAt = 42L),
        )
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> snapshot(generation, folderName = "unused", access = access.level) },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeQuery = query,
        )
        repository.hydrate(access)
        assertTrue(repository.snapshot.value.items.none { it.id == "/sdcard/Camera/new.jpg" })

        repository.catchUpNewMedia()

        val shown = repository.snapshot.value
        assertEquals(7L, shown.generation)
        val fresh = shown.items.single { it.id == "/sdcard/Camera/new.jpg" }
        assertEquals(42L, fresh.takenAt)
        assertEquals(9L, fresh.mediaStoreId)
        assertEquals(98L, query.lastAddedSinceSec)
        assertEquals(200, query.lastLimit)
        assertEquals(1, shown.folders.single { it.path == "/sdcard/Camera" }.count)
        assertTrue(cache.read()!!.items.none { it.id == "/sdcard/Camera/new.jpg" })
    }

    @Test
    fun coldStartCatchUpRowIsReplacedByTheFollowingScan() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val cache = MemorySnapshotCache()
        cache.write(
            snapshot(
                generation = 3L,
                folderName = "cached",
                access = AccessLevel.AllFiles,
                scannedAt = 100_000L,
            ),
        )
        val query = FakeMediaStoreChangeQuery()
        query.imagesAddedSince = listOf(
            mediaRow("/sdcard/Camera/new.jpg", id = 9L, modifiedAt = 50_000L, takenAt = 42L),
        )
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                val base = snapshot(generation, folderName = "cached", access = access.level)
                val confirmed = base.items.single().copy(
                    id = "/sdcard/Camera/new.jpg",
                    displayName = "new.jpg",
                    folderPath = "/sdcard/Camera",
                    takenAt = 99L,
                    modifiedAt = 90_000L,
                    mediaStoreId = 9L,
                )
                val items = base.items + confirmed
                base.copy(items = items, folders = aggregateFolders(items))
            },
            scope = scope,
            dispatcher = dispatcher,
            cache = cache,
            changeQuery = query,
        )
        repository.hydrate(access)
        repository.catchUpNewMedia()
        assertEquals(
            42L,
            repository.snapshot.value.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt,
        )

        repository.refresh()
        scope.advanceUntilIdle()

        assertEquals(
            99L,
            repository.snapshot.value.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt,
        )
        assertEquals(
            99L,
            cache.read()!!.items.single { it.id == "/sdcard/Camera/new.jpg" }.takenAt,
        )
    }

    @Test
    fun coldStartCatchUpNewMediaSkipsWhenSnapshotIsNotPublished() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = false)
        val query = FakeMediaStoreChangeQuery()
        query.imagesAddedSince = listOf(mediaRow("/sdcard/Camera/new.jpg", id = 9L))
        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation -> snapshot(generation, folderName = "unused", access = access.level) },
            scope = scope,
            dispatcher = dispatcher,
            changeQuery = query,
        )
        repository.hydrate(access)

        repository.catchUpNewMedia()

        assertTrue(repository.snapshot.value.items.isEmpty())
        assertTrue(query.lastAddedSinceSec == null)
    }

    @Test
    fun supersededPassIsShownBeforeTheFollowUpReplacesIt() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val firstGate = Channel<Unit>(capacity = 1)
        val secondGate = Channel<Unit>(capacity = 1)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) firstGate.receive() else secondGate.receive()
                snapshot(generation, folderName = "pass-$calls", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refresh()
        scope.advanceUntilIdle()
        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        firstGate.trySend(Unit)
        scope.advanceUntilIdle()

        // The superseded pass is visible while the armed follow-up is still running.
        assertEquals("pass-1", repository.snapshot.value.folders.single().name)
        assertEquals(1L, repository.snapshot.value.generation)
        assertTrue(repository.isScanning.value)
        assertEquals(2, calls)

        secondGate.trySend(Unit)
        scope.advanceUntilIdle()
        assertEquals("pass-2", repository.snapshot.value.folders.single().name)
        assertEquals(2L, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun contentChangeDuringScanDoesNotArmAnExtraPassWhenThePassCoversIt() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val gate = Channel<Unit>(capacity = 1)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                gate.receive()
                // This pass reads MediaStore after the notification, so its result has the row.
                val base = snapshot(generation, folderName = "kept", access = access.level)
                val fresh = base.items.single().copy(
                    id = "/sdcard/Camera/new.jpg",
                    displayName = "new.jpg",
                    folderPath = "/sdcard/Camera",
                    mediaStoreId = 9L,
                )
                val items = base.items + fresh
                base.copy(items = items, folders = aggregateFolders(items))
            },
            scope = scope,
            dispatcher = dispatcher,
        )
        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        repository.refreshFromContentChange()
        scope.advanceUntilIdle()
        assertEquals(1, calls)

        gate.trySend(Unit)
        scope.advanceUntilIdle()
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })
        assertEquals(1, calls)
        assertEquals(1L, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun contentChangeMissedByThePassArmsOneFollowUp() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        val gate = Channel<Unit>(capacity = 1)
        val query = FakeMediaStoreChangeQuery()
        query.images = listOf(mediaRow("/sdcard/Camera/new.jpg", id = 9L))
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                if (calls == 1) {
                    gate.receive()
                    snapshot(generation, folderName = "missed", access = access.level)
                } else {
                    val base = snapshot(generation, folderName = "confirmed", access = access.level)
                    val fresh = base.items.single().copy(
                        id = "/sdcard/Camera/new.jpg",
                        displayName = "new.jpg",
                        folderPath = "/sdcard/Camera",
                        mediaStoreId = 9L,
                    )
                    val items = base.items + fresh
                    base.copy(items = items, folders = aggregateFolders(items))
                }
            },
            scope = scope,
            dispatcher = dispatcher,
            changeQuery = query,
        )
        repository.refresh()
        scope.advanceUntilIdle()
        assertTrue(repository.isScanning.value)

        repository.noteExternalChange(ExternalMediaNotice(imageIds = listOf(9L)))
        scope.advanceUntilIdle()
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })

        repository.refreshFromContentChange()
        scope.advanceUntilIdle()
        assertEquals(1, calls)

        gate.trySend(Unit)
        scope.advanceUntilIdle()

        assertEquals(2, calls)
        assertEquals(2L, repository.snapshot.value.generation)
        assertTrue(repository.snapshot.value.items.any { it.id == "/sdcard/Camera/new.jpg" })
        assertFalse(repository.isScanning.value)
    }

    @Test
    fun contentChangeWhenIdleStartsAScan() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = TestScope(dispatcher)
        val access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false)
        var calls = 0

        val repository = DefaultMediaRepository(
            accessReader = { access },
            scanner = { _, generation ->
                calls += 1
                snapshot(generation, folderName = "kept", access = access.level)
            },
            scope = scope,
            dispatcher = dispatcher,
        )

        repository.refreshFromContentChange()
        scope.advanceUntilIdle()

        assertEquals(1, calls)
        assertEquals(1L, repository.snapshot.value.generation)
        assertFalse(repository.isScanning.value)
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

    private fun snapshot(
        generation: Long,
        folderName: String,
        access: AccessLevel,
        scannedAt: Long = 1L,
    ): IndexSnapshot {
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
            scannedAt = scannedAt,
        )
    }
}

private class FakeMediaStoreChangeQuery : MediaStoreChangeQuery {
    var images: List<MediaStoreRow> = emptyList()
    var imagesAddedSince: List<MediaStoreRow> = emptyList()
    var videosAddedSince: List<MediaStoreRow> = emptyList()
    var lastAddedSinceSec: Long? = null
    var lastLimit: Int? = null

    override fun queryImagesByIds(ids: List<Long>): List<MediaStoreRow> =
        images.filter { it.mediaStoreId in ids }

    override fun queryVideosByIds(ids: List<Long>): List<MediaStoreRow> = emptyList()

    override fun queryImagesAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> {
        lastAddedSinceSec = addedSinceSec
        lastLimit = limit
        return imagesAddedSince.take(limit)
    }

    override fun queryVideosAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> =
        videosAddedSince.take(limit)
}
