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
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
        // Folder / nested pages: no AnimatedContent push-pop. Predictive back still
        // scrubs the foreground over the real parent underlay; commit/button back snap.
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
