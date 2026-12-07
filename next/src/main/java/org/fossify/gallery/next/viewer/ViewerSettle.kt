package org.fossify.gallery.next.viewer

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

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

/** Programmatic page flip duration, ms (doc §11.1). */
const val PROGRAMMATIC_PAGE_MS = 600

/**
 * AccelerateDecelerateInterpolator: `cos((t+1)·π) / 2 + 0.5`.
 *
 * Starts at rest, peaks in velocity at the midpoint, ends at rest — no overshoot,
 * which is what separates it from the pager's default spring (that spring bounces
 * slightly at the end). Values: t=0 → 0, t=0.5 → 0.5, t=0.75 → 0.8536, t=1 → 1.
 * Note the midpoint is 0.5, not 1: the curve is symmetric about the centre, so
 * position half-way equals progress half-way while speed is at maximum.
 */
fun accelerateDecelerate(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    return (cos((p + 1f) * PI.toFloat()) / 2f + 0.5f).coerceIn(0f, 1f)
}

/** Ken Burns 单轮时长，ms（文档 §11.1）。 */
const val KEN_BURNS_MS = 10_000

/** Ken Burns 最大放大系数（1.0 ↔ 1.1）。 */
const val KEN_BURNS_MAX_SCALE = 1.1f

/**
 * Ken Burns 单帧缩放：前半程 1.0 → 1.1，后半程 1.1 → 1.0，
 * 三角波经 [accelerateDecelerate] 平滑两端，形成缓慢推近再拉远。
 */
fun kenBurnsScale(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val tri = if (p <= 0.5f) p * 2f else (1f - p) * 2f
    return 1f + (KEN_BURNS_MAX_SCALE - 1f) * accelerateDecelerate(tri)
}

/**
 * 以 [seed] 决定 pivot（归一化 0..1 的 x/y）。
 * 同 seed 结果稳定，避免每帧重组时 pivot 跳动；不同 seed 得到不同焦点。
 */
fun kenBurnsPivot(seed: Int): Pair<Float, Float> {
    val random = kotlin.random.Random(seed)
    // 收敛到中间 60% 区域，避免焦点贴边导致画面露出空边
    val x = 0.2f + random.nextFloat() * 0.6f
    val y = 0.2f + random.nextFloat() * 0.6f
    return x to y
}

fun useFastSettle(velocityPxPerSec: Float, thresholdPxPerSec: Float): Boolean =
    abs(velocityPxPerSec) > thresholdPxPerSec

fun settleBezier(velocityPxPerSec: Float, thresholdPxPerSec: Float): BezierControls =
    if (useFastSettle(velocityPxPerSec, thresholdPxPerSec)) FastSettleBezier else SlowSettleBezier

/**
 * Progress units per second for a flight that runs from the finger (1) to the cell (0).
 * Sign is negative so a flick keeps moving toward the cell. Magnitude uses |v|.
 */
fun dismissProgressVelocity(velocityPxPerSec: Float, rangePx: Float): Float {
    if (rangePx <= 1f) return 0f
    return -abs(velocityPxPerSec) / rangePx
}

/**
 * Flight progress at [elapsedMs]. Starts at [from] (the finger pose) and ends at 0.
 * [velocityPerSec] is applied up front and fades out as the ease completes, so the
 * tween continues the finger instead of starting from rest.
 */
fun settleFlightProgress(
    from: Float,
    elapsedMs: Float,
    durationMs: Int,
    easing: (Float) -> Float,
    velocityPerSec: Float,
): Float {
    if (durationMs <= 0 || elapsedMs >= durationMs) return 0f
    if (elapsedMs <= 0f) return from
    val u = (elapsedMs / durationMs).coerceIn(0f, 1f)
    val eased = easing(u).coerceIn(0f, 1f)
    val base = from + (0f - from) * eased
    val kick = velocityPerSec * (elapsedMs / 1000f) * (1f - eased)
    val upper = if (from >= 0f) from else 0f
    val lower = if (from >= 0f) 0f else from
    return (base + kick).coerceIn(lower, upper)
}

/**
 * Cell rect used for the whole close flight.
 * Prefer the live composed cell; otherwise the rect remembered at open.
 * Capture once at commit — do not re-read mid-flight while the grid scrolls.
 */
fun freezeCloseLanding(liveCell: ViewerRect?, openCell: ViewerRect?): ViewerRect? {
    val live = liveCell?.takeIf { it.width > 1f && it.height > 1f }
    if (live != null) return live
    return openCell?.takeIf { it.width > 1f && it.height > 1f }
}

/**
 * Close-flight elevation, in dp (doc §7.3): an independent Linear animator
 * ramps the photo's shadow to 8dp over 225ms as it lifts off toward the cell.
 */
fun closeElevationDp(elapsedMs: Float): Float =
    8f * (elapsedMs / 225f).coerceIn(0f, 1f)
