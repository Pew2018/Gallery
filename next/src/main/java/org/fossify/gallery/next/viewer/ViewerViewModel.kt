package org.fossify.gallery.next.viewer

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    /** Test/observability: increments never happen from this class for refresh. */
    var refreshCallCount: Int = 0
        private set

    fun open(
        folderKey: String,
        ids: List<String>,
        currentId: String,
        heroCell: ViewerRect? = null,
        heroCornerDp: Float = THUMB_CORNER_DP,
    ) {
        if (ids.isEmpty()) return
        val index = ids.indexOf(currentId).coerceAtLeast(0)
        sessionState.value = ViewerSession(
            folderKey = folderKey,
            ids = ids,
            index = index,
            heroCell = heroCell,
            heroCornerDp = heroCornerDp,
        )
    }

    fun close() {
        sessionState.value = null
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
}
