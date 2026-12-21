package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.tokenized.menu.Dialog as FluentDialog
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface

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
    /** M2 only: let text content span the full dialog width (picker rows paint edge to edge). */
    m2FullBleedText: Boolean = false,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val m2 = M2MaterialTheme
        // MD2 dialogs sit on the neutral surface regardless of the M3 containerColor
        // (callers still pass surfaceContainerHigh for the untouched M3E dialog).
        val background = m2.colors.surface
        val highEmphasis = m2.colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
        val hasBodyContent = icon != null || title != null || text != null
        Dialog(onDismissRequest = onDismissRequest) {
            AppDialogSystemBars()
            M2DialogEntrance {
            M2Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .widthIn(min = 280.dp, max = M2Tokens.DialogMaxWidth),
                shape = RoundedCornerShape(M2Tokens.Corner),
                color = background,
                elevation = 24.dp,
            ) {
                // Dialogs opened from a top bar action inherit that slot's content alpha;
                // reset the content locals at the dialog root like the other M2 layers.
                M2LayerLocals {
                    // Classic MD2 dialog metrics reused from TiebaLite's Compose Dialog:
                    // 24dp outer vertical padding, 24dp horizontal content padding, 16dp
                    // between title/content/buttons, right-aligned action row.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = M2Tokens.DialogPadding),
                    ) {
                        if (hasBodyContent) {
                            if (icon != null || title != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = M2Tokens.DialogPadding),
                                ) {
                                    if (icon != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    bottom = if (title != null) {
                                                        M2Tokens.DialogSpacing
                                                    } else {
                                                        0.dp
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CompositionLocalProvider(
                                                LocalContentColor provides highEmphasis,
                                            ) {
                                                icon()
                                            }
                                        }
                                    }
                                    if (title != null) {
                                        CompositionLocalProvider(
                                            LocalContentColor provides highEmphasis,
                                            LocalTextStyle provides m2.typography.h6,
                                        ) {
                                            title()
                                        }
                                    }
                                }
                            }
                            if (text != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            top = if (title != null) {
                                                M2Tokens.DialogSpacing
                                            } else {
                                                0.dp
                                            },
                                        )
                                        .then(
                                            if (m2FullBleedText) {
                                                Modifier
                                            } else {
                                                Modifier.padding(horizontal = M2Tokens.DialogPadding)
                                            },
                                        ),
                                ) {
                                    CompositionLocalProvider(
                                        LocalContentColor provides highEmphasis,
                                        LocalTextStyle provides m2.typography.body1,
                                    ) {
                                        text()
                                    }
                                }
                            }
                        }
                        // MD2 actions: dismiss on the left, confirm on the right, inside the
                        // 24dp keyline; wraps on narrow screens or long translations.
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = M2Tokens.DialogPadding,
                                    end = M2Tokens.DialogPadding,
                                    top = if (hasBodyContent) {
                                        M2Tokens.DialogSpacing
                                    } else {
                                        0.dp
                                    },
                                ),
                            horizontalArrangement = Arrangement.spacedBy(
                                space = 8.dp,
                                alignment = Alignment.End,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (dismissButton != null) {
                                dismissButton()
                            }
                            confirmButton()
                        }
                    }
                }
            }
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent Dialog paints its own token surface (Background2, 8dp corner, Shadow04 and
        // Stroke1 border); callers' containerColor is ignored exactly like on the M2 skin.
        // Labels keep Fluent's own DialogTokens colours (neutral ink, brand accent actions,
        // DangerForeground1 for a destructive label) so the ContentColor override from the
        // button wrapper never bleeds into the button text.
        val typography = FluentTheme.aliasTokens.typography
        val bodyColor = fluentColor(
            FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1],
        )
        val titleStyle = typography[TypographyTokens.Title3].merge(TextStyle(color = bodyColor))
        val bodyStyle = typography[TypographyTokens.Body1].merge(TextStyle(color = bodyColor))
        FluentDialog(
            onDismiss = onDismissRequest,
            dialogProperties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
            ),
            modifier = modifier
                .fillMaxWidth()
                .widthIn(min = FluentTokens.DialogMinWidth, max = FluentTokens.DialogMaxWidth),
        ) {
            AppDialogSystemBars()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FluentTokens.DialogPadding),
                verticalArrangement = Arrangement.spacedBy(FluentTokens.DialogSpacing),
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides bodyColor) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides bodyColor,
                        LocalTextStyle provides titleStyle,
                    ) {
                        title()
                    }
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides bodyColor,
                        LocalTextStyle provides bodyStyle,
                    ) {
                        text()
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 8.dp,
                        alignment = Alignment.End,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (dismissButton != null) {
                        CompositionLocalProvider(
                            LocalContentColor provides bodyColor,
                            LocalTextStyle provides typography[TypographyTokens.Body2Strong].merge(
                                TextStyle(color = bodyColor),
                            ),
                        ) {
                            dismissButton()
                        }
                    }
                    CompositionLocalProvider(
                        LocalContentColor provides bodyColor,
                        LocalTextStyle provides typography[TypographyTokens.Body2Strong].merge(
                            TextStyle(color = bodyColor),
                        ),
                    ) {
                        confirmButton()
                    }
                }
            }
        }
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
        contentPadding = PaddingValues(
            horizontal = M2Tokens.DialogButtonHorizontalPadding,
            vertical = M2Tokens.DialogButtonVerticalPadding,
        ),
        shape = if (LocalThemeStyle.current == ThemeStyle.Material2) {
            RoundedCornerShape(M2Tokens.DialogButtonCorner)
        } else {
            null
        },
        content = content,
    )
}
