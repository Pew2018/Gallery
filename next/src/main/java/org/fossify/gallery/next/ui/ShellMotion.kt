package org.fossify.gallery.next.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.fossify.gallery.next.browse.HomeNavSlot

/** Shared clock for the bottom bar, tab pages, search, and overlay enter. */
internal const val SHELL_MOTION_MS = 250

/** Material standard decelerate `(0, 0, 0, 1)`. Settles a spatial move that is already on screen. */
internal val StandardDecelerateEasing: Easing = CubicBezierEasing(0f, 0f, 0f, 1f)

/**
 * Hierarchical card travel. 0 is full bleed, 1 is the predictive-back preview,
 * 2 is off screen. The foreground stays opaque for the whole trip.
 */
internal const val HIERARCHICAL_TRAVEL_END = 2f
internal const val HIERARCHICAL_ENTER_MS = 280
internal const val HIERARCHICAL_LEAVE_MARGIN_DP = 24f

internal fun hierarchicalCommitMs(t: Float): Int =
    ((HIERARCHICAL_TRAVEL_END - t.coerceIn(0f, HIERARCHICAL_TRAVEL_END)) * 160f).toInt()
        .coerceIn(140, 320)

internal fun hierarchicalCancelMs(t: Float): Int =
    (t.coerceIn(0f, HIERARCHICAL_TRAVEL_END) * 180f).toInt().coerceIn(90, 180)

internal fun <T> shellTween(): FiniteAnimationSpec<T> =
    tween(durationMillis = SHELL_MOTION_MS, easing = FastOutSlowInEasing)

internal enum class ShellDestinationMotion {
    Snap,
    SearchEnter,
    SearchLeave,
    PrimarySharedAxis,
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
        // Empty photos root (the list, when nothing is saved) slides with the other tabs.
        // The list opened on top of a config grid is a nested page and snaps; the card
        // gesture is the motion for that layer.
        (initial == GalleryDestination.Photos || target == GalleryDestination.Photos) &&
            initial !is GalleryDestination.PhotoConfigView &&
            target !is GalleryDestination.PhotoConfigView &&
            (initial.isBarSibling(emptyList()) || target.isBarSibling(emptyList())) ->
            ShellDestinationMotion.PrimarySharedAxis
        // Folders and other nested pages snap here. Their open and close are the
        // dismiss layer's card travel; a second AnimatedContent fade would stack a
        // translucent copy of the parent on the underlay.
        else -> ShellDestinationMotion.Snap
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

/** Flip a start/end sign for RTL so motion follows the bar, not raw +X. */
internal fun slideSignForLayout(sign: Int, rtl: Boolean): Int = if (rtl) -sign else sign

/**
 * +1 when [from] should leave toward +X on the way to [to].
 * Bottom-bar items are siblings: the page slides aside instead of shrinking into a card.
 */
internal fun siblingTabExitSign(
    from: GalleryDestination,
    to: GalleryDestination,
    order: List<HomeNavSlot>,
    rtl: Boolean = false,
): Int = slideSignForLayout(-primaryTabSlideSign(from, to, order), rtl)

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
    }
}

/**
 * +1 when the folder leaves toward +X (the reverse of entering from +X).
 * A right-edge back gesture leaves the other way.
 */
internal fun activityMotionSign(layoutSign: Int, fromRightEdge: Boolean): Int =
    if (fromRightEdge) -layoutSign else layoutSign

/**
 * Predictive-back preview at travel 1.
 * Scale ends at 0.90 and the corner at 28dp. Horizontal shift is the platform
 * limit in [predictiveDismissMaxShiftPx] (width/20 − 8dp). Travel 2 continues
 * that shift until the card is off screen. The page stays opaque the whole way.
 */
internal const val PREDICTIVE_SURFACE_SCALE_AT_END = 0.90f
internal const val PREDICTIVE_SURFACE_CORNER_DP = 28f

internal fun predictiveSurfaceScale(progress: Float): Float =
    1f - (1f - PREDICTIVE_SURFACE_SCALE_AT_END) * progress.coerceIn(0f, 1f)

internal fun predictiveSurfaceCornerDp(progress: Float): Float =
    PREDICTIVE_SURFACE_CORNER_DP * progress.coerceIn(0f, 1f)

/**
 * Vertical drift of the lifted surface. [touchY] is the finger's screen Y.
 * The shift decelerates into the same platform limit as the horizontal one,
 * so the card follows the finger and eases to a stop at the margin.
 * NaN means there is no finger.
 */
internal fun predictiveSurfaceTranslationY(
    touchY: Float,
    heightPx: Float,
    eightDpPx: Float,
): Float {
    if (touchY.isNaN() || heightPx <= 1f) return 0f
    val maxShift = predictiveDismissMaxShiftPx(heightPx, eightDpPx)
    if (maxShift <= 0f) return 0f
    val fromCenter = ((touchY / heightPx) - 0.5f).coerceIn(-0.5f, 0.5f) / 0.5f
    val magnitude = kotlin.math.abs(fromCenter).coerceIn(0f, 1f)
    val eased = magnitude * (2f - magnitude)
    return kotlin.math.sign(fromCenter) * maxShift * eased
}

/** Portion of [t] that forms the preview card. Saturated once the card is leaving. */
internal fun hierarchicalPeek(t: Float): Float =
    t.coerceIn(0f, HIERARCHICAL_TRAVEL_END).coerceAtMost(1f)

/** Portion of [t] spent moving from the preview pose to off screen. */
internal fun hierarchicalLeave(t: Float): Float =
    (t.coerceIn(0f, HIERARCHICAL_TRAVEL_END) - 1f).coerceAtLeast(0f)

internal fun hierarchicalScale(t: Float): Float = predictiveSurfaceScale(hierarchicalPeek(t))

internal fun hierarchicalCornerDp(t: Float): Float = predictiveSurfaceCornerDp(hierarchicalPeek(t))

/** Foreground stays a solid page. The parent shows in the gap, not through the card. */
internal fun hierarchicalAlpha(@Suppress("UNUSED_PARAMETER") t: Float): Float = 1f

/**
 * Horizontal travel in px. [towardNegativeX] is true for a right-edge gesture and
 * for an RTL enter or toolbar back. [marginPx] is the extra gap past the screen
 * edge so the rounded corner does not linger on the bezel.
 */
internal fun hierarchicalTranslationX(
    t: Float,
    widthPx: Float,
    towardNegativeX: Boolean,
    eightDpPx: Float,
    marginPx: Float,
): Float {
    val dir = if (towardNegativeX) -1f else 1f
    val peek = dir * predictiveDismissMaxShiftPx(widthPx, eightDpPx) * hierarchicalPeek(t)
    val off = dir * (widthPx + marginPx)
    return peek + (off - peek) * hierarchicalLeave(t)
}

/** How strongly the card edge reads. Fades out as the card leaves so the parent does not pop. */
internal fun hierarchicalEdge(t: Float): Float =
    hierarchicalPeek(t) * (1f - hierarchicalLeave(t))

/** Scrim over the stable parent. Peaks at 8% on the preview pose. */
internal fun hierarchicalScrim(t: Float): Float = 0.08f * hierarchicalEdge(t)

/**
 * M3 shared-axis fade (D017): hold, then a quick 90 ms cross-fade, starting 50 ms
 * after the slide. Keeping the fade far shorter than the 250 ms slide leaves the
 * leaving page at alpha 0 for the whole tail (D032). The removal frame itself
 * still draws that page at full opacity; PredictiveBackDestinationLayers hides
 * it (D033).
 */
private fun sharedAxisFade(): FiniteAnimationSpec<Float> = tween(
    durationMillis = 90,
    delayMillis = 50,
    easing = LinearEasing,
)

private fun sharedAxis(
    sign: Int,
    enterFraction: Int,
    exitFraction: Int,
    incomingOnTop: Boolean,
): ContentTransform {
    val fade = sharedAxisFade()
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
