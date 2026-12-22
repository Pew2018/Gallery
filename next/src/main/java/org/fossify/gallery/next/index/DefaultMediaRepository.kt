package org.fossify.gallery.next.index

import org.fossify.gallery.next.R
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.files.DiskMutationEffect
import org.fossify.gallery.next.files.FileMediaChangeExecutor
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.MediaChangeResult
import org.fossify.gallery.next.files.isUnderAnyPrefix
import org.fossify.gallery.next.files.patchSnapshot
import org.fossify.gallery.next.media.ExternalMediaNotice
import org.fossify.gallery.next.media.MediaStoreChangeQuery
import org.fossify.gallery.next.media.MediaStoreRow
import org.fossify.gallery.next.media.toMediaItem
import org.fossify.gallery.next.userdata.FolderUserStore

/**
 * Runs at most one scan. Each [refresh] bumps [generation]; only a matching generation may publish.
 * The previous complete snapshot stays visible until a newer successful scan replaces it.
 * [hydrate] restores the last complete snapshot from [cache] for cold start.
 * [applyChange] is the single write entry: mutates disk, patches the snapshot, remaps user keys.
 *
 * [noteExternalChange] overlays newly notified MediaStore rows onto the visible snapshot while a
 * scan is still running. The overlay is memory-only: it does not bump [generation], cancel the
 * scan, or get written to [cache]. A later scan that already contains the path replaces the
 * overlay row. A scan that started after the row was seen, and still lacks the path, drops it.
 * [catchUpNewMedia] uses the same overlay right after [hydrate], so new media already on the
 * device at cold start shows without waiting for a notification or the full scan.
 *
 * A refresh never cancels the scan that is already running. It bumps the generation and
 * arms one follow-up pass for when that scan returns. Cancelling instead was a starvation
 * loop on a cold start: MediaStore emits change notifications while the first full scan
 * runs, the 1 s debounce fired a refresh every second, and a scan that took longer than
 * that was cancelled before it could ever publish. The UI then sat on the load gate with
 * no snapshot and no way out. When the follow-up replaces a pass that already returned, the
 * completed pass is adopted as the visible snapshot first so its work is not thrown away.
 *
 * Change notifications that arrive while a pass is in flight do not arm a follow-up up front
 * ([refreshFromContentChange]): the pass reads MediaStore after the notification. If the
 * published result still misses a notified row, one follow-up pass is armed then.
 */
class DefaultMediaRepository(
    private val accessReader: () -> AccessSnapshot,
    private val scanner: suspend (access: AccessSnapshot, generation: Long) -> IndexSnapshot,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cache: SnapshotCache = NoOpSnapshotCache,
    initialAccessLevel: AccessLevel = AccessLevel.None,
    private val changeExecutor: FileMediaChangeExecutor? = null,
    private val folderUserStore: FolderUserStore? = null,
    private val changeQuery: MediaStoreChangeQuery? = null,
) : MediaRepository {
    private var baseSnapshot = emptySnapshot(initialAccessLevel)
    private val captured = LinkedHashMap<String, CapturedMedia>()
    private val display = MutableStateFlow(baseSnapshot)
    private val scanning = MutableStateFlow(false)
    private var currentGeneration = 0L
    /** Generation of the pass inside [scanner], or [NO_PASS] when none is. */
    private var runningPassGeneration = NO_PASS
    /** The single scan worker. Null while idle. */
    private var job: Job? = null
    /** A refresh arrived while a scan was running: run one more pass after it. */
    @Volatile
    private var scanRequested = false
    /** Identifies the current worker so a superseded one cannot reset the shared flags. */
    @Volatile
    private var workerToken = 0
    /**
     * A MediaStore change notification arrived while a pass was in flight. [publishScan] checks
     * whether the published result covers it and arms one follow-up pass only when it does not.
     * Guarded by [lock].
     */
    private var contentRefreshPending = false
    /** Guards [baseSnapshot], [captured], [display], and the generation fields. Not held across IO. */
    private val lock = Any()
    private val changeMutex = Mutex()
    /**
     * Serialises cache writes. A scan and a delete patch can publish within the same
     * millisecond, and [SnapshotCache.write] is not safe for two writers (both used the same
     * temp file name).
     */
    private val persistMutex = Mutex()

    override val snapshot: StateFlow<IndexSnapshot> = display.asStateFlow()
    override val isScanning: StateFlow<Boolean> = scanning.asStateFlow()

    override suspend fun hydrate(currentAccess: AccessSnapshot) {
        withContext(dispatcher) {
            val cached = cache.read() ?: return@withContext
            if (!isIndexCacheUsable(cached, currentAccess)) {
                if (!currentAccess.level.canReadOrdinaryMedia) {
                    cache.clear()
                }
                return@withContext
            }
            // Hydrate only fills an empty state. A scan that already published is newer
            // than any cached snapshot, and overwriting it would drop rows the user is
            // looking at (the cache is read once per process, but the guard keeps a
            // late hydrate from racing the first publish).
            synchronized(lock) {
                if (baseSnapshot.isPublished()) return@synchronized
                baseSnapshot = cached
                if (cached.generation > currentGeneration) {
                    currentGeneration = cached.generation
                }
                emitDisplayLocked(scanGeneration = null)
            }
        }
    }

    override fun refresh() {
        synchronized(lock) {
            currentGeneration += 1L
            scanRequested = true
            contentRefreshPending = false
        }
        if (job?.isActive == true) return
        scanning.value = true
        val token = ++workerToken
        job = scope.launch(dispatcher) { runScans(token) }
    }

    override fun refreshFromContentChange() {
        synchronized(lock) {
            if (runningPassGeneration != NO_PASS) {
                // The pass in flight reads MediaStore after the notification; remember it so
                // publishScan can arm a follow-up only if the published result still misses it.
                contentRefreshPending = true
                return
            }
            if (scanRequested && job?.isActive == true) return
        }
        refresh()
    }

    /**
     * One worker, many passes. [scanRequested] is cleared before a pass so a refresh
     * that lands mid-scan is picked up by the next iteration instead of cancelling it.
     *
     * [token] guards the reset: a worker that a patch cancelled must not clear the flag
     * of the worker that replaced it.
     */
    private suspend fun runScans(token: Int) {
        try {
            while (true) {
                val generation = synchronized(lock) {
                    if (workerToken != token) return@synchronized -1L
                    if (!scanRequested) return@synchronized -1L
                    scanRequested = false
                    val generation = currentGeneration
                    runningPassGeneration = generation
                    generation
                }
                if (generation < 0L) break
                val access = accessReader()
                val result = try {
                    scanner(access, generation)
                } catch (cancelled: CancellationException) {
                    endPass(generation)
                    throw cancelled
                } catch (_: Throwable) {
                    // Keep the last good snapshot and let the next refresh retry. A failed
                    // scan used to escape this scope and take the process down.
                    endPass(generation)
                    continue
                }
                val published = publishScan(generation, result) ?: continue
                persistSerialized(published, access)
            }
        } finally {
            val restartToken = synchronized(lock) {
                if (workerToken != token) return@synchronized null
                endPass(generation = null)
                if (!scanRequested) {
                    job = null
                    scanning.value = false
                    null
                } else {
                    // The flag was raised again as this worker left. Run another pass
                    // instead of clearing it and looking idle.
                    workerToken += 1
                    scanning.value = true
                    workerToken
                }
            }
            if (restartToken != null) {
                job = scope.launch(dispatcher) { runScans(restartToken) }
            }
        }
    }

    override fun cancel() {
        synchronized(lock) {
            currentGeneration += 1L
            runningPassGeneration = NO_PASS
            scanRequested = false
            contentRefreshPending = false
            workerToken += 1
        }
        job?.cancel()
        job = null
        scanning.value = false
    }

    override fun noteExternalChange(notice: ExternalMediaNotice) {
        if (changeQuery == null || notice.isEmpty()) return
        scope.launch(dispatcher) {
            if (!accessReader().level.canReadOrdinaryMedia) return@launch
            val base = synchronized(lock) { baseSnapshot }
            val rows = try {
                loadChangedRows(notice, base)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                return@launch
            }
            overlayCapturedRows(rows)
        }
    }

    override suspend fun catchUpNewMedia() {
        val query = changeQuery ?: return
        withContext(dispatcher) {
            if (!accessReader().level.canReadOrdinaryMedia) return@withContext
            val base = synchronized(lock) { baseSnapshot }
            val since = addedSinceSec(base) ?: return@withContext
            val rows = try {
                query.queryImagesAddedSince(since, CATCH_UP_LIMIT) +
                    query.queryVideosAddedSince(since, CATCH_UP_LIMIT)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                return@withContext
            }
            overlayCapturedRows(rows)
        }
    }

    /** Applies MediaStore [rows] as memory-only captured overlays. Caller must not hold [lock]. */
    private fun overlayCapturedRows(rows: List<MediaStoreRow>) {
        if (rows.isEmpty()) return
        synchronized(lock) {
            if (!accessReader().level.canReadOrdinaryMedia) return
            val excluded = excludedPrefixes()
            val baseIds = HashSet<String>(baseSnapshot.items.size)
            for (item in baseSnapshot.items) baseIds.add(item.id)
            var added = false
            for (row in rows) {
                val item = row.toMediaItem() ?: continue
                if (isExcludedMediaPath(item.id, excluded)) continue
                if (item.id in baseIds || item.id in captured) continue
                captured[item.id] = CapturedMedia(item, dismissibleByNow())
                added = true
            }
            if (added) emitDisplayLocked(scanGeneration = null)
        }
    }

    override suspend fun applyChange(change: MediaChange): MediaChangeResult {
        return changeMutex.withLock {
            withContext(dispatcher) {
                try {
                    applyLocked(change)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    // The disk may already have changed. Throwing here used to reach the
                    // activity's unscoped launch and kill the process; report it instead so
                    // the UI can show a message and rescan.
                    MediaChangeResult(ok = false, messageRes = R.string.error_file_op_failed)
                }
            }
        }
    }

    private suspend fun applyLocked(change: MediaChange): MediaChangeResult {
        when (change) {
            is MediaChange.Hide -> {
                folderUserStore?.setHidden(change.paths, hidden = true)
                return MediaChangeResult(
                    ok = true,
                    userOnly = true,
                    hiddenPaths = folderUserStore?.state?.value?.hiddenPaths,
                )
            }
            is MediaChange.Unhide -> {
                folderUserStore?.setHidden(change.paths, hidden = false)
                return MediaChangeResult(
                    ok = true,
                    userOnly = true,
                    hiddenPaths = folderUserStore?.state?.value?.hiddenPaths,
                )
            }
            is MediaChange.Exclude -> {
                folderUserStore?.setExcluded(change.prefixes, excluded = true)
                return MediaChangeResult(
                    ok = true,
                    userOnly = true,
                    excludedPrefixes = folderUserStore?.state?.value?.excludedPrefixes,
                )
            }
            is MediaChange.Unexclude -> {
                folderUserStore?.setExcluded(change.prefixes, excluded = false)
                return MediaChangeResult(
                    ok = true,
                    userOnly = true,
                    excludedPrefixes = folderUserStore?.state?.value?.excludedPrefixes,
                )
            }
            else -> Unit
        }

        val executor = changeExecutor
            ?: return MediaChangeResult(ok = false, messageRes = R.string.error_file_op_failed)
        val current = synchronized(lock) { display.value }
        val (result, effect) = executor.apply(change, current)
        if (!result.ok) return result
        if (effect != null) {
            publishPatched(effect, result.pathRemap)
        } else if (result.pathRemap.isNotEmpty()) {
            folderUserStore?.remapPaths(result.pathRemap)
        }
        return result
    }

    private suspend fun publishPatched(
        effect: DiskMutationEffect,
        pathRemap: Map<String, String>,
    ) {
        val outcome = synchronized(lock) {
            currentGeneration += 1L
            val myGen = currentGeneration
            runningPassGeneration = NO_PASS
            contentRefreshPending = false
            val patched = patchSnapshot(
                snapshot = baseSnapshot,
                effect = effect,
                generation = myGen,
                scannedAt = System.currentTimeMillis(),
            )
            dropCapturedForEffect(effect, pathRemap)
            val upsertedIds = HashSet<String>(effect.upserted.size)
            for (item in effect.upserted) upsertedIds.add(item.id)
            val baseItems = patched.items.filter { item ->
                item.id !in captured || item.id in upsertedIds
            }
            baseSnapshot = patched.copy(
                items = baseItems,
                folders = aggregateFolders(baseItems),
            )
            emitDisplayLocked(scanGeneration = null)
            val busy = job?.isActive == true
            val restart = if (busy) {
                scanRequested = true
                workerToken += 1
                workerToken
            } else {
                null
            }
            baseSnapshot to restart
        }
        val (toPersist, restartToken) = outcome
        if (restartToken != null) {
            // The scan that is in flight cannot see this mutation. Cancel it and run
            // another pass the same way refresh() does. Do not clear scanRequested.
            job?.cancel()
            scanning.value = true
            job = scope.launch(dispatcher) { runScans(restartToken) }
        }
        val access = accessReader()
        persistSerialized(toPersist, access)
        val remap = if (pathRemap.isNotEmpty()) pathRemap else effect.pathRemap
        if (remap.isNotEmpty()) {
            folderUserStore?.remapPaths(remap)
        }
    }

    /** One cache writer at a time; the scan worker and a delete patch can both get here. */
    private suspend fun persistSerialized(snapshot: IndexSnapshot, access: AccessSnapshot) {
        persistMutex.withLock {
            // A patch can land after this scan decided to publish. The patch already
            // wrote the newer base; don't let the older scan clobber that file.
            val stale = synchronized(lock) { snapshot.generation < baseSnapshot.generation }
            if (stale) return@withLock
            persist(snapshot, access)
        }
    }

    private fun persist(snapshot: IndexSnapshot, access: AccessSnapshot) {
        if (!access.level.canReadOrdinaryMedia) {
            cache.clear()
            return
        }
        cache.write(snapshot)
    }

    /** [generation] null clears whatever pass is recorded. Caller may already hold [lock]. */
    private fun endPass(generation: Long?) {
        synchronized(lock) {
            if (generation == null || runningPassGeneration == generation) {
                runningPassGeneration = NO_PASS
            }
        }
    }

    /**
     * Adopts [result] when [generation] is still current. Returns the base to persist,
     * which does not include rows that only exist in the overlay.
     *
     * A pass superseded only by a newer [refresh] (still holding its running slot) is adopted
     * too, so the completed work is visible right away; the armed follow-up pass replaces it
     * when it lands. [cancel] and a write patch clear the running slot, so their late results
     * are still discarded.
     */
    private fun publishScan(generation: Long, result: IndexSnapshot): IndexSnapshot? = synchronized(lock) {
        if (generation != currentGeneration) {
            if (runningPassGeneration != generation) return null
            val adopted = result.copy(generation = generation, complete = true)
            baseSnapshot = adopted
            emitDisplayLocked(scanGeneration = generation)
            runningPassGeneration = NO_PASS
            return adopted
        }
        val published = result.copy(generation = generation, complete = true)
        baseSnapshot = published
        emitDisplayLocked(scanGeneration = generation)
        if (runningPassGeneration == generation) runningPassGeneration = NO_PASS
        if (contentRefreshPending) {
            contentRefreshPending = false
            // A notification-driven change that this pass still missed: arm one follow-up so
            // the row moves from the overlay into the authoritative base and cache.
            if (captured.isNotEmpty() && !scanRequested) {
                currentGeneration += 1L
                scanRequested = true
            }
        }
        published
    }

    /** Caller holds [lock]. */
    private fun dismissibleByNow(): Long {
        val generation = currentGeneration
        return if (runningPassGeneration == generation) generation + 1 else generation
    }

    /** Caller holds [lock]. */
    private fun emitDisplayLocked(scanGeneration: Long?) {
        val merged = mergeCaptured(
            base = baseSnapshot,
            captured = captured.values.toList(),
            excludedPrefixes = excludedPrefixes(),
            scanGeneration = scanGeneration,
        )
        captured.clear()
        for (row in merged.remaining) captured[row.item.id] = row
        display.value = merged.display
    }

    private fun excludedPrefixes(): List<String> =
        folderUserStore?.state?.value?.excludedPrefixes.orEmpty()

    private fun dropCapturedForEffect(effect: DiskMutationEffect, pathRemap: Map<String, String>) {
        val remove = HashSet<String>()
        remove.addAll(effect.removedIds)
        remove.addAll(effect.pathRemap.keys)
        remove.addAll(pathRemap.keys)
        val prefixes = effect.removedPrefixes
        val iterator = captured.entries.iterator()
        while (iterator.hasNext()) {
            val id = iterator.next().key
            if (id in remove || isUnderAnyPrefix(id, prefixes)) iterator.remove()
        }
    }

    private fun loadChangedRows(notice: ExternalMediaNotice, base: IndexSnapshot): List<MediaStoreRow> {
        val query = changeQuery ?: return emptyList()
        val rows = ArrayList<MediaStoreRow>()
        val imageIds = notice.imageIds.take(CAPTURE_QUERY_LIMIT)
        val videoIds = notice.videoIds.take(CAPTURE_QUERY_LIMIT)
        if (imageIds.isNotEmpty()) rows.addAll(query.queryImagesByIds(imageIds))
        if (videoIds.isNotEmpty()) rows.addAll(query.queryVideosByIds(videoIds))
        val since = addedSinceSec(base)
        if (since != null) {
            if (notice.imagesCollection) rows.addAll(query.queryImagesAddedSince(since, CAPTURE_QUERY_LIMIT))
            if (notice.videosCollection) rows.addAll(query.queryVideosAddedSince(since, CAPTURE_QUERY_LIMIT))
        }
        return rows
    }

    private fun addedSinceSec(base: IndexSnapshot): Long? {
        if (!base.isPublished()) return null
        return (base.scannedAt / 1000L - CAPTURE_ADDED_LOOKBACK_SEC).coerceAtLeast(0L)
    }

    private companion object {
        const val NO_PASS = -1L
        const val CAPTURE_QUERY_LIMIT = 40
        const val CATCH_UP_LIMIT = 200
        const val CAPTURE_ADDED_LOOKBACK_SEC = 2L

        fun emptySnapshot(accessLevel: AccessLevel) = IndexSnapshot(
            generation = 0L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = accessLevel,
            complete = true,
            scannedAt = 0L,
        )
    }
}
