package org.fossify.gallery.next.index

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia

/**
 * Runs at most one scan. Each [refresh] bumps [generation]; only a matching generation may publish.
 * The previous complete snapshot stays visible until a newer successful scan replaces it.
 * [hydrate] restores the last complete snapshot from [cache] for cold start.
 */
class DefaultMediaRepository(
    private val accessReader: () -> AccessSnapshot,
    private val scanner: suspend (access: AccessSnapshot, generation: Long) -> IndexSnapshot,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cache: SnapshotCache = NoOpSnapshotCache,
    initialAccessLevel: AccessLevel = AccessLevel.None,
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

    private fun persist(snapshot: IndexSnapshot, access: AccessSnapshot) {
        if (!access.level.canReadOrdinaryMedia) {
            cache.clear()
            return
        }
        cache.write(snapshot)
    }
}
