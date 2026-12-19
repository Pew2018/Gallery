package org.fossify.gallery.next.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

/**
 * Material 2 motion tokens.
 *
 * Classic Material 2 motion is duration-based with the standard easing curve, unlike Material 3
 * Expressive springs. Durations follow the MD2 short/medium/long buckets (150 / 250 / 300 ms).
 */
internal object Material2Motion {
    const val FastDurationMs = 150
    const val DefaultDurationMs = 250
    const val SlowDurationMs = 300

    /** MD2 standard easing: cubic-bezier(0.4, 0.0, 0.2, 1.0). */
    val StandardEasing: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

/**
 * Motion scheme installed by [NextTheme] when Material 2 is active. M3E keeps
 * `MotionScheme.expressive()`; under M2 every page animation that reads
 * `MaterialTheme.motionScheme` (shared axis, bar swaps, selection chrome, sheets fading) gets
 * MD2 durations and the standard easing curve instead of expressive springs.
 */
internal object Material2MotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.DefaultDurationMs, easing = Material2Motion.StandardEasing)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.FastDurationMs, easing = Material2Motion.StandardEasing)

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.SlowDurationMs, easing = Material2Motion.StandardEasing)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.DefaultDurationMs, easing = Material2Motion.StandardEasing)

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.FastDurationMs, easing = Material2Motion.StandardEasing)

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        tween(durationMillis = Material2Motion.SlowDurationMs, easing = Material2Motion.StandardEasing)
}
