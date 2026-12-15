package org.fossify.gallery.next.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.fossify.gallery.next.browse.HomeNavSlot

/** Shared clock for the bottom bar, tab pages, and overlay enter. */
internal const val SHELL_MOTION_MS = 250

/**
 * Hierarchical card travel. 0 is full bleed, 1 is the predictive-back preview,
 * 2 is off screen. The foreground stays opaque for the whole trip.
 */
internal const val HIERARCHICAL_TRAVEL_END = 2f
internal const val HIERARCHICAL_LEAVE_MARGIN_DP = 24f

/**
 * M3E motion token: standard scheme, slow spatial spring (damping 0.9, stiffness
 * 300, about 484 ms to settle). Full-screen hierarchy travel is the case M3E calls
 * a slow spatial move; a duration-and-curve pair cannot express it.
 *
 * One spec drives enter, commit, and cancel, so the three are the same motion run
 * over different distances. Damping stays at 0.9: the expressive slow token
 * (0.8 / 200, about 600 ms) bounces past the target, and the travel accessors
 * clamp below 0, which would swallow the bounce anyway.
 */
internal val HierarchicalTravelSpec: FiniteAnimationSpec<Float> =
    spring(dampingRatio = 0.9f, stiffness = 300f)

/**
 * Shrink a photo onto its thumbnail.
 *
 * Damping is 1, so the rect eases onto the cell and stops there. The expressive
 * spatial tokens (damping 0.6–0.8) travel past the cell; clamping that overshoot
 * turns the landing into a hard stop and then a kick back out. A fast fling keeps
 * a stiffer spring of the same damping, so it still finishes sooner.
 *
 * The threshold is tighter than the default 0.01: one percent of a full-screen
 * trip is still several pixels, and that last snap read as a bounce.
 */
internal val CloseFlightSpec: FiniteAnimationSpec<Float> =
    spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.001f)

internal val CloseFlightFastSpec: FiniteAnimationSpec<Float> =
    spring(dampingRatio = 1f, stiffness = 800f, visibilityThreshold = 0.001f)

internal fun <T> shellTween(): FiniteAnimationSpec<T> =
    tween(durationMillis = SHELL_MOTION_MS, easing = FastOutSlowInEasing)

/**
 * Swap the title, search, and selection bars.
 *
 * The page surface is the bar. [swappingTopBarColors] paints nothing, so this
 * crossfade only touches the title and the icons. The height difference uses the
 * one spatial spring; scaling the whole bar made a wide strip breathe.
 */
internal fun topBarSwapTransform(motion: MotionScheme): ContentTransform {
    val fade = motion.defaultEffectsSpec<Float>()
    val height = motion.defaultSpatialSpec<IntSize>()
    return ContentTransform(
        targetContentEnter = fadeIn(fade),
        initialContentExit = fadeOut(fade),
        sizeTransform = SizeTransform(clip = true) { _, _ -> height },
    )
}

/** No bar surface of its own: the page behind the swapping bars is the surface. */
@Composable
internal fun swappingTopBarColors() = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
)

internal enum class ShellDestinationMotion {
    Snap,
    PrimarySharedAxis,
}

internal fun shellDestinationMotion(
    initial: GalleryDestination,
    target: GalleryDestination,
    snap: Boolean,
): ShellDestinationMotion {
    if (snap || initial == target) return ShellDestinationMotion.Snap
    return when {
        initial.isPrimaryTab() && target.isPrimaryTab() ->
            ShellDestinationMotion.PrimarySharedAxis
        // Empty photos root (the list, when nothing is saved) slides with the other tabs.
        // The list opened from a grid, the editor, and search are activities, so a
        // transition that still names them snaps instead of playing an in-app sheet.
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
    return when (motion) {
        ShellDestinationMotion.Snap -> noDestinationTransform()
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
 *
 * The direction is a property of the navigation, not of the gesture: the system
 * activity card that Settings closes with always travels the same way, so a
 * left-edge and a right-edge back must produce the same exit. Only RTL mirrors
 * it, through [slideSignForLayout] before this call.
 */
internal fun hierarchicalExitSign(layoutSign: Int): Int = layoutSign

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
