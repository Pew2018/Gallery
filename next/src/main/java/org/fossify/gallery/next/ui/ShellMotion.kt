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

/**
 * Folder open/close, copied from MaterialNG `m3e_activity_enter` / `m3e_activity_exit`.
 * Incoming page: 220ms, 4% of width, alpha 0.92 → 1.
 * Page underneath: 180ms, 1% of width the other way, alpha 1 → 0.96.
 */
internal const val ACTIVITY_ENTER_MS = 220
internal const val ACTIVITY_EXIT_MS = 180
internal const val ACTIVITY_ENTER_FRACTION = 0.04f
internal const val ACTIVITY_EXIT_FRACTION = 0.01f
internal const val ACTIVITY_ENTER_ALPHA = 0.92f
internal const val ACTIVITY_EXIT_ALPHA = 0.96f

/**
 * Material emphasized decelerate `(0.05, 0.7, 0.1, 1)`.
 * FastOutSlowIn holds still for the first frames of a 4% slide, then jumps.
 * This curve is already moving at the first sample and spends the rest of the
 * 220ms settling, which is the activity-axis pair on MaterialNG.
 */
internal val ActivityAxisEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

internal fun <T> shellTween(): FiniteAnimationSpec<T> =
    tween(durationMillis = SHELL_MOTION_MS, easing = FastOutSlowInEasing)

internal enum class ShellDestinationMotion {
    Snap,
    SearchEnter,
    SearchLeave,
    PrimarySharedAxis,
    /** Open a folder with the activity-axis pair. Close is the dismiss layer, not this. */
    FolderEnter,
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
        target is GalleryDestination.Folder -> ShellDestinationMotion.FolderEnter
        // Close and other nested pages snap here. A folder's close is the dismiss
        // layer seeking the same activity-axis pair; a second AnimatedContent exit
        // would play on top of that.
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
        ShellDestinationMotion.FolderEnter -> activityAxisEnter(
            sign = slideSignForLayout(1, rtl),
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
 * Toolbar-back and tap close. At progress 1 the page sits 4% off its resting place.
 * A finger seek does not use this; that pose is [predictiveSurfaceScale].
 */
internal fun activityChildTranslationX(progress: Float, widthPx: Float, exitSign: Int): Float {
    val dir = if (exitSign < 0) -1f else 1f
    return dir * widthPx * ACTIVITY_ENTER_FRACTION * progress.coerceIn(0f, 1f)
}

/**
 * Page under the closing folder. At progress 0 it sits 1% toward the opposite
 * side; at progress 1 it has arrived.
 */
internal fun activityUnderlayTranslationX(progress: Float, widthPx: Float, exitSign: Int): Float {
    val dir = if (exitSign < 0) -1f else 1f
    return -dir * widthPx * ACTIVITY_EXIT_FRACTION * (1f - progress.coerceIn(0f, 1f))
}

/** Closing folder alpha: 1 → 0.92. */
internal fun activityChildAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 1f + (ACTIVITY_ENTER_ALPHA - 1f) * p
}

/** Revealed page alpha: 0.96 → 1. */
internal fun activityUnderlayAlpha(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return ACTIVITY_EXIT_ALPHA + (1f - ACTIVITY_EXIT_ALPHA) * p
}

/**
 * Predictive-back surface while a finger is down, measured on MaterialNG.
 * At progress 1 the foreground is scale 0.90 and centered (about 5% visible on
 * each side) with a 28dp corner. The held frames are symmetric, so there is no
 * extra translation. Tap and toolbar back stay on the 4% activity pair.
 */
internal const val PREDICTIVE_SURFACE_SCALE_AT_END = 0.90f
internal const val PREDICTIVE_SURFACE_CORNER_DP = 28f
internal const val PREDICTIVE_SURFACE_SHIFT_FRACTION = 0f

internal fun predictiveSurfaceScale(progress: Float): Float =
    1f - (1f - PREDICTIVE_SURFACE_SCALE_AT_END) * progress.coerceIn(0f, 1f)

internal fun predictiveSurfaceCornerDp(progress: Float): Float =
    PREDICTIVE_SURFACE_CORNER_DP * progress.coerceIn(0f, 1f)

internal fun predictiveSurfaceTranslationX(
    progress: Float,
    widthPx: Float,
    fromRightEdge: Boolean,
): Float {
    val dir = if (fromRightEdge) -1f else 1f
    return dir * widthPx * PREDICTIVE_SURFACE_SHIFT_FRACTION * progress.coerceIn(0f, 1f)
}

private fun activityAxisEnter(sign: Int): ContentTransform {
    val enterOffset = tween<IntOffset>(durationMillis = ACTIVITY_ENTER_MS, easing = ActivityAxisEasing)
    val exitOffset = tween<IntOffset>(durationMillis = ACTIVITY_EXIT_MS, easing = ActivityAxisEasing)
    val enterFade = tween<Float>(durationMillis = ACTIVITY_ENTER_MS, easing = ActivityAxisEasing)
    val exitFade = tween<Float>(durationMillis = ACTIVITY_EXIT_MS, easing = ActivityAxisEasing)
    return ContentTransform(
        targetContentEnter = fadeIn(enterFade, initialAlpha = ACTIVITY_ENTER_ALPHA) +
            slideInHorizontally(enterOffset) { width ->
                (sign * width * ACTIVITY_ENTER_FRACTION).toInt()
            },
        initialContentExit = fadeOut(exitFade, targetAlpha = ACTIVITY_EXIT_ALPHA) +
            slideOutHorizontally(exitOffset) { width ->
                (-sign * width * ACTIVITY_EXIT_FRACTION).toInt()
            },
        targetContentZIndex = 1f,
        sizeTransform = null,
    )
}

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
