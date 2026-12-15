package org.fossify.gallery.next.ui

import android.graphics.Bitmap
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.ui.editor.ImageEditorScreen
import org.fossify.gallery.next.viewer.EditorEnterPose
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.viewer.editorPhotoRect
import org.fossify.gallery.next.viewer.lerpRectFree
import org.fossify.gallery.next.viewer.viewerDecodeTarget

/**
 * Editor opened from the viewer, in the same window.
 *
 * The photograph travels on the expressive spatial spring. The editor surface and
 * its controls fade on the effects spring, so the opacity never overshoots and the
 * viewer underneath stays an opaque floor until the surface has covered it.
 * Returning seeks the same pair of values.
 */
@Composable
internal fun EditorEnterOverlay(
    item: MediaItem,
    pose: EditorEnterPose,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onRevealViewer: () -> Unit,
) {
    val context = LocalContext.current
    val motion = MaterialTheme.motionScheme
    val travel = remember { Animatable(0f) }
    val chrome = remember { Animatable(0f) }
    val photoFade = remember { Animatable(1f) }
    var stage by remember { mutableStateOf<ViewerRect?>(null) }
    var goal by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf(false) }
    var arrived by remember { mutableStateOf(false) }
    var editorReady by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var savedExit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val seed = remember(item.id) {
        val metrics = context.resources.displayMetrics
        peekViewerBitmap(item.id, viewerDecodeTarget(metrics.widthPixels, metrics.heightPixels))
    }
    var bitmap by remember(item.id) { mutableStateOf(seed) }
    LaunchedEffect(item.id) {
        if (bitmap != null && bitmap?.isRecycled != true) return@LaunchedEffect
        val metrics = context.resources.displayMetrics
        bitmap = loadViewerBitmap(
            item.id,
            viewerDecodeTarget(metrics.widthPixels, metrics.heightPixels),
        )
    }
    val aspect = pose.rect.aspect.takeIf { it > 0f } ?: 1f
    val destination = stage?.let { editorPhotoRect(it, aspect) }
    val shown = bitmap?.takeIf { !it.isRecycled }
    val landed = arrived && !scrubbing && goal == 1f && !savedExit
    val ownPhoto = landed && editorReady

    fun finish() {
        if (finished) return
        finished = true
        onDismiss()
    }

    LaunchedEffect(goal, destination, scrubbing, savedExit) {
        if (scrubbing || savedExit) return@LaunchedEffect
        if (destination == null && goal == 1f) return@LaunchedEffect
        if (goal < 1f) arrived = false
        val spatial = motion.defaultSpatialSpec<Float>()
        val effects = motion.fastEffectsSpec<Float>()
        coroutineScope {
            launch { travel.animateTo(goal, spatial) }
            launch { chrome.animateTo(goal, effects) }
        }
        if (finished) return@LaunchedEffect
        if (goal == 1f) arrived = true else finish()
    }
    LaunchedEffect(savedExit) {
        if (!savedExit) return@LaunchedEffect
        arrived = false
        val effects = motion.fastEffectsSpec<Float>()
        coroutineScope {
            launch { chrome.animateTo(0f, effects) }
            launch { photoFade.animateTo(0f, effects) }
        }
        finish()
    }
    if (!savedExit) {
        PredictiveBackHandler(enabled = !busy && !finished) { events ->
            val travel0 = travel.value
            val chrome0 = chrome.value
            scrubbing = true
            try {
                events.collect { event ->
                    val p = event.progress.coerceIn(0f, 1f)
                    travel.snapTo(travel0 * (1f - p))
                    chrome.snapTo(chrome0 * (1f - p))
                }
                scrubbing = false
                goal = 0f
            } catch (cancelled: CancellationException) {
                scrubbing = false
                goal = 1f
                throw cancelled
            }
        }
    }
    val progress = travel.value
    val flightRect = if (destination == null) {
        pose.rect
    } else {
        lerpRectFree(pose.rect, destination, progress)
    }
    val rotation = pose.rotationDegrees * (1f - progress)
    Box(modifier = Modifier.fillMaxSize().zIndex(4f)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = chrome.value },
        ) {
            ImageEditorScreen(
                path = item.id,
                outputUri = null,
                onClose = { if (!busy) goal = 0f },
                onSaved = {
                    onRevealViewer()
                    onSaved()
                    savedExit = true
                },
                showPhoto = ownPhoto,
                controlsEnabled = landed && (editorReady || loadFailed),
                onStageBounds = { next ->
                    if (stage == null && next.width > 1f && next.height > 1f) stage = next
                },
                onBusy = { busy = it },
                onBitmapReady = { editorReady = it },
                onLoadFailed = { loadFailed = it },
            )
        }
        val flying = shown
        if (!ownPhoto && flying != null && flightRect.width > 1f && flightRect.height > 1f) {
            val density = LocalDensity.current
            Image(
                bitmap = flying.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .offset {
                        IntOffset(flightRect.left.roundToInt(), flightRect.top.roundToInt())
                    }
                    .size(
                        width = with(density) { flightRect.width.toDp() },
                        height = with(density) { flightRect.height.toDp() },
                    )
                    .graphicsLayer {
                        rotationZ = rotation
                        alpha = photoFade.value
                    },
            )
        }
    }
}
