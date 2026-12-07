package org.fossify.gallery.next.viewer

import kotlin.math.abs

/** Fling duration is linear in velocity: dur(ms) = 0.25 * v (doc §6.3). */
fun flingDurationMs(velocityPxPerSec: Float): Float = abs(velocityPxPerSec) * 0.25f

/**
 * Fling distance is quadratic in velocity: disp(px) = v² / 8000 (doc §6.3).
 *
 * The doc derives it as v' = v/2000, dur = |v'|/0.002, disp = v'·dur = v'²/0.002.
 * A linear model (|v|·0.25) would imply a constant 1000 px/s average speed, so slow
 * flings travelled too far and fast ones stopped short. This quadratic model matches
 * the documented gold values: 500→31, 1000→125, 2000→500, 4000→2000 px.
 */
fun flingDistancePx(velocityPxPerSec: Float): Float {
    val v = abs(velocityPxPerSec)
    return v * v / 8000f
}
