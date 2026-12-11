package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.videoTimecode

/**
 * Floating transport strip for the in-app player. D047 keeps every control the old
 * scrim band had (seek, four speeds, play/pause/replay) and adds the state the band
 * never showed: the clock, mute and loop. It is a [Surface] rather than a full-width
 * translucent rectangle so it reads as one M3E object over the video matte.
 *
 * The strip is inset from the stage edges and keeps [Slider] mounted while the
 * duration is still unknown: letting the slider appear 250ms after open resized the
 * strip and pushed the video, which read as a second background change.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    // ButtonGroup describes its items in a plain (non-composable) lambda, so the
    // speed labels have to be resolved before it runs.
    val speedLabels = VIDEO_SPEED_CHOICES.map { speed ->
        speed to stringResource(R.string.viewer_video_speed, speed)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = videoTimecode(positionMs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = " / " + videoTimecode(durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                Spacer(modifier = Modifier.weight(1f))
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
            Slider(
                value = positionMs.toFloat().coerceIn(0f, if (hasDuration) durationMs.toFloat() else 0f),
                onValueChange = { value -> onSeek(value.toLong()) },
                valueRange = 0f..(if (hasDuration) durationMs.toFloat() else 1f),
                enabled = hasDuration,
            )
            Row(
                modifier = Modifier.height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ButtonGroup(
                    overflowIndicator = { menuState ->
                        ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    speedLabels.forEach { (speed, label) ->
                        toggleableItem(
                            checked = selectedSpeed == speed,
                            label = label,
                            onCheckedChange = { checked -> if (checked) onSpeed(speed) },
                            weight = 1f,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.size(48.dp),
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
            }
        }
    }
}
