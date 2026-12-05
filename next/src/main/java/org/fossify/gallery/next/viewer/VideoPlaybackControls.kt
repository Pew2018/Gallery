package org.fossify.gallery.next.viewer

/** Speeds offered in the in-app video toolbar. */
val VIDEO_SPEED_CHOICES: List<Float> = listOf(0.5f, 1f, 1.5f, 2f)

data class HoldSpeedState(
    val baseSpeed: Float,
    val holding: Boolean,
)

fun beginHold2x(currentSpeed: Float): HoldSpeedState =
    HoldSpeedState(baseSpeed = currentSpeed.coerceIn(0.25f, 4f), holding = true)

fun holdPlaybackSpeed(state: HoldSpeedState): Float =
    if (state.holding) 2f else state.baseSpeed

fun endHold2x(state: HoldSpeedState): HoldSpeedState =
    HoldSpeedState(baseSpeed = state.baseSpeed, holding = false)

/** Maps a vertical drag (negative = up) to a new volume in 0f..1f. */
fun volumeAfterVerticalDrag(current: Float, dragPx: Float, sensitivity: Float = 0.0025f): Float =
    (current - dragPx * sensitivity).coerceIn(0f, 1f)
