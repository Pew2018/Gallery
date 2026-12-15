package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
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
 * slider, and the row under it is play, then speed, mute and loop at the trailing
 * edge. The band is full width, has no corner radius and no elevation, and the
 * viewer reserves [VideoTransportHeight] under the picture so the band never covers
 * the video. A hairline on the top edge is the same separator the other docked bars use.
 *
 * Play is the primary control, so it is a large filled button whose touch target is
 * the button itself. Speed is one trailing label that opens a menu: four chips across
 * the row made a secondary choice the loudest thing on the band.
 *
 * The slider stays mounted before the duration is known. Letting it appear later
 * resized the band and pushed the video.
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
    var speedMenuOpen by remember { mutableStateOf(false) }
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledIconButton(
                onClick = onTogglePlay,
                modifier = Modifier.size(PlayButtonSize),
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
                    modifier = Modifier.size(PlayIconSize),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Box {
                TextButton(
                    onClick = { speedMenuOpen = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.viewer_video_speed, selectedSpeed),
                        style = timeStyle,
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
                                color = if (selectedSpeed == speed) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    null
                                },
                            )
                        }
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

/** Tall enough for [PlayButtonSize]. The mute and loop buttons centre in it. */
private val TransportActionsRow = 56.dp

/** Primary transport control. The layout size is the touch target. */
private val PlayButtonSize = 56.dp

private val PlayIconSize = 28.dp

/** Height the viewer keeps free for the transport band (D076). */
internal val VideoTransportHeight = TransportScrubRow + TransportActionsRow
