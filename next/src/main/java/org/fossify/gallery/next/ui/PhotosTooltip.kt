package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Text as M2Text

/**
 * 长按浮现的文字气泡。
 *
 * 锚点、定位和长按都交给 Material 3 [TooltipBox]：
 * 默认 `enableUserInput` 负责长按 / 悬停 / 键盘焦点，气泡用 [PlainTooltip]。
 * M2 模式下气泡外壳按 MD2 呈现：4dp 圆角、深/浅反色底（#323232 / #E6E6E6）、
 * 12sp 正文与 8dp/16dp 内边距；锚点与手势仍复用 [TooltipBox]。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosTooltip(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberTooltipState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            positioning = TooltipAnchorPosition.Above,
        ),
        tooltip = {
            if (LocalThemeStyle.current == ThemeStyle.Material2) {
                M2LayerLocals {
                    M2TooltipBubble(text = text)
                }
            } else {
                PlainTooltip {
                    Text(
                        text = text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        state = state,
        modifier = modifier,
        content = content,
    )
}

@Composable
private fun M2TooltipBubble(text: String) {
    val light = M2MaterialTheme.colors.isLight
    val container = if (light) Color(0xFF323232) else Color(0xFFE6E6E6)
    val content = if (light) Color.White else Color(0xFF121212)
    Box(
        modifier = Modifier
            .widthIn(max = 200.dp)
            .clip(RoundedCornerShape(M2Tokens.Corner))
            .background(container)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        M2Text(
            text = text,
            style = M2TooltipTextStyle,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
