package org.fossify.gallery.next.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
            if (forward) {
                // D026: the folder arrives as a card (fade + 92% scale), not a
                // horizontal push. The parent stays put underneath.
                hierarchicalCardEnter()
            } else {
                // The predictive card handles the normal exit; this is the
                // fallback for programmatic up without the card layer.
                hierarchicalPushTransform(
                    forward = false,
                    sign = slideSignForLayout(-1, rtl),
                )
            }
        }
    }
}

/** Tab bar display mode, descending in width. Doc §10 / spec-03. */
enum class TabBarMode {
    /** Icon + text (padding 8/12dp). */
    IconAndText,

    /** Text only (padding 8/8dp). */
    TextOnly,

    /** Icon only (padding 12/12dp, label moves to contentDescription). */
    IconOnly,
}

/**
 * Picks the widest tab-bar mode whose total slot width fits [availableWidthPx].
 * Doc §10: try a, if it overflows try b, if that overflows fall back to c (the
 * narrowest). This is an instantaneous relayout — there is no animator for the
 * mode switch (spec-03 §1).
 */
fun tabBarMode(
    iconAndTextWidth: Int,
    textOnlyWidth: Int,
    iconOnlyWidth: Int,
    availableWidthPx: Int,
): TabBarMode = when {
    iconAndTextWidth <= availableWidthPx -> TabBarMode.IconAndText
    textOnlyWidth <= availableWidthPx -> TabBarMode.TextOnly
    else -> TabBarMode.IconOnly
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
 * Hierarchical push / pop between a page and its parent.
 *
 * The page in front travels the whole width and stays opaque; the page behind
 * trails at [HIERARCHICAL_PARALLAX_FRACTION]. Two properties carry the motion:
 *
 * - **No fade.** A cross-fade lets both grids and both title rows ghost through
 *   each other (D018).
 * - **The front page must clear the screen.** M3's 20% shared-axis slide only
 *   uncovers a fifth of the parent, so the leaving page has to be dropped while
 *   still covering four fifths of the screen and the rest pops in on one frame
 *   (D019).
 *
 * The pages never separate: with p = parallax and t in 0..1, the back page
 * reaches `w - p(1-t)w` while the front page starts at `tw`, and
 * `w - p(1-t)w >= tw` holds for every p <= 1.
 */
internal fun hierarchicalPushTransform(forward: Boolean, sign: Int): ContentTransform {
    val enter = slideInHorizontally(HierarchicalSlide) { width ->
        (sign * width * hierarchicalEnterFraction(forward)).roundToInt()
    }
    val exit = slideOutHorizontally(HierarchicalSlide) { width ->
        (sign * width * hierarchicalExitFraction(forward)).roundToInt()
    }
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        // The page moving in front draws above the trailing one.
        targetContentZIndex = if (forward) 1f else -1f,
        sizeTransform = null,
    )
}

/**
 * Forward hierarchical enter: the child fades in while scaling from 92% to
 * 100%; the parent stays still and is not faded. Mirrors the card exit so
 * opening and closing a folder read as the same surface.
 */
internal fun hierarchicalCardEnter(): ContentTransform {
    val fade = tween<Float>(durationMillis = 220, easing = FastOutSlowInEasing)
    val scale = tween<Float>(durationMillis = 280, easing = HierarchicalEasing)
    return ContentTransform(
        targetContentEnter = fadeIn(fade) + scaleIn(scale, initialScale = 0.92f),
        initialContentExit = ExitTransition.None,
        targetContentZIndex = 1f,
        sizeTransform = null,
    )
}

/**
 * Signed travel of the arriving page as a fraction of width.
 * Forward arrives from the trailing edge at full width; backward arrives from
 * the leading edge with only the parallax offset.
 */
internal fun hierarchicalEnterFraction(forward: Boolean): Float =
    if (forward) 1f else HIERARCHICAL_PARALLAX_FRACTION

/**
 * Signed travel of the leaving page as a fraction of width.
 * Backward the leaving page is the one in front, so it clears a full width;
 * forward it is the page behind and only trails out of the way.
 */
internal fun hierarchicalExitFraction(forward: Boolean): Float =
    if (forward) -HIERARCHICAL_PARALLAX_FRACTION else -1f

/** How far the page behind trails the page in front, as a fraction of width. */
internal const val HIERARCHICAL_PARALLAX_FRACTION = 0.25f

/** One clock for both pages, so neither finishes early and freezes. */
internal const val HIERARCHICAL_MOTION_MS = 320

/** Emphasized decelerate: leaves quickly, settles softly. */
private val HierarchicalEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val HierarchicalSlide: FiniteAnimationSpec<IntOffset> = tween(
    durationMillis = HIERARCHICAL_MOTION_MS,
    easing = HierarchicalEasing,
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
