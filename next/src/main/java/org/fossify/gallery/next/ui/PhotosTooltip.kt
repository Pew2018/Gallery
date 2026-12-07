package org.fossify.gallery.next.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 长按浮现的文字气泡（文档 §11.2 `TooltipBehavior`）。
 *
 * 入场 300ms 五次缓出、scale 0.8→1.0；抬手或超时消失。
 * 长按检测用非消费式手势（[awaitFirstDown] 的 `requireUnconsumed = false`），
 * 所以内部的按钮点击不受影响。
 */
@Composable
fun PhotosTooltip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    var visible by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    val gapPx = with(LocalDensity.current) { 8.dp.roundToPx() }

    Box(
        modifier = modifier
            .onGloballyPositioned {
                val r = it.boundsInWindow()
                anchor = IntRect(
                    r.left.roundToInt(),
                    r.top.roundToInt(),
                    r.right.roundToInt(),
                    r.bottom.roundToInt(),
                )
            }
            .pointerInput(text) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress != null) {
                        visible = true
                        // 抬手或移出后隐藏；Playground 里超时由下面的 LaunchedEffect 兜底
                        waitForUpOrCancellation()
                        visible = false
                    }
                }
            },
    ) {
        content()
    }

    if (visible && anchor.width > 0) {
        LaunchedEffect(Unit) {
            progress.snapTo(0f)
            progress.animateTo(1f, animationSpec = tween(TOOLTIP_SHOW_MS))
        }
        LaunchedEffect(Unit) {
            delay(TOOLTIP_DELAY_MS + TOOLTIP_SHOW_MS + TOOLTIP_AUTO_HIDE_MS)
            visible = false
        }
        Popup(popupPositionProvider = remember(anchor, gapPx) { AboveOrBelowAnchor(anchor, gapPx) }) {
            val t = progress.value
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 3.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = tooltipScale(t)
                    scaleY = tooltipScale(t)
                    alpha = t.coerceIn(0f, 1f)
                },
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * 优先放在锚点上方；上方放不下（工具栏贴顶）则放到下方。
 * 水平居中于锚点，并在窗口内夹紧。
 */
private class AboveOrBelowAnchor(
    private val anchor: IntRect,
    private val gapPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchor.center.x - popupContentSize.width / 2).coerceIn(0, maxX)
        val above = anchor.top - popupContentSize.height - gapPx
        val y = if (above >= 0) {
            above
        } else {
            (anchor.bottom + gapPx).coerceAtMost(
                (windowSize.height - popupContentSize.height).coerceAtLeast(0),
            )
        }
        return IntOffset(x, y)
    }
}
