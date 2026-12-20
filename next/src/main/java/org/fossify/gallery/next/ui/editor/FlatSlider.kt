package org.fossify.gallery.next.ui.editor

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Slider as M2Slider
import androidx.compose.material.SliderDefaults as M2SliderDefaults
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import kotlin.math.roundToInt

/**
 * 编辑器滑杆。绘制交给 Material 3 [Slider] 的状态式 API（[rememberSliderState]）。
 *
 * [tickMarkCount] 保留给原调用点。旧实现用它画刻度，拖动本身是连续的；
 * Material [Slider] 的 `steps` 会把值量化成离散档，所以这里保持连续（steps = 0）。
 * 数值仍用 [valueFormat] 显示在滑杆旁。
 */
@Composable
fun FlatSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    @Suppress("UNUSED_PARAMETER") tickMarkCount: Int = 45,
    valueFormat: (Float) -> String = { it.roundToInt().toString() },
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shownValue = if (LocalThemeStyle.current == ThemeStyle.Material2) {
            // M2 Slider is value-driven (no state overload); the caller still owns the value.
            val m2Colors = M2MaterialTheme.colors
            M2Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
                colors = M2SliderDefaults.colors(
                    thumbColor = m2Colors.secondary,
                    activeTrackColor = m2Colors.secondary,
                    inactiveTrackColor = m2Colors.onSurface.copy(alpha = 0.24f),
                ),
            )
            value
        } else {
            // tickMarkCount stays for existing call sites. It used to draw ticks;
            // Slider.steps would quantize the value, so the track stays continuous.
            val sliderState = rememberSliderState(
                value = value,
                steps = 0,
                trackRange = valueRange,
            )
            if (sliderState.value != value) {
                sliderState.value = value
            }
            val sliderModifier = Modifier.weight(1f)
            if (LocalThemeStyle.current == ThemeStyle.Fluent) {
                // Fluent has no Slider: keep M3 Slider painted with bridged Fluent tokens.
                val scheme = MaterialTheme.colorScheme
                M3Slider(
                    state = sliderState,
                    onValueChange = { next ->
                        sliderState.value = next
                        onValueChange(next)
                    },
                    modifier = sliderModifier,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = scheme.primary,
                        activeTrackColor = scheme.primary,
                        inactiveTrackColor = scheme.surfaceContainerHighest,
                    ),
                )
            } else {
                M3Slider(
                    state = sliderState,
                    onValueChange = { next ->
                        sliderState.value = next
                        onValueChange(next)
                    },
                    modifier = sliderModifier,
                )
            }
            sliderState.value
        }
        Text(
            text = valueFormat(shownValue),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
