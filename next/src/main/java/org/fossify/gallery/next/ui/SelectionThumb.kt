package org.fossify.gallery.next.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** Media-grid cells are square. Album covers and list rows keep [THUMB_CORNER_DP]. */
internal const val GRID_THUMB_CORNER_DP = 0f

/** Fixed disc, independent of how many columns the user picked. */
internal const val GRID_BADGE_DP = 20f

/** Inset from the thumbnail's top and start edges. */
internal const val GRID_BADGE_INSET_DP = 5f

/**
 * Icon slot for [Icons.Filled.Check]. The glyph's own padding leaves a mark of about 10–11dp.
 */
internal const val GRID_CHECK_ICON_DP = 14f

/** Light ring on an unselected grid cell. */
internal const val GRID_RING_DP = 1.5f

/** Darker ring drawn under the light one, so the hollow circle survives a bright photo. */
internal const val GRID_RING_CONTRAST_DP = 2.5f

/** [Rimmed] is the rounded media list row; [GridCheck] is the media grid and album folders. */
internal enum class SelectionMark {
    Rimmed,
    GridCheck,
}

/**
 * Album folders use the same top-start check control as the media grid: the badge sits at the
 * top-left over the cover, shares the grid hit target and selection animation, and replaces the
 * old top-end rimmed control.
 */
internal fun albumSelectionMark(): SelectionMark = SelectionMark.GridCheck

/** The photo stroke belongs to the rounded silhouette. Square grid cells have none. */
internal fun selectionDrawsPhotoStroke(mark: SelectionMark): Boolean = mark == SelectionMark.Rimmed

/**
 * When the disc is on screen.
 *
 * A drag paints the cell before the selection set updates, so the square grid has to
 * show the disc from [painted] as well. Rounded cells still wait for [selecting],
 * because their drag preview is the photo stroke.
 */
internal fun selectionBadgeVisible(
    mark: SelectionMark,
    selecting: Boolean,
    selected: Boolean,
    painted: Boolean,
): Boolean = when (mark) {
    SelectionMark.Rimmed -> selecting
    SelectionMark.GridCheck -> selecting || selected || painted
}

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
 * [SelectionMark.Rimmed] is the rounded media list row: the picture is clipped to
 * [cornerRadius], and the 2dp stroke is painted on that same shape, above the picture, so
 * the rim is the photo rather than a gap of page colour. Clipping first and then bordering
 * used to eat the stroke at the corner; a second, tighter radius on the bitmap did the same.
 *
 * [SelectionMark.GridCheck] is the media grid and every album folder cell/row: no photo
 * stroke, and a fixed disc in the top-start corner. The disc is an overlay, so a selection
 * never changes the cell size and keeps the same hit target as the media grid.
 * [content] receives the corner it must clip to, because [CoverThumbnail] clips itself again.
 */
@Composable
internal fun SelectionThumb(
    selected: Boolean,
    painted: Boolean,
    selecting: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = THUMB_CORNER_DP.dp,
    mark: SelectionMark = SelectionMark.Rimmed,
    content: @Composable BoxScope.(cornerRadius: Dp) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val drawsStroke = selectionDrawsPhotoStroke(mark)
    val strokeAlpha by animateFloatAsState(
        targetValue = if (drawsStroke) selectionStrokeAlpha(selected, painted) else 0f,
        // The run appears with the finger. Leaving it — into a solid stroke, or off — eases.
        animationSpec = if (painted) snap() else tween(durationMillis = 140),
        label = "selection-stroke",
    )
    val badgeShown = selectionBadgeVisible(mark, selecting, selected, painted)
    val badgeSnap = mark == SelectionMark.GridCheck && painted
    // The disc is a presence change (spatial scale, effects fade). The check is the
    // same split, except a drag paints it immediately so the finger is not waiting
    // on a spring.
    val badgeScale by animateFloatAsState(
        targetValue = if (badgeShown) 1f else 0f,
        animationSpec = if (badgeSnap) snap() else motion.defaultSpatialSpec(),
        label = "selection-badge-scale",
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (badgeShown) 1f else 0f,
        animationSpec = if (badgeSnap) snap() else motion.fastEffectsSpec(),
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
    val outer = RoundedCornerShape(cornerRadius)
    Box(modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (cornerRadius > 0.dp) Modifier.clip(outer) else Modifier),
        ) {
            content(cornerRadius)
        }
        if (drawsStroke && strokeAlpha > 0.01f) {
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
            val badgeModifier = Modifier
                .align(if (mark == SelectionMark.GridCheck) Alignment.TopStart else Alignment.TopEnd)
                .graphicsLayer {
                    val scale = 0.8f + 0.2f * badgeScale
                    scaleX = scale
                    scaleY = scale
                    alpha = badgeAlpha
                }
            if (mark == SelectionMark.GridCheck) {
                GridSelectionBadge(
                    checkScale = checkScale,
                    checkAlpha = checkAlpha,
                    modifier = badgeModifier,
                )
            } else {
                SelectionBadge(
                    checkScale = checkScale,
                    checkAlpha = checkAlpha,
                    modifier = badgeModifier,
                )
            }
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

/**
 * Square-grid selection mark, overlaid on the photo.
 *
 * Unselected is a hollow light ring with a darker edge underneath, so it stays readable
 * on both a bright and a dark picture. Selected is a solid primary disc with a white
 * check in the centre. Neither state strokes the photo.
 */
@Composable
private fun GridSelectionBadge(
    checkScale: Float,
    checkAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .padding(top = GRID_BADGE_INSET_DP.dp, start = GRID_BADGE_INSET_DP.dp)
            .size(GRID_BADGE_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        val hollow = 1f - checkAlpha
        if (hollow > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val contrast = GRID_RING_CONTRAST_DP.dp.toPx()
                val light = GRID_RING_DP.dp.toPx()
                val radius = size.minDimension / 2f - contrast / 2f
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f * hollow),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = Stroke(width = contrast),
                )
                drawCircle(
                    color = Color.White.copy(alpha = hollow),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = Stroke(width = light),
                )
            }
        }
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
                    tint = Color.White,
                    modifier = Modifier.size(GRID_CHECK_ICON_DP.dp),
                )
            }
        }
    }
}
