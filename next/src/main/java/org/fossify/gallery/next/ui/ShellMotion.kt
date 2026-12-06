package org.fossify.gallery.next.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import org.fossify.gallery.next.browse.HomeNavSlot

/** Shared clock for the bottom bar, tab pages, search, and overlay enter. */
internal const val SHELL_MOTION_MS = 250

internal fun <T> shellTween(): FiniteAnimationSpec<T> =
    tween(durationMillis = SHELL_MOTION_MS, easing = FastOutSlowInEasing)

internal enum class ShellDestinationMotion {
    Snap,
    SearchEnter,
    SearchLeave,
    PrimarySharedAxis,
    Hierarchical,
}

internal fun shellDestinationMotion(
    initial: GalleryDestination,
    target: GalleryDestination,
    snap: Boolean,
): ShellDestinationMotion {
    if (snap || initial == target) return ShellDestinationMotion.Snap
    return when {
        target == GalleryDestination.Search && initial != GalleryDestination.Search ->
            ShellDestinationMotion.SearchEnter
        initial == GalleryDestination.Search && target != GalleryDestination.Search ->
            ShellDestinationMotion.SearchLeave
        initial.isPrimaryTab() && target.isPrimaryTab() ->
            ShellDestinationMotion.PrimarySharedAxis
        else -> ShellDestinationMotion.Hierarchical
    }
}

/**
 * +1 when [target] sits to the right of [initial] in [order].
 * Hidden slots fall back to enum order so the slide still has a direction.
 */
internal fun primaryTabSlideSign(
    initial: GalleryDestination,
    target: GalleryDestination,
    order: List<HomeNavSlot>,
): Int {
    val from = tabIndex(initial, order)
    val to = tabIndex(target, order)
    return if (to >= from) 1 else -1
}

internal fun destinationDepth(destination: GalleryDestination): Int = when (destination) {
    GalleryDestination.Albums,
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    GalleryDestination.Photos,
    -> 0
    GalleryDestination.Search,
    is GalleryDestination.Folder,
    is GalleryDestination.PhotoConfigView,
    -> 1
    is GalleryDestination.PhotoConfigEdit -> 2
}

/** +1 pushes a deeper page in from the end; -1 pops back toward the start. */
internal fun hierarchicalSlideSign(
    initial: GalleryDestination,
    target: GalleryDestination,
): Int = if (destinationDepth(target) >= destinationDepth(initial)) 1 else -1

/** Flip a start/end sign for RTL so motion follows the bar, not raw +X. */
internal fun slideSignForLayout(sign: Int, rtl: Boolean): Int = if (rtl) -sign else sign

internal fun destinationChangeTransform(
    initial: GalleryDestination,
    target: GalleryDestination,
    snap: Boolean,
    navOrder: List<HomeNavSlot>,
    rtl: Boolean = false,
): ContentTransform {
    val motion = shellDestinationMotion(initial, target, snap)
    val fade = shellTween<Float>()
    val size = shellTween<IntSize>()
    return when (motion) {
        ShellDestinationMotion.Snap -> noDestinationTransform()
        ShellDestinationMotion.SearchEnter -> ContentTransform(
            // Keep the previous page through the expand. None would drop it
            // immediately and leave a blank frame under the growing sheet.
            // Search grows out of the bottom bar, not the top of the page.
            targetContentEnter = fadeIn(fade) + expandVertically(
                animationSpec = size,
                expandFrom = searchExpandFrom(),
            ),
            initialContentExit = fadeOut(searchUnderlayFade()),
            targetContentZIndex = 1f,
            sizeTransform = null,
        )
        ShellDestinationMotion.SearchLeave -> ContentTransform(
            targetContentEnter = fadeIn(fade),
            initialContentExit = fadeOut(fade) + shrinkVertically(
                animationSpec = size,
                shrinkTowards = searchExpandFrom(),
            ),
            // Search entered at z 1 and keeps it, so the sheet stays above the page it reveals.
            targetContentZIndex = 0f,
            sizeTransform = null,
        )
        ShellDestinationMotion.PrimarySharedAxis -> sharedAxis(
            sign = slideSignForLayout(primaryTabSlideSign(initial, target, navOrder), rtl),
            enterFraction = 8,
            exitFraction = 10,
            incomingOnTop = true,
        )
        ShellDestinationMotion.Hierarchical -> {
            val forward = hierarchicalSlideSign(initial, target) > 0
            // Material 3 HorizontalSharedAxisNavigationTransitions (1.6) semantics:
            // spring slide at 20% width + short delayed linear fade. Predictive
            // underlay already shows the parent; callers pass snap=true on commit.
            horizontalSharedAxisTransform(
                forward = forward,
                sign = slideSignForLayout(if (forward) 1 else -1, rtl),
            )
        }
    }
}

/**
 * SpaceEvenly gaps, matching [androidx.compose.foundation.layout.Arrangement.SpaceEvenly]:
 * free space is split into n+1 gaps, including before the first child and after the last.
 */
internal fun spaceEvenlyStarts(widths: List<Int>, parentWidth: Int): List<Int> {
    if (widths.isEmpty()) return emptyList()
    val space = (parentWidth - widths.sum()).toFloat() / (widths.size + 1)
    var current = space
    return widths.map { width ->
        val start = current.roundToInt()
        current += width + space
        start
    }
}

/**
 * Pill rect in the same geometry as the slots.
 * One active slot sticks to that slot. Two active slots lerp their centers and
 * widths by weight. Callers should measure slots at a stable width so those
 * centers do not chase a later layout pass.
 */
internal fun navPillBounds(
    starts: List<Int>,
    widths: List<Int>,
    weights: List<Float>,
): Pair<Float, Float>? {
    val active = weights.indices.filter { index -> weights[index] > 0.001f }
    return when (active.size) {
        0 -> null
        1 -> {
            val index = active[0]
            starts[index].toFloat() to widths[index].toFloat()
        }
        else -> {
            val pair = active.sortedByDescending { weights[it] }.take(2).sorted()
            val left = pair[0]
            val right = pair[1]
            val sum = weights[left] + weights[right]
            if (sum <= 0f) return null
            val t = weights[right] / sum
            val x = starts[left] + (starts[right] - starts[left]) * t
            val w = widths[left] + (widths[right] - widths[left]) * t
            x to w
        }
    }
}

private fun sharedAxis(
    sign: Int,
    enterFraction: Int,
    exitFraction: Int,
    incomingOnTop: Boolean,
): ContentTransform {
    val fade = shellTween<Float>()
    val slide = shellTween<IntOffset>()
    return ContentTransform(
        targetContentEnter = fadeIn(fade) + slideInHorizontally(slide) { width ->
            sign * width / enterFraction
        },
        initialContentExit = fadeOut(fade) + slideOutHorizontally(slide) { width ->
            -sign * width / exitFraction
        },
        targetContentZIndex = if (incomingOnTop) 1f else 0f,
        sizeTransform = null,
    )
}

/**
 * Mirrors Material 3 [HorizontalSharedAxisNavigationTransitions] forward/backward
 * ContentTransforms. Keep the constants in sync with material3 1.6 NavigationTransitions.
 * Slide uses the Compose default spring; forward fade is a short delayed linear tween.
 *
 * Backward exit keeps the leaving page opaque (D018): fading it while it sits above
 * the parent ghosts both title rows and grids through each other.
 */
internal fun horizontalSharedAxisTransform(forward: Boolean, sign: Int): ContentTransform {
    val enter = slideInHorizontally { width ->
        (sign * width * HORIZONTAL_SHARED_AXIS_SLIDE_FRACTION).roundToInt()
    } + fadeIn(animationSpec = HorizontalSharedAxisFade)
    val exit = if (forward) {
        slideOutHorizontally { width ->
            (-sign * width * HORIZONTAL_SHARED_AXIS_SLIDE_FRACTION).roundToInt()
        } + fadeOut(animationSpec = HorizontalSharedAxisFade)
    } else {
        slideOutHorizontally { width ->
            (-sign * width * HORIZONTAL_SHARED_AXIS_SLIDE_FRACTION).roundToInt()
        } + scaleOut(targetScale = 1f)
    }
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        // Backward keeps the leaving page above the parent (official z = -10).
        targetContentZIndex = if (forward) 0f else HORIZONTAL_SHARED_AXIS_BACKWARD_Z,
        sizeTransform = null,
    )
}

/** Same fraction as Material 3 HorizontalSharedAxisNavigationTransitions.SlideFraction. */
internal const val HORIZONTAL_SHARED_AXIS_SLIDE_FRACTION = 0.2f

/**
 * Backward hierarchical exit stays opaque so the leaving page does not wash
 * through the parent during the shared-axis slide.
 */
internal const val HORIZONTAL_SHARED_AXIS_BACKWARD_EXIT_OPAQUE = true

private const val HORIZONTAL_SHARED_AXIS_BACKWARD_Z = -10f
private const val HORIZONTAL_SHARED_AXIS_FADE_MS = 90
private const val HORIZONTAL_SHARED_AXIS_FADE_DELAY_MS = 50

private val HorizontalSharedAxisFade: FiniteAnimationSpec<Float> = tween(
    durationMillis = HORIZONTAL_SHARED_AXIS_FADE_MS,
    delayMillis = HORIZONTAL_SHARED_AXIS_FADE_DELAY_MS,
    easing = LinearEasing,
)

/** Search sheet grows from the bottom bar and shrinks back toward it. */
internal fun searchExpandFrom(): Alignment.Vertical = Alignment.Bottom

/** Underlay stays opaque for most of the expand, then fades once the sheet covers it. */
private fun searchUnderlayFade(): FiniteAnimationSpec<Float> = tween(
    durationMillis = SHELL_MOTION_MS / 3,
    delayMillis = SHELL_MOTION_MS * 2 / 3,
    easing = FastOutSlowInEasing,
)

private fun noDestinationTransform(): ContentTransform = ContentTransform(
    targetContentEnter = EnterTransition.None,
    initialContentExit = ExitTransition.None,
    sizeTransform = null,
)

private fun tabIndex(destination: GalleryDestination, order: List<HomeNavSlot>): Int {
    val slot = destination.homeNavSlot() ?: return 0
    val inOrder = order.indexOf(slot)
    return if (inOrder >= 0) inOrder else slot.ordinal
}
