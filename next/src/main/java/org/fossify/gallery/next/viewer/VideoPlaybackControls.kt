package org.fossify.gallery.next.viewer

/** Speeds offered in the in-app video toolbar. */
val VIDEO_SPEED_CHOICES: List<Float> = listOf(0.5f, 1f, 1.5f, 2f)

/**
 * Player clock as `m:ss`, or `h:mm:ss` once the clip passes an hour. A negative or
 * unknown position (media3 reports [androidx.media3.common.C.TIME_UNSET] before the
 * duration is known) renders as `0:00`, so the transport strip never shows a negative
 * time or an empty label.
 */
fun videoTimecode(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val seconds = totalSeconds % 60L
    val minutes = (totalSeconds / 60L) % 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

data class HoldSpeedState(
    val baseSpeed: Float,
    val holding: Boolean,
)

const val HOLD_2X_MS = 500L

fun beginHold2x(currentSpeed: Float): HoldSpeedState =
    HoldSpeedState(baseSpeed = currentSpeed.coerceIn(0.25f, 4f), holding = true)

/**
 * A 2× hold is a finger that stayed down without sliding.
 *
 * [elapsedMs] alone is not enough: a cancelled pointer used to look the same as
 * a timeout, so a volume drag or a pager swipe jumped to 2×.
 */
fun hold2xStarts(elapsedMs: Long, movedPastSlop: Boolean): Boolean =
    elapsedMs >= HOLD_2X_MS && !movedPastSlop

/** While the finger is on the scrubber, the clock shows the finger, not the player. */
fun scrubbedPosition(fingerMs: Long, playerMs: Long, scrubbing: Boolean): Long =
    if (scrubbing) fingerMs.coerceAtLeast(0L) else playerMs.coerceAtLeast(0L)

fun holdPlaybackSpeed(state: HoldSpeedState): Float =
    if (state.holding) 2f else state.baseSpeed

fun endHold2x(state: HoldSpeedState): HoldSpeedState =
    HoldSpeedState(baseSpeed = state.baseSpeed, holding = false)

/** Maps a vertical drag (negative = up) to a new volume in 0f..1f. */
fun volumeAfterVerticalDrag(current: Float, dragPx: Float, sensitivity: Float = 0.0025f): Float =
    (current - dragPx * sensitivity).coerceIn(0f, 1f)

/** What the in-player play button should do on the next tap. */
enum class VideoPlayAction {
    /** Playback already reached the end: seek back to 0 and start over. */
    Restart,
    Pause,
    Play,
}

/**
 * Resolves the play button tap. An ended player reports `isPlaying == false`, so without the
 * explicit [VideoPlayAction.Restart] branch the tap would only flip `playWhenReady` and stay
 * stuck on the last frame (media3 only resumes from ENDED after prepare() or a seek).
 */
fun nextPlayAction(ended: Boolean, isPlaying: Boolean): VideoPlayAction =
    when {
        ended -> VideoPlayAction.Restart
        isPlaying -> VideoPlayAction.Pause
        else -> VideoPlayAction.Play
    }
