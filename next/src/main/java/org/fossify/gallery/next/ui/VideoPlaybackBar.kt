package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.videoTimecode

/**
 * Transport band for the in-app player.
 *
 * Two rows, docked to the page (D051, D076): the clock sits on either side of the
 * slider, and play, speed, mute and loop share the row under it. The band is full
 * width, has no corner radius and no elevation, and the viewer reserves
 * [VideoTransportHeight] under the picture so the band never covers the video.
 * A hairline on the top edge is the same separator the other docked bars use.
 *
 * The slider stays mounted before the duration is known. Letting it appear later
 * resized the band and pushed the video.
 *
 * The speeds are plain chips laid out here rather than a ButtonGroup
 * `toggleableItem` row: the group gives every item a weighted slot but centres the
 * label against a wider box, which left the label visibly right of the pill it was
 * selected in. Sizing the pill and the label from the same [Box] keeps them centred.
 */
@Composable
fun VideoPlaybackBar(
    positionMs: Long,
    durationMs: Long,
    selectedSpeed: Float,
    playing: Boolean,
    ended: Boolean,
    muted: Boolean,
    looping: Boolean,
    onSeek: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleMuted: () -> Unit,
    onToggleLoop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasDuration = durationMs > 0L
    val speedLabels = VIDEO_SPEED_CHOICES.map { speed ->
        speed to stringResource(R.string.viewer_video_speed, speed)
    }
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    // Tabular figures so the slider does not shift as the clock ticks.
    val timeStyle = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(VideoTransportHeight)
            .background(MaterialTheme.colorScheme.surfaceContainer)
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
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
            Slider(
                value = positionMs.toFloat().coerceIn(0f, if (hasDuration) durationMs.toFloat() else 0f),
                onValueChange = { value -> if (hasDuration) onSeek(value.toLong()) },
                valueRange = 0f..(if (hasDuration) durationMs.toFloat() else 1f),
                // Stay in the active colours before the duration arrives. A disabled
                // track reads as a control that has not shown up yet, then pops to
                // the real one a moment later.
                enabled = true,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = videoTimecode(durationMs),
                modifier = Modifier.widthIn(min = 48.dp),
                style = timeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
        Row(
            modifier = Modifier
                .height(TransportActionsRow)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = when {
                        ended -> Icons.Filled.Replay
                        playing -> Icons.Filled.Pause
                        else -> Icons.Filled.PlayArrow
                    },
                    contentDescription = stringResource(
                        when {
                            ended -> R.string.viewer_replay
                            playing -> R.string.viewer_pause
                            else -> R.string.viewer_play
                        },
                    ),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(SpeedChipHeight)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(SpeedChipGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                speedLabels.forEach { (speed, label) ->
                    val checked = selectedSpeed == speed
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
                            )
                            .selectable(
                                selected = checked,
                                role = Role.RadioButton,
                                onClick = { onSpeed(speed) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            // Fill the chip and centre the glyphs inside it, so the
                            // label cannot drift off the pill by a padding's worth.
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (checked) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            IconToggleButton(checked = muted, onCheckedChange = { onToggleMuted() }) {
                Icon(
                    imageVector = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    contentDescription = stringResource(
                        if (muted) R.string.viewer_video_unmute else R.string.viewer_video_mute,
                    ),
                )
            }
            IconToggleButton(checked = looping, onCheckedChange = { onToggleLoop() }) {
                Icon(
                    imageVector = Icons.Filled.Repeat,
                    contentDescription = stringResource(
                        if (looping) R.string.viewer_video_loop_off else R.string.viewer_video_loop,
                    ),
                )
            }
        }
    }
}

/** Scrubber row, then the play / speed / mute / loop row. */
private val TransportScrubRow = 48.dp
private val TransportActionsRow = 48.dp

/** Height of one speed chip, matching the small toggle button. */
private val SpeedChipHeight = 40.dp

/** Chips sit closer than the 12dp a ButtonGroup inserts, so four labels fit a 360dp screen. */
private val SpeedChipGap = 4.dp

/** Height the viewer keeps free for the transport band (D076). */
internal val VideoTransportHeight = TransportScrubRow + TransportActionsRow
