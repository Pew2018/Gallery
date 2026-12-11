package org.fossify.gallery.next.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CompletableDeferred
import org.fossify.gallery.next.viewer.ViewerRect

/**
 * One close hand-off from the viewer overlay to the grid underneath it.
 *
 * The viewer knows which photo it is closing on; the grid knows where that photo's cell
 * is and how to bring it into view. Neither can answer alone, and both live in the same
 * window, so the answer travels through this bridge instead of a saved scroll position
 * (D066).
 */
data class LandingRequest(
    val token: Long,
    val folderKey: String,
    /** Media id, not a session index: the browse list may have changed. */
    val targetId: String,
    /**
     * True when the grid may scroll right away. False for a committed swipe-down, where
     * the grid is already visible behind the shrinking photo: the scroll has to wait
     * until this overlay is gone.
     */
    val scrollNow: Boolean,
)

/**
 * Request/ack channel between the viewer and the content grid.
 *
 * Provided once per window as [LocalViewerLanding]. The grid registers nothing: it reads
 * [pending] in composition and answers with [complete]. A viewer with no grid under it
 * (external `VIEW`, single-file surfaces) simply finds a null local.
 */
class ViewerLandingBridge {
    /** True while a viewer session is on screen. Written by the host each session change. */
    var viewerOpen by mutableStateOf(false)

    /** The request waiting for its grid. A state read, so every grid reacts to it. */
    var pending: LandingRequest? by mutableStateOf(null)
        private set

    private var nextToken = 0L
    private var ack: CompletableDeferred<ViewerRect?>? = null

    /**
     * Publishes a request and waits for the grid's answer: the rect the flight should
     * land on, in root space. Null means "no grid, or it could not place the cell".
     *
     * The caller bounds the wait ([org.fossify.gallery.next.ui.ViewerScreen] uses two
     * frames); cancellation clears [pending] so a late grid cannot scroll for a close
     * that already happened.
     */
    suspend fun request(
        folderKey: String,
        targetId: String,
        scrollNow: Boolean,
    ): ViewerRect? {
        val token = ++nextToken
        val deferred = CompletableDeferred<ViewerRect?>()
        ack = deferred
        pending = LandingRequest(token, folderKey, targetId, scrollNow)
        return try {
            deferred.await()
        } finally {
            if (pending?.token == token) pending = null
            if (ack === deferred) ack = null
        }
    }

    /** Grid side. Ignored when the token is stale, so a timeout cannot be answered twice. */
    fun complete(token: Long, rect: ViewerRect?) {
        if (pending?.token != token) return
        pending = null
        ack?.complete(rect)
    }
}

val LocalViewerLanding = staticCompositionLocalOf<ViewerLandingBridge?> { null }
