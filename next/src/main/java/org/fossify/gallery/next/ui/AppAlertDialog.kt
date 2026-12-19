package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.AlertDialog as M2AlertDialog
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.TextButton as M2TextButton
import androidx.compose.material.contentColorFor as m2ContentColorFor

/**
 * Dialog shell shared by every alert in the app. The M3E branch forwards to the same
 * Material 3 [androidx.compose.material3.AlertDialog] call sites used before; the M2
 * branch swaps in the real Material 2 dialog (4dp shape, M2 title/body styles, flat
 * elevation) while keeping the same slots and callbacks.
 *
 * M3 has an `icon` slot and a `containerColor`; M2 has neither, so the icon is composed
 * into the title block and `containerColor` becomes `backgroundColor`.
 *
 * Call sites compose Material 3 `Text`/`TextButton`, which read the M3 content color and
 * text style. The M2 branch re-provides both locals around the slots so titles use the M2
 * subtitle style, body text the M2 body2 style, and buttons the M2 content color.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val m2 = M2MaterialTheme
        val background = containerColor ?: m2.colors.surface
        val contentColor = m2ContentColorFor(background)
        val titleStyle = AppTypographyM2.titleMedium.copy(
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.15.sp,
        )
        val bodyStyle = AppTypographyM2.bodyMedium
        val m2Title: (@Composable () -> Unit)? = when {
            icon != null && title != null -> {
                {
                    CompositionLocalProvider(
                        LocalContentColor provides contentColor,
                        LocalTextStyle provides titleStyle,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                icon()
                            }
                            title()
                        }
                    }
                }
            }
            icon != null -> {
                {
                    CompositionLocalProvider(LocalContentColor provides contentColor) {
                        icon()
                    }
                }
            }
            title != null -> {
                {
                    CompositionLocalProvider(
                        LocalContentColor provides contentColor,
                        LocalTextStyle provides titleStyle,
                    ) {
                        title()
                    }
                }
            }
            else -> null
        }
        val m2Text: (@Composable () -> Unit)? = text?.let { slot ->
            {
                CompositionLocalProvider(
                    LocalContentColor provides contentColor,
                    LocalTextStyle provides bodyStyle,
                ) {
                    slot()
                }
            }
        }
        M2AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            title = m2Title,
            text = m2Text,
            shape = m2.shapes.medium,
            backgroundColor = background,
            contentColor = contentColor,
        )
        return
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        containerColor = containerColor ?: AlertDialogDefaults.containerColor,
    )
}

/**
 * Dialog action button: M3E uses the original TextButton, M2 delegates to [AppTextButton]
 * (M2 TextButton with the M3 content color and button text style provided for the label).
 */
@Composable
fun AppDialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    AppTextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}
