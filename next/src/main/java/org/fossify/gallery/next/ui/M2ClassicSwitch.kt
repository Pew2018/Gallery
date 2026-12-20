@file:OptIn(androidx.compose.material.ExperimentalMaterialApi::class)

package org.fossify.gallery.next.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.LocalAbsoluteElevation
import androidx.compose.material.LocalElevationOverlay
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Classic Material 2 switch ported from TiebaLite's Compose `Switch`.
 *
 * Geometry, colors, elevation, ripple radius, swipe drag and 180ms color/position motion follow
 * the TiebaLite implementation: 36×16dp outlined track (2dp stroke), 24dp elevated thumb, 48×28dp
 * visual bounds inside a 48dp touch target. Colors are adapted to the MD2 palette: the checked
 * thumb/track use the readable accent, unchecked thumb is #E6E6E6 and the unchecked track is
 * #D6D6D6 light / #5A5A5A dark.
 */
@Composable
fun M2ClassicSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val density = LocalDensity.current
    val geometry = remember(density) {
        with(density) {
            ClassicSwitchGeometry(
                width = SwitchWidth.toPx(),
                height = SwitchHeight.toPx(),
                trackWidth = TrackWidth.toPx(),
                trackHeight = TrackHeight.toPx(),
                strokeWidth = TrackStrokeWidth.toPx(),
                thumbDiameter = ThumbDiameter.toPx(),
            )
        }
    }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interactionSource = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val currentChecked by rememberUpdatedState(checked)
    val currentOnCheckedChange by rememberUpdatedState(onCheckedChange)
    var dragging by remember { mutableStateOf(false) }
    val span = (geometry.thumbEnd - geometry.thumbStart).coerceAtLeast(1f)
    val direction = if (isRtl) -1f else 1f

    LaunchedEffect(checked, geometry) {
        if (!dragging) {
            progress.animateTo(
                targetValue = if (checked) 1f else 0f,
                animationSpec = SwitchAnimationSpec,
            )
        }
    }

    val toggleableModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            onValueChange = onCheckedChange,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interactionSource,
            indication = ripple(bounded = false, radius = 24.dp),
        )
    } else {
        Modifier
    }
    val dragState = rememberDraggableState { delta ->
        scope.launch {
            val next = (progress.value + direction * delta / span).coerceIn(0f, 1f)
            progress.snapTo(next)
        }
    }

    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .then(toggleableModifier)
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                enabled = enabled && onCheckedChange != null,
                onDragStarted = { dragging = true },
                onDragStopped = { velocity ->
                    dragging = false
                    val target = when {
                        velocity * direction > SwitchVelocityThreshold -> true
                        velocity * direction < -SwitchVelocityThreshold -> false
                        else -> progress.value >= 0.5f
                    }
                    scope.launch {
                        progress.animateTo(
                            targetValue = if (target) 1f else 0f,
                            animationSpec = SwitchAnimationSpec,
                        )
                    }
                    if (target != currentChecked) currentOnCheckedChange?.invoke(target)
                },
            )
            .wrapContentSize(Alignment.Center)
            .requiredSize(SwitchWidth, SwitchHeight),
    ) {
        M2ClassicSwitchImpl(
            checked = checked,
            enabled = enabled,
            progress = progress.value,
            isRtl = isRtl,
            geometry = geometry,
            interactionSource = interactionSource,
            dragging = dragging,
        )
    }
}

@Composable
private fun BoxScope.M2ClassicSwitchImpl(
    checked: Boolean,
    enabled: Boolean,
    progress: Float,
    isRtl: Boolean,
    geometry: ClassicSwitchGeometry,
    interactionSource: MutableInteractionSource,
    dragging: Boolean,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val elevation by animateDpAsState(
        targetValue = if (enabled && (pressed || dragged || dragging)) 3.dp else 2.dp,
        animationSpec = TweenSpec<androidx.compose.ui.unit.Dp>(durationMillis = AnimationDurationMillis),
        label = "m2ClassicSwitchElevation",
    )
    val m2 = M2MaterialTheme.colors
    val accent = m2.secondary
    val surface = m2.surface
    val disabledAlpha = 0.38f
    val checkedThumb = accent
    // Composite the translucent track over the surface so it reads the same on page,
    // dialog and sheet backgrounds instead of blending with whatever is behind the Canvas.
    val checkedTrack = accent.copy(alpha = 0.45f).compositeOver(surface)
    val uncheckedThumb = Color(0xFFE6E6E6)
    val uncheckedTrack = if (m2.isLight) Color(0xFFD6D6D6) else Color(0xFF5A5A5A)
    val disabledCheckedThumb = checkedThumb.copy(alpha = disabledAlpha).compositeOver(surface)
    val disabledCheckedTrack = checkedTrack.copy(alpha = disabledAlpha).compositeOver(surface)
    val disabledUncheckedThumb = uncheckedThumb.copy(alpha = disabledAlpha).compositeOver(surface)
    val disabledUncheckedTrack = uncheckedTrack.copy(alpha = disabledAlpha).compositeOver(surface)

    val trackColor by animateColorAsState(
        targetValue = when {
            enabled -> if (checked) checkedTrack else uncheckedTrack
            checked -> disabledCheckedTrack
            else -> disabledUncheckedTrack
        },
        animationSpec = TweenSpec<Color>(durationMillis = AnimationDurationMillis),
        label = "m2ClassicSwitchTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            enabled -> if (checked) checkedThumb else uncheckedThumb
            checked -> disabledCheckedThumb
            else -> disabledUncheckedThumb
        },
        animationSpec = TweenSpec<Color>(durationMillis = AnimationDurationMillis),
        label = "m2ClassicSwitchThumb",
    )
    Canvas(Modifier.align(Alignment.Center).requiredSize(SwitchWidth, SwitchHeight)) {
        drawClassicTrack(trackColor, geometry)
    }
    val elevationOverlay = LocalElevationOverlay.current
    val absoluteElevation = LocalAbsoluteElevation.current + elevation
    val resolvedThumbColor = if (thumbColor == surface && elevationOverlay != null) {
        elevationOverlay.apply(thumbColor, absoluteElevation)
    } else {
        thumbColor
    }
    val span = geometry.thumbEnd - geometry.thumbStart
    val thumbOffset = if (isRtl) {
        geometry.thumbEnd - progress * span
    } else {
        geometry.thumbStart + progress * span
    }
    Spacer(
        Modifier
            .align(Alignment.CenterStart)
            .offset { IntOffset(thumbOffset.roundToInt(), 0) }
            .requiredSize(ThumbDiameter)
            .shadow(elevation, CircleShape, clip = false)
            .background(resolvedThumbColor, CircleShape),
    )
}

private fun DrawScope.drawClassicTrack(
    trackColor: Color,
    geometry: ClassicSwitchGeometry,
) {
    drawRoundRect(
        color = trackColor,
        topLeft = Offset(geometry.trackLeft, geometry.trackTop),
        size = Size(width = geometry.trackPathWidth, height = geometry.trackPathHeight),
        cornerRadius = CornerRadius(geometry.trackRadius),
        style = Stroke(width = geometry.strokeWidth),
    )
}

/**
 * Pixel geometry shared by track drawing and thumb anchors; width includes the stroke.
 * Same measurements as TiebaLite's ClassicSwitchGeometry.
 */
internal data class ClassicSwitchGeometry(
    val width: Float,
    val height: Float,
    val trackWidth: Float,
    val trackHeight: Float,
    val strokeWidth: Float,
    val thumbDiameter: Float,
) {
    val trackLeft = (width - trackWidth + strokeWidth) / 2f
    val trackTop = (height - trackHeight + strokeWidth) / 2f
    val trackPathWidth = trackWidth - strokeWidth
    val trackPathHeight = trackHeight - strokeWidth
    val trackRadius = trackPathHeight / 2f
    val thumbStart = trackLeft + trackRadius - thumbDiameter / 2f
    val thumbEnd = trackLeft + trackPathWidth - trackRadius - thumbDiameter / 2f
}

internal val TrackWidth = 36.dp
internal val TrackHeight = 16.dp
internal val TrackStrokeWidth = 2.dp
internal val ThumbDiameter = 24.dp
private val SwitchWidth = 48.dp
private val SwitchHeight = 28.dp
private const val AnimationDurationMillis = 180
private const val SwitchVelocityThreshold = 120f
private val SwitchAnimationSpec = TweenSpec<Float>(durationMillis = AnimationDurationMillis)
