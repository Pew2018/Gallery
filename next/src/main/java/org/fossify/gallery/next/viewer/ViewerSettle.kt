package org.fossify.gallery.next.viewer

import kotlin.math.abs

data class BezierControls(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)

/** Fast finger-committed dismiss when |v| is strictly above the density-converted threshold. */
val FastSettleBezier = BezierControls(0.042f, 0.194f, 0.282f, 1f)

/** Slow dismiss / equality at the velocity threshold. */
val SlowSettleBezier = BezierControls(0.402f, 0.003f, 0.198f, 0.998f)

/** DecelerateInterpolator(1): 1-(1-t)^2. */
fun decelerate(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val inv = 1f - p
    return 1f - inv * inv
}

fun useFastSettle(velocityPxPerSec: Float, thresholdPxPerSec: Float): Boolean =
    abs(velocityPxPerSec) > thresholdPxPerSec

fun settleBezier(velocityPxPerSec: Float, thresholdPxPerSec: Float): BezierControls =
    if (useFastSettle(velocityPxPerSec, thresholdPxPerSec)) FastSettleBezier else SlowSettleBezier
