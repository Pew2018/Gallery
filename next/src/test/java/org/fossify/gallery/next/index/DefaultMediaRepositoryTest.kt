package org.fossify.gallery.next.index

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultMediaRepositoryTest {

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
