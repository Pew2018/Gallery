package org.fossify.gallery.next.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.videoTimecode

/**
 * Transport band for the in-app player.
 *
 * Two rows, docked to the page: the clock sits on either side of the slider, and
 * the row under it is play, then the frame-step cluster when that mode is on,
 * then speed, the frame-mode switch, mute and loop at the trailing edge. Play
 * stays at the start and the trailing group stays at the end; the spacer between
 * them absorbs the frame buttons, so opening frame mode does not slide play or
 * the original controls. The band height is fixed, so the video stage does not jump.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoPlaybackBar(
    positionMs: Long,
    durationMs: Long,
    selectedSpeed: Float,
    playing: Boolean,
    ended: Boolean,
    muted: Boolean,
    looping: Boolean,
    frameMode: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    exportEnabled: Boolean,
    onSeek: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    onSpeed: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleMuted: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleFrameMode: () -> Unit,
    onPreviousFrame: () -> Unit,
    onNextFrame: () -> Unit,
    onExportFrame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasDuration = durationMs > 0L
    val speedLabels = VIDEO_SPEED_CHOICES.map { speed ->
        speed to stringResource(R.string.viewer_video_speed, speed)
    }
    var speedMenuOpen by remember { mutableStateOf(false) }
    val playbackStyle = LocalThemeStyle.current
    val material2 = playbackStyle == ThemeStyle.Material2
    val fluent = playbackStyle == ThemeStyle.Fluent
    val m2Roles = LocalM2Roles.current
    val scheme = MaterialTheme.colorScheme
    val divider = when {
        material2 -> m2Roles.divider
        fluent -> scheme.outlineVariant
        else -> scheme.outlineVariant.copy(alpha = 0.6f)
    }
    val bandColor = when {
        material2 -> m2Roles.viewerChrome
        fluent -> scheme.surfaceContainerLowest
        else -> scheme.surfaceContainer
    }
    // Tabular figures so the slider does not shift as the clock ticks.
    val timeStyle = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    BoxWithConstraints(modifier = modifier) {
        val tight = maxWidth < 400.dp
        val side = if (tight) 4.dp else 8.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(VideoTransportHeight)
                .background(bandColor)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawLine(
                        color = divider,
                        start = Offset(0f, stroke / 2f),
                        end = Offset(size.width, stroke / 2f),
                        strokeWidth = stroke,
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .height(TransportScrubRow)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = videoTimecode(positionMs),
                    modifier = Modifier.widthIn(min = 48.dp),
                    style = timeStyle,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
                AppSlider(
                    value = positionMs.toFloat().coerceIn(0f, if (hasDuration) durationMs.toFloat() else 0f),
                    onValueChange = { value -> if (hasDuration) onSeek(value.toLong()) },
                    onValueChangeFinished = onSeekFinished,
                    valueRange = 0f..(if (hasDuration) durationMs.toFloat() else 1f),
                    // Stay in the active colours before the duration arrives. A disabled
                    // track reads as a control that has not shown up yet, then pops to
                    // the real one a moment later.
                    enabled = true,
                    thumbColor = scheme.primary,
                    activeTrackColor = scheme.primary,
                    inactiveTrackColor = scheme.outlineVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = videoTimecode(durationMs),
                    modifier = Modifier.widthIn(min = 48.dp),
                    style = timeStyle,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
            Row(
                modifier = Modifier
                    .height(TransportActionsRow)
                    .padding(horizontal = side),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val playGlyph = when {
                    ended -> PlayGlyph.Replay
                    playing -> PlayGlyph.Pause
                    else -> PlayGlyph.Play
                }
                val playDescription = stringResource(
                    when (playGlyph) {
                        PlayGlyph.Replay -> R.string.viewer_replay
                        PlayGlyph.Pause -> R.string.viewer_pause
                        PlayGlyph.Play -> R.string.viewer_play
                    },
                )
                AppFilledIconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.size(PlayButtonSize),
                    touchTargetSize = PlayButtonTouchTargetSize,
                    contentDescription = playDescription,
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ) {
                    Crossfade(
                        targetState = playGlyph,
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "transport-play",
                    ) { glyph ->
                        Icon(
                            imageVector = when (glyph) {
                                PlayGlyph.Replay -> Icons.Filled.Replay
                                PlayGlyph.Pause -> Icons.Filled.Pause
                                PlayGlyph.Play -> Icons.Filled.PlayArrow
                            },
                            contentDescription = stringResource(
                                when (glyph) {
                                    PlayGlyph.Replay -> R.string.viewer_replay
                                    PlayGlyph.Pause -> R.string.viewer_pause
                                    PlayGlyph.Play -> R.string.viewer_play
                                },
                            ),
                            modifier = Modifier.size(PlayIconSize),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = frameMode,
                    enter = fadeIn(fade) + expandHorizontally(expandFrom = Alignment.Start),
                    exit = fadeOut(fade) + shrinkHorizontally(shrinkTowards = Alignment.Start),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TransportIconButton(
                            image = Icons.Filled.SkipPrevious,
                            description = stringResource(R.string.viewer_frame_previous),
                            enabled = previousEnabled,
                            onClick = onPreviousFrame,
                        )
                        TransportIconButton(
                            image = Icons.Filled.SkipNext,
                            description = stringResource(R.string.viewer_frame_next),
                            enabled = nextEnabled,
                            onClick = onNextFrame,
                        )
                        ExportFrameButton(
                            compact = tight,
                            enabled = exportEnabled,
                            onClick = onExportFrame,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Box {
                    AppTextButton(
                        onClick = { speedMenuOpen = true },
                        modifier = Modifier.widthIn(min = 56.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        contentColor = scheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = stringResource(R.string.viewer_video_speed, selectedSpeed),
                            style = timeStyle,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    ExpressiveDropdownMenu(
                        expanded = speedMenuOpen,
                        onDismissRequest = { speedMenuOpen = false },
                    ) {
                        ExpressiveMenuGroup(index = 0, count = 1) {
                            speedLabels.forEachIndexed { index, (speed, label) ->
                                ExpressiveActionItem(
                                    onClick = {
                                        speedMenuOpen = false
                                        onSpeed(speed)
                                    },
                                    text = label,
                                    icon = null,
                                    index = index,
                                    count = speedLabels.size,
                                    color = if (selectedSpeed == speed) scheme.primary else null,
                                )
                            }
                        }
                    }
                }
                TransportToggle(
                    checked = frameMode,
                    image = ImageVector.vectorResource(R.drawable.ic_scan_frame),
                    description = stringResource(R.string.viewer_frame_mode),
                    onCheckedChange = onToggleFrameMode,
                )
                TransportToggle(
                    checked = muted,
                    image = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    description = stringResource(
                        if (muted) R.string.viewer_video_unmute else R.string.viewer_video_mute,
                    ),
                    onCheckedChange = onToggleMuted,
                )
                TransportToggle(
                    checked = looping,
                    image = Icons.Filled.Repeat,
                    description = stringResource(
                        if (looping) R.string.viewer_video_loop_off else R.string.viewer_video_loop,
                    ),
                    onCheckedChange = onToggleLoop,
                )
            }
        }
    }
}

@Composable
private fun TransportIconButton(
    image: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.let { color ->
        if (enabled) color else color.copy(alpha = 0.38f)
    }
    Box(
        modifier = Modifier
            .size(TransportTargetSize)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = image,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(TransportIconSize),
        )
    }
}

@Composable
private fun TransportToggle(
    checked: Boolean,
    image: ImageVector,
    description: String,
    onCheckedChange: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (checked) scheme.primary else scheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(TransportTargetSize)
            .clip(CircleShape)
            .clickable(role = Role.Switch, onClick = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = image,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(TransportIconSize),
        )
    }
}

@Composable
private fun ExportFrameButton(
    compact: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background = scheme.primaryContainer.let { color ->
        if (enabled) color else color.copy(alpha = 0.38f)
    }
    val foreground = scheme.onPrimaryContainer.let { color ->
        if (enabled) color else color.copy(alpha = 0.38f)
    }
    val description = stringResource(R.string.viewer_frame_export)
    if (compact) {
        Box(
            modifier = Modifier
                .size(TransportTargetSize)
                .clip(CircleShape)
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = description,
                tint = foreground,
                modifier = Modifier.size(TransportIconSize),
            )
        }
    } else {
        Row(
            modifier = Modifier
                .height(TransportTargetSize)
                .clip(RoundedCornerShape(20.dp))
                .background(background)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = description,
                color = foreground,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Scrubber row, then the play / frame / speed / mute / loop row. */
private val TransportScrubRow = 48.dp

/** Tall enough for [PlayButtonSize]. The other controls centre in it. */
private val TransportActionsRow = 56.dp

/** Primary transport control: visual circle diameter and glyph box. */
internal val PlayButtonSize = 48.dp

/**
 * Touch target around [PlayButtonSize]. Fills the action row so taps just outside the
 * drawn circle still hit play/pause, while the visual button stays 48dp.
 */
internal val PlayButtonTouchTargetSize = TransportActionsRow

private enum class PlayGlyph { Play, Pause, Replay }

private val PlayIconSize = 24.dp

private val TransportTargetSize = 40.dp

private val TransportIconSize = 24.dp

/** Height the viewer keeps free for the transport band. */
internal val VideoTransportHeight = TransportScrubRow + TransportActionsRow
