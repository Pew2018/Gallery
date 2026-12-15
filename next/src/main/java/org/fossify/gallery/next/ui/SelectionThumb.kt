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

/** Circle diameter. Large enough for a check, and still inside the rounded photo. */
internal const val SELECTION_BADGE_DP = 24f

/** Inset from the thumbnail's top and end edges. The disc does not sit on the corner arc. */
internal const val SELECTION_BADGE_INSET_DP = 8f

/** White rim drawn inside the disc, shared by the empty and the checked states. */
internal const val SELECTION_BADGE_RING_DP = 2f

/** Check glyph. Leaves a little of the fill showing around the icon's own padding. */
internal const val SELECTION_CHECK_DP = 16f

/** Unselected fill. Dark enough to read on a light photo; the white rim covers a dark one. */
internal const val SELECTION_BADGE_SCRIM = 0.55f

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
 * A fixed inset, large enough that the disc stays inside the rounded photo
 * instead of riding the corner arc.
 */
internal fun selectionBadgeInsetDp(): Float = SELECTION_BADGE_INSET_DP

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
 * Unselected is a dark disc with a white rim, so it reads on paper and on a dark
 * screen. Selected fills that same disc with primary and draws the check. The rim
 * stays, which keeps the filled disc from disappearing into a dark photo.
 */
@Composable
private fun SelectionBadge(
    checkScale: Float,
    checkAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val inset = selectionBadgeInsetDp().dp
    Box(
        modifier = modifier
            .padding(top = inset, end = inset)
            .size(SELECTION_BADGE_DP.dp)
            .border(SELECTION_BADGE_RING_DP.dp, Color.White, CircleShape)
            .padding(SELECTION_BADGE_RING_DP.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = SELECTION_BADGE_SCRIM)),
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
                    modifier = Modifier.size(SELECTION_CHECK_DP.dp),
                )
            }
        }
    }
}
