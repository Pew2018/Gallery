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
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.files.DiskMutationEffect
import org.fossify.gallery.next.files.FileMediaChangeExecutor
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.MediaChangeResult
import org.fossify.gallery.next.files.patchSnapshot
import org.fossify.gallery.next.userdata.FolderUserStore

/**
 * Runs at most one scan. Each [refresh] bumps [generation]; only a matching generation may publish.
 * The previous complete snapshot stays visible until a newer successful scan replaces it.
 * [hydrate] restores the last complete snapshot from [cache] for cold start.
 * [applyChange] is the single write entry: mutates disk, patches the snapshot, remaps user keys.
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
) : MediaRepository {
    private val state = MutableStateFlow(
        IndexSnapshot(
            generation = 0L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = initialAccessLevel,
            complete = true,
            scannedAt = 0L,
        ),
    )
    private val scanning = MutableStateFlow(false)
    private var currentGeneration = 0L
    private var job: Job? = null
    private val changeMutex = Mutex()

    override val snapshot: StateFlow<IndexSnapshot> = state.asStateFlow()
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
            state.value = cached
            if (cached.generation > currentGeneration) {
                currentGeneration = cached.generation
            }
        }
    }

    override fun refresh() {
        currentGeneration += 1L
        val myGen = currentGeneration
        job?.cancel()
        scanning.value = true
        job = scope.launch(dispatcher) {
            try {
                val access = accessReader()
                val result = scanner(access, myGen)
                if (myGen == currentGeneration) {
                    val published = result.copy(generation = myGen, complete = true)
                    state.value = published
                    persist(published, access)
                }
            } finally {
                if (myGen == currentGeneration) {
                    scanning.value = false
                }
            }
        }
    }

    override fun cancel() {
        currentGeneration += 1L
        job?.cancel()
        job = null
        scanning.value = false
    }

    override suspend fun applyChange(change: MediaChange): MediaChangeResult {
        return changeMutex.withLock {
            withContext(dispatcher) {
                when (change) {
                    is MediaChange.Hide -> {
                        folderUserStore?.setHidden(change.paths, hidden = true)
                        return@withContext MediaChangeResult(
                            ok = true,
                            userOnly = true,
                            hiddenPaths = folderUserStore?.state?.value?.hiddenPaths,
                        )
                    }
                    is MediaChange.Unhide -> {
                        folderUserStore?.setHidden(change.paths, hidden = false)
                        return@withContext MediaChangeResult(
                            ok = true,
                            userOnly = true,
                            hiddenPaths = folderUserStore?.state?.value?.hiddenPaths,
                        )
                    }
                    is MediaChange.Exclude -> {
                        folderUserStore?.setExcluded(change.prefixes, excluded = true)
                        return@withContext MediaChangeResult(
                            ok = true,
                            userOnly = true,
                            excludedPrefixes = folderUserStore?.state?.value?.excludedPrefixes,
                        )
                    }
                    is MediaChange.Unexclude -> {
                        folderUserStore?.setExcluded(change.prefixes, excluded = false)
                        return@withContext MediaChangeResult(
                            ok = true,
                            userOnly = true,
                            excludedPrefixes = folderUserStore?.state?.value?.excludedPrefixes,
                        )
                    }
                    else -> Unit
                }

                val executor = changeExecutor
                    ?: return@withContext MediaChangeResult(ok = false, messageRes = R.string.error_file_op_failed)
                val current = state.value
                val (result, effect) = executor.apply(change, current)
                if (!result.ok) return@withContext result
                if (effect != null) {
                    publishPatched(current, effect, result.pathRemap)
                } else if (result.pathRemap.isNotEmpty()) {
                    folderUserStore?.remapPaths(result.pathRemap)
                }
                result
            }
        }
    }

    private fun publishPatched(
        current: IndexSnapshot,
        effect: DiskMutationEffect,
        pathRemap: Map<String, String>,
    ) {
        currentGeneration += 1L
        val myGen = currentGeneration
        // Cancel an in-flight full scan so it cannot overwrite this patch with a stale full result.
        job?.cancel()
        job = null
        scanning.value = false
        val published = patchSnapshot(
            snapshot = current,
            effect = effect,
            generation = myGen,
            scannedAt = System.currentTimeMillis(),
        )
        state.value = published
        val access = accessReader()
        persist(published, access)
        val remap = if (pathRemap.isNotEmpty()) pathRemap else effect.pathRemap
        if (remap.isNotEmpty()) {
            folderUserStore?.remapPaths(remap)
        }
    }

    private fun persist(snapshot: IndexSnapshot, access: AccessSnapshot) {
        if (!access.level.canReadOrdinaryMedia) {
            cache.clear()
            return
        }
        cache.write(snapshot)
    }
}
