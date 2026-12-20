package org.fossify.gallery.next.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CompletableDeferred
import org.fossify.gallery.next.viewer.ViewerRect

/**
 * One hand-off from the viewer overlay to the grid underneath it.
 *
 * The viewer knows which photo it is closing on; the grid knows where that photo's cell
 * is and how to move it. Neither can answer alone, and both live in the same window, so
 * the answer travels through this bridge instead of a saved scroll position (D066/D067).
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
    /**
     * True while the viewer is waiting for the answer (a close landing) rather than merely
     * pre-positioning the grid behind an opaque scrim.
     */
    val awaited: Boolean = false,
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

    /**
     * True from the frame the viewer is actually drawing a photo in flight.
     *
     * The grid hides the thumbnail it handed over only while this is true. Hiding it when
     * the *session* opens used to leave a hole for the two to four frames the page spends
     * reading its size, and the hole showed the window background: the white flash (D068).
     */
    var flightVisible by mutableStateOf(false)

    /**
     * True while the landing cell must show its placeholder instead of the thumbnail.
     *
     * Set in the same frame a close starts, and also on the first sample of a swipe-down:
     * the matte is already fading, so waiting for finger-up left the real thumbnail
     * visible behind the moving photo (D074, D075). A swipe that is released short of
     * the commit clears it only once the photo has sprung back to rest. Hiding the cell
     * on "the flight has a frame" (what [flightVisible] means) is always one frame late.
     */
    var clearingLandingCell by mutableStateOf(false)

    /** The request waiting for its grid. A state read, so every grid reacts to it. */
    var pending: LandingRequest? by mutableStateOf(null)
        private set

    private var nextToken = 0L
    private var ack: CompletableDeferred<ViewerRect?>? = null

    /**
     * Asks the grid to put [targetId] on the window centre and waits for the rect it ends
     * up at, in root space. Null means "no grid, or it could not place the cell".
     *
     * The grid does this in one measure pass, so the answer normally lands on the next
     * frame; the caller still bounds the wait, because a close must never depend on a
     * grid that is not there. A newer request (or cancellation) orphans this one instead
     * of leaving a waiter behind.
     */
    suspend fun request(
        folderKey: String,
        targetId: String,
        scrollNow: Boolean,
    ): ViewerRect? {
        val token = ++nextToken
        val deferred = CompletableDeferred<ViewerRect?>()
        // A pre-position that was still running gets a null answer rather than hanging.
        ack?.complete(null)
        ack = deferred
        pending = LandingRequest(token, folderKey, targetId, scrollNow, awaited = true)
        return try {
            deferred.await()
        } finally {
            if (pending?.token == token) pending = null
            if (ack === deferred) ack = null
        }
    }

    /**
     * Fire-and-forget variant, used when the viewer settles on a new page.
     *
     * The grid is behind an opaque scrim, so the move costs nothing that can be seen; no
     * answer is needed and nobody waits. If a close arrives while this is still running,
     * [request] supersedes it.
     */
    fun publish(folderKey: String, targetId: String) {
        pending = LandingRequest(++nextToken, folderKey, targetId, scrollNow = true)
    }

    /**
     * Drops whatever is pending, with a null answer.
     *
     * Called when a session ends: a pre-position that no grid ever consumed must not
     * survive into the next viewer and move a list the user is not looking at.
     */
    fun discard() {
        pending = null
        clearingLandingCell = false
        ack?.complete(null)
        ack = null
    }

    /** Grid side. Ignored when the token is stale, so a timeout cannot be answered twice. */
    fun complete(token: Long, rect: ViewerRect?) {
        if (pending?.token != token) return
        pending = null
        ack?.complete(rect)
    }

    /**
     * True while [token] is still the request the viewer is waiting for.
     *
     * A close that gives up waiting withdraws the request, and the grid has to notice:
     * finishing the scroll after the flight has started moves the list under a landing
     * that is already in the air, which is the jump the user sees at the end of the close.
     */
    fun isPending(token: Long): Boolean = pending?.token == token
}

val LocalViewerLanding = staticCompositionLocalOf<ViewerLandingBridge?> { null }

/**
 * The window's own rect in root space.
 *
 * The grid's root bounds are not the window: a title bar above and a floating navigation
 * bar below make the content area shorter, and centring a thumbnail in *that* rect is
 * what put the landed photo visibly off centre. The offset between the two is exactly
 * what this rect removes (D067).
 */
val LocalWindowBounds = staticCompositionLocalOf<ViewerRect?> { null }
