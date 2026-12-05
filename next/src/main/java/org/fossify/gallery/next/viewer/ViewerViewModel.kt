package org.fossify.gallery.next.viewer

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.fossify.gallery.next.index.MediaItem

/**
 * Holds the in-process viewer session. Survives rotation; cleared when the viewer closes.
 * Must not call MediaRepository.refresh().
 */
class ViewerViewModel : ViewModel() {
    private val sessionState = MutableStateFlow<ViewerSession?>(null)
    val session: StateFlow<ViewerSession?> = sessionState.asStateFlow()

    private val progressState = MutableStateFlow<Map<String, Long>>(emptyMap())
    val videoProgress: StateFlow<Map<String, Long>> = progressState.asStateFlow()

    private val rotationState = MutableStateFlow<Map<String, Int>>(emptyMap())
    val rotations: StateFlow<Map<String, Int>> = rotationState.asStateFlow()

    private val slideshowOrder = MutableStateFlow<List<Int>>(emptyList())
    private val slideshowActive = MutableStateFlow(false)
    val isSlideshowActive: StateFlow<Boolean> = slideshowActive.asStateFlow()

    /** Test/observability: increments never happen from this class for refresh. */
    var refreshCallCount: Int = 0
        private set

    fun open(folderKey: String, ids: List<String>, currentId: String) {
        if (ids.isEmpty()) return
        val index = ids.indexOf(currentId).coerceAtLeast(0)
        sessionState.value = ViewerSession(folderKey = folderKey, ids = ids, index = index)
        slideshowActive.value = false
        slideshowOrder.value = emptyList()
    }

    fun close() {
        sessionState.value = null
        slideshowActive.value = false
        slideshowOrder.value = emptyList()
    }

    fun setIndex(index: Int) {
        val current = sessionState.value ?: return
        sessionState.value = current.withIndex(index)
    }

    fun rotateCurrent(deltaDegrees: Int = 90) {
        val current = sessionState.value ?: return
        val id = current.currentId
        val map = rotationState.value.toMutableMap()
        map[id] = ((map[id] ?: 0) + deltaDegrees) % 360
        rotationState.value = map
    }

    fun saveVideoProgress(id: String, positionMs: Long) {
        progressState.value = progressState.value + (id to positionMs)
    }

    fun startSlideshow(config: SlideshowConfig, seed: Long = System.currentTimeMillis()) {
        val current = sessionState.value ?: return
        slideshowOrder.value = buildSlideshowOrder(current.ids.size, config.random, seed)
        slideshowActive.value = true
    }

    fun stopSlideshow() {
        slideshowActive.value = false
    }

    fun advanceSlideshow(
        itemsById: Map<String, MediaItem>,
        config: SlideshowConfig,
    ): Boolean {
        val current = sessionState.value ?: return false
        if (!slideshowActive.value) return false
        var order = slideshowOrder.value
        if (order.isEmpty()) {
            order = buildSlideshowOrder(current.ids.size, config.random, System.currentTimeMillis())
            slideshowOrder.value = order
        }
        val next = nextSlideshowIndex(
            currentIndex = current.index,
            ids = current.ids,
            itemsById = itemsById,
            config = config,
            order = order,
        )
        if (next == null) {
            slideshowActive.value = false
            return false
        }
        sessionState.value = current.withIndex(next)
        return true
    }
}
