package org.fossify.gallery.next.ui.editor

import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import org.fossify.gallery.next.R
import org.fossify.gallery.next.editor.BrushPaletteMemory
import org.fossify.gallery.next.editor.HsvColor
import org.fossify.gallery.next.editor.argbToHsv
import org.fossify.gallery.next.editor.brushContentOn
import org.fossify.gallery.next.editor.formatBrushHex
import org.fossify.gallery.next.editor.hsvToArgb
import org.fossify.gallery.next.editor.parseBrushHex
import org.fossify.gallery.next.ui.M2Tokens
import org.fossify.gallery.next.ui.appSheetContainerColor
import org.fossify.gallery.next.ui.appSheetDragHandle
import org.fossify.gallery.next.ui.appSheetShape
import org.fossify.gallery.next.ui.AppButton
import org.fossify.gallery.next.ui.AppSlider
import org.fossify.gallery.next.ui.AppTextButton
import org.fossify.gallery.next.ui.AppModalBottomSheet
import org.fossify.gallery.next.ui.AppSheetTitle
import org.fossify.gallery.next.ui.M2SliderPreference
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.foundation.BorderStroke

/**
 * Custom brush colour: an HSV wheel, a brightness slider and a hex field (D054).
 *
 * The wheel keeps hue and saturation as its own state instead of round-tripping through
 * ARGB: a black or white pick collapses the hue to red, and the thumb then jumps while the
 * finger is still on the dial. Every edit writes all three views — wheel, slider, hex — so
 * the user can start from either one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrushColorSheet(
    initialArgb: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    var hsv by remember { mutableStateOf(argbToHsv(initialArgb)) }
    var hexText by remember { mutableStateOf(formatBrushHex(initialArgb)) }
    var hexInvalid by remember { mutableStateOf(false) }
    val recent = remember { BrushPaletteMemory.recent() }
    val argb = hsvToArgb(hsv.hue, hsv.saturation, hsv.value)

    fun applyColor(next: HsvColor) {
        hsv = next
        hexText = formatBrushHex(hsvToArgb(next.hue, next.saturation, next.value))
        hexInvalid = false
    }

    fun applyHex(text: String) {
        hexText = text
        val parsed = parseBrushHex(text)
        if (parsed == null) {
            hexInvalid = text.length > 1
            return
        }
        hexInvalid = false
        val fromHex = argbToHsv(parsed)
        // Keep the current value when the typed colour has no hue to offer (black/white).
        hsv = if (fromHex.saturation == 0f) hsv.copy(saturation = 0f, value = fromHex.value) else fromHex
    }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = true,
        shape = appSheetShape(),
        containerColor = appSheetContainerColor(MaterialTheme.colorScheme.surfaceContainerLow),
        dragHandle = appSheetDragHandle(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = if (LocalThemeStyle.current == ThemeStyle.Material2) 16.dp else 24.dp)
                .then(
                    if (LocalThemeStyle.current == ThemeStyle.Material2) {
                        Modifier.padding(bottom = 4.dp)
                    } else {
                        Modifier
                    },
                ),
        ) {
            AppSheetTitle(text = stringResource(R.string.edit_color_title))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color(argb), CircleShape)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        ),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = formatBrushHex(argb),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = stringResource(R.string.edit_color_hex),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ColorWheel(
                hsv = hsv,
                modifier = Modifier
                    .padding(top = 20.dp)
                    .size(200.dp)
                    .align(Alignment.CenterHorizontally),
                onChange = { hue, saturation -> applyColor(hsv.copy(hue = hue, saturation = saturation)) },
            )
            if (LocalThemeStyle.current == ThemeStyle.Material2) {
                M2SliderPreference(
                    title = stringResource(R.string.edit_color_brightness),
                    value = hsv.value,
                    onValueChange = { applyColor(hsv.copy(value = it)) },
                    valueText = "${(hsv.value * 100f).roundToInt()}%",
                    valueRange = 0f..1f,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                Text(
                    text = stringResource(R.string.edit_color_brightness),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
                AppSlider(
                    value = hsv.value,
                    onValueChange = { applyColor(hsv.copy(value = it)) },
                    valueRange = 0f..1f,
                )
            }
            HexField(value = hexText, onValueChange = ::applyHex)
            if (hexInvalid) {
                Text(
                    text = stringResource(R.string.edit_color_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (recent.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.edit_color_recent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recent.forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(swatch), CircleShape)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .pointerInput(swatch) {
                                    awaitEachGesture {
                                        awaitFirstDown()
                                        applyColor(argbToHsv(swatch))
                                    }
                                },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.album_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppButton(
                    onClick = {
                        BrushPaletteMemory.remember(argb)
                        onPick(argb)
                        onDismiss()
                    },
                ) {
                    Text(text = stringResource(R.string.edit_color_apply))
                }
            }
        }
    }
}

/**
 * Hue by angle, saturation by radius, brightness applied as a dim layer so the dial always
 * shows the colour the brush will actually paint. The thumb is a two-ring marker: a light
 * ring inside a dark one, so it stays visible on black, white and every hue.
 */
@Composable
private fun ColorWheel(
    hsv: HsvColor,
    modifier: Modifier = Modifier,
    onChange: (hue: Float, saturation: Float) -> Unit,
) {
    val hueStops = remember {
        List(13) { index -> Color(hsvToArgb(index * 30f, 1f, 1f)) }
    }
    Canvas(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun update(position: Offset) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dx = position.x - center.x
                    val dy = position.y - center.y
                    val radius = minOf(size.width, size.height) / 2f
                    val saturation = if (radius <= 0f) 0f else (hypot(dx, dy) / radius).coerceIn(0f, 1f)
                    val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    onChange((degrees + 360f) % 360f, saturation)
                }
                update(down.position)
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.pressed } ?: break
                    update(change.position)
                    change.consume()
                } while (event.changes.any { it.pressed })
            }
        },
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(brush = Brush.sweepGradient(hueStops, center), radius = radius, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        if (hsv.value < 1f) {
            drawCircle(color = Color.Black.copy(alpha = 1f - hsv.value), radius = radius, center = center)
        }
        val angle = Math.toRadians(hsv.hue.toDouble())
        val distance = radius * hsv.saturation
        val thumb = Offset(
            center.x + (cos(angle) * distance).toFloat(),
            center.y + (sin(angle) * distance).toFloat(),
        )
        drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 11.dp.toPx(), center = thumb, style = Stroke(4.dp.toPx()))
        drawCircle(color = Color.White, radius = 11.dp.toPx(), center = thumb, style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun HexField(value: String, onValueChange: (String) -> Unit) {
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val shape = RoundedCornerShape(if (material2) 4.dp else 16.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(top = 4.dp),
        shape = shape,
        color = if (material2) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        border = if (material2) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.edit_color_hex),
                style = if (material2) {
                    M2MaterialTheme.typography.body2
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = if (material2) {
                    M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(modifier = Modifier.width(12.dp))
            BasicTextField(
                value = value,
                onValueChange = { raw ->
                    val digits = raw.removePrefix("#").filter { it.isLetterOrDigit() }.take(6)
                    onValueChange("#$digits")
                },
                singleLine = true,
                textStyle = if (material2) {
                    M2MaterialTheme.typography.subtitle1.copy(
                        color = M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                } else {
                    MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp,
                    )
                },
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                ),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Colour of the check mark drawn on a selected swatch. */
internal fun swatchContentColor(argb: Int): Color = Color(brushContentOn(argb))
