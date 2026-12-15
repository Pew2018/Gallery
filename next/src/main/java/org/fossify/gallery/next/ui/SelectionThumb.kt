package org.fossify.gallery.next.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP

/** Stroke on the thumbnail silhouette. Same width for a committed selection and a drag run. */
internal const val SELECTION_STROKE_DP = 2f

/** Drag runs use the same stroke at this alpha, then settle to solid or gone over 140ms. */
internal const val SELECTION_PAINT_ALPHA = 0.55f

/** Circle diameter. With [selectionBadgeInsetDp] its center sits on the corner arc. */
internal const val SELECTION_BADGE_DP = 16f

/** How strong the selection stroke is right now: a painted run wins over the committed bit. */
internal fun selectionStrokeAlpha(selected: Boolean, painted: Boolean): Float = when {
    painted -> SELECTION_PAINT_ALPHA
    selected -> 1f
    else -> 0f
}

/** The check is on for a committed selection and for the cells under the finger. */
internal fun selectionCheckShown(selected: Boolean, painted: Boolean): Boolean = selected || painted

/**
 * Inset of the check circle from the thumbnail's top and end edges.
 *
 * `inset + badge/2 == corner radius`, so the circle is centered on the corner arc and,
 * being smaller than the inner radius, sits inside the stroke instead of covering it.
 */
internal fun selectionBadgeInsetDp(
    outerDp: Float = THUMB_CORNER_DP,
    badgeDp: Float = SELECTION_BADGE_DP,
    strokeDp: Float = SELECTION_STROKE_DP,
): Float = (outerDp - badgeDp / 2f).coerceAtLeast(strokeDp)

/**
 * Thumbnail plus its selection chrome.
 *
 * One silhouette. The picture is clipped to the outer 16dp corner, and the 2dp stroke is
 * painted on that same shape, above the picture, so the rim is the photo rather than a
 * gap of page colour. Clipping first and then bordering used to eat the stroke at the
 * corner; a second, tighter radius on the bitmap did the same. A drag uses this stroke
 * and no other. [content] receives the corner it must clip to, because [CoverThumbnail]
 * clips itself again.
 */
@Composable
internal fun SelectionThumb(
    selected: Boolean,
    painted: Boolean,
    selecting: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(cornerRadius: Dp) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val strokeAlpha by animateFloatAsState(
        targetValue = selectionStrokeAlpha(selected, painted),
        // The run appears with the finger. Leaving it — into a solid stroke, or off — eases.
        animationSpec = if (painted) snap() else tween(durationMillis = 140),
        label = "selection-stroke",
    )
    // The disc is a presence change (spatial scale, effects fade). The check is the
    // same split, except a drag paints it immediately so the finger is not waiting
    // on a spring.
    val badgeScale by animateFloatAsState(
        targetValue = if (selecting) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "selection-badge-scale",
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (selecting) 1f else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "selection-badge-alpha",
    )
    val checkShown = selectionCheckShown(selected, painted)
    val checkSpec: AnimationSpec<Float> = if (painted) snap() else motion.defaultSpatialSpec()
    val checkFade: AnimationSpec<Float> = if (painted) snap() else motion.fastEffectsSpec()
    val checkScale by animateFloatAsState(
        targetValue = if (checkShown) 1f else 0f,
        animationSpec = checkSpec,
        label = "selection-check-scale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (checkShown) 1f else 0f,
        animationSpec = checkFade,
        label = "selection-check-alpha",
    )
    val outer = RoundedCornerShape(THUMB_CORNER_DP.dp)
    Box(modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(outer),
        ) {
            content(THUMB_CORNER_DP.dp)
        }
        if (strokeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = SELECTION_STROKE_DP.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = strokeAlpha),
                        shape = outer,
                    ),
            )
        }
        if (badgeAlpha > 0.01f) {
            SelectionBadge(
                checkScale = checkScale,
                checkAlpha = checkAlpha,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .graphicsLayer {
                        val scale = 0.8f + 0.2f * badgeScale
                        scaleX = scale
                        scaleY = scale
                        alpha = badgeAlpha
                    },
            )
        }
    }
}

/**
 * On-image selection mark.
 *
 * The empty state is a scrim disc with a light ring. A theme outline disappears
 * into the photo, so the ring stays a fixed light edge and the selected state
 * fills the same disc with primary. The check comes in on top of that fill.
 */
@Composable
private fun SelectionBadge(
    checkScale: Float,
    checkAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .padding(selectionBadgeInsetDp().dp)
            .size(SELECTION_BADGE_DP.dp)
            .border(1.5.dp, Color.White.copy(alpha = 0.92f), CircleShape)
            .padding(1.5.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f)),
        contentAlignment = Alignment.Center,
    ) {
        if (checkAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 0.6f + 0.4f * checkScale
                        scaleX = scale
                        scaleY = scale
                        alpha = checkAlpha
                    }
                    .background(scheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}
