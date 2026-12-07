package org.fossify.gallery.next.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.fossify.gallery.next.editor.sliderStepValue
import org.fossify.gallery.next.editor.sliderTickAlpha
import org.fossify.gallery.next.editor.sliderValueToPx

/**
 * FlatSlider：自绘滑杆，复刻文档 `07-widgets/flat-slider.md` 的核心规格。
 *
 * 相对原 486 行 View 的精简实现：保留刻度线 + 淡出（48dp + 每 10 格 ×0.5）、
 * 中心刻度线、数值文本、方向锁（5% 宽度归零）、激活/取消旋转（75/150ms）。
 * 惯性（fling）与 dragFriction 灵敏度除数暂以常量代替（编辑器非重点，D014）。
 */
@Composable
fun FlatSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    tickMarkCount: Int = 45,
    valueFormat: (Float) -> String = { it.roundToInt().toString() },
) {
    val density = LocalDensity.current
    val tickColor = MaterialTheme.colorScheme.onSurface
    val centerTickColor = MaterialTheme.colorScheme.primary
    val textColor = MaterialTheme.colorScheme.onSurface
    val textStyle: TextStyle = MaterialTheme.typography.labelLarge.copy(
        fontSize = 14.sp,
        color = textColor,
    )
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val fadeDistancePx = with(density) { 48.dp.toPx() }
    val centerTickHeightPx = with(density) { 20.dp.toPx() }
    val tickLineHeightPx = with(density) { 12.dp.toPx() }
    val tickLineWidthPx = with(density) { 1.dp.toPx() }
    val tickLabelOffsetPx = with(density) { (-5).dp.toPx() }

    var lastNonZeroDelta by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(valueRange, tickMarkCount) {
                detectDragGestures(
                    onDragStart = {
                        lastNonZeroDelta = 0f
                        scope.launch {
                            rotation.snapTo(0f)
                            rotation.animateTo(1f, tween(75))
                        }
                    },
                    onDragEnd = {
                        scope.launch { rotation.animateTo(0f, tween(150)) }
                        lastNonZeroDelta = 0f
                    },
                    onDragCancel = {
                        scope.launch { rotation.animateTo(0f, tween(150)) }
                        lastNonZeroDelta = 0f
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val widthPx = size.width
                    val min = valueRange.start
                    val max = valueRange.endInclusive
                    val step = sliderStepValue(min, max, tickMarkCount)
                    if (step <= 0f) return@detectDragGestures
                    // dragFriction 灵敏度除数固定 2.0（手感减半，layout 用值）
                    val dragFriction = 2.0f
                    val deltaPx = dragAmount.x / dragFriction
                    // 方向锁：首次越过 0 后，偏移 < 5% 宽度则归零
                    val lockedDelta = if (abs(deltaPx) < widthPx * 0.05f && lastNonZeroDelta != 0f) {
                        0f
                    } else {
                        deltaPx
                    }
                    if (lockedDelta != 0f) lastNonZeroDelta = lockedDelta
                    // 像素 → 值
                    val pxPerTick = widthPx / tickMarkCount
                    val valuePerPx = step / pxPerTick
                    val deltaValue = lockedDelta * valuePerPx
                    val newValue = (value + deltaValue).coerceIn(min, max)
                    onValueChange(newValue)
                }
            },
    ) {
        val widthPx = size.width
        val heightPx = size.height
        val halfWidth = widthPx / 2f
        val centerY = heightPx / 2f
        val min = valueRange.start
        val max = valueRange.endInclusive
        val step = sliderStepValue(min, max, tickMarkCount)
        val valuePx = sliderValueToPx(value - min, halfWidth / (tickMarkCount - 1), step)

        // 中心刻度线（20dp 高）
        drawLine(
            color = centerTickColor,
            start = Offset(halfWidth, centerY - centerTickHeightPx / 2f),
            end = Offset(halfWidth, centerY + centerTickHeightPx / 2f),
            strokeWidth = tickLineWidthPx,
        )

        // 刻度线：以当前值为中心，只画 ±halfWidth 范围内的
        val pxPerTick = widthPx / (tickMarkCount - 1).coerceAtLeast(1)
        for (i in 0 until tickMarkCount) {
            val tickPx = i * pxPerTick
            val distance = abs(tickPx - halfWidth)
            val alpha = sliderTickAlpha(distance, halfWidth, fadeDistancePx, i)
            if (alpha <= 0f) continue
            val color = if (tickPx <= valuePx) centerTickColor else tickColor
            drawLine(
                color = color.copy(alpha = alpha),
                start = Offset(tickPx, centerY - tickLineHeightPx / 2f),
                end = Offset(tickPx, centerY + tickLineHeightPx / 2f),
                strokeWidth = tickLineWidthPx,
            )
        }

        // 数值文本（14sp，居中，偏移 -5dp）
        val text = valueFormat(value)
        val layout = textMeasurer.measure(text = text, style = textStyle)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(halfWidth - layout.size.width / 2f, centerY + tickLabelOffsetPx),
        )
    }
}
