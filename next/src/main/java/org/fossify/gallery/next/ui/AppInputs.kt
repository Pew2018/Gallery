package org.fossify.gallery.next.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.TopAppBar as M2TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField as M3OutlinedTextField
import androidx.compose.material3.TopAppBar as M3TopAppBar
import androidx.compose.material3.TopAppBarDefaults as M3TopAppBarDefaults
import com.microsoft.fluentui.theme.token.FluentStyle
import com.microsoft.fluentui.theme.token.controlTokens.AppBarSize
import com.microsoft.fluentui.tokenized.AppBar as FluentAppBar
import com.microsoft.fluentui.tokenized.controls.TextField as FluentTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * Outlined text field shared by settings, dialogs, lock forms and the folder picker.
 *
 * M3E forwards the same [androidx.compose.material3.OutlinedTextField] call with the same
 * arguments. M2 draws the real M2 field (4dp outline, M2 label/body scale and outline colors)
 * and renders the M3-only `supportingText` slot underneath with M2 caption type so error hints
 * keep their placement.
 */
@Suppress("DEPRECATION")
@Composable
fun AppOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    singleLine: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    supportingText: @Composable (() -> Unit)? = null,
    /** Fluent: plain-text copies of the slots above (Fluent TextField takes Strings). */
    fluentLabel: String? = null,
    fluentPlaceholder: String? = null,
    fluentSupportingText: String? = null,
    fluentErrorText: String? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val copy = resolveFluentFieldCopy(
            fluentLabel = fluentLabel,
            fluentPlaceholder = fluentPlaceholder,
            fluentSupportingText = fluentSupportingText,
            fluentErrorText = fluentErrorText,
            isError = isError,
        )
        val scheme = MaterialTheme.colorScheme
        Column(modifier = modifier) {
            if (copy.label == null && label != null) {
                // Callers that have not supplied a plain-text label yet keep their slot above
                // the Fluent field so no label is ever dropped.
                CompositionLocalProvider(
                    LocalContentColor provides scheme.onSurfaceVariant,
                    LocalTextStyle provides MaterialTheme.typography.labelMedium,
                ) {
                    label()
                }
            }
            FluentTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                readOnly = readOnly,
                enabled = enabled,
                hintText = copy.hint,
                label = copy.label,
                assistiveText = copy.assistive,
                errorString = copy.error,
                keyboardOptions = keyboardOptions,
                visualTransformation = visualTransformation,
                textFieldContentDescription = copy.contentDescription,
            )
            if (supportingText != null && copy.assistive == null && copy.error == null) {
                // Composable-only supporting slot (no plain-text copy): keep it visible below.
                CompositionLocalProvider(
                    LocalContentColor provides if (isError) scheme.error else scheme.onSurfaceVariant,
                    LocalTextStyle provides MaterialTheme.typography.bodySmall,
                ) {
                    Box(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                        supportingText()
                    }
                }
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val m2Colors = M2MaterialTheme.colors
        val roles = LocalM2Roles.current
        var focused by remember { mutableStateOf(false) }
        val hasLabel = label != null
        val floating = hasLabel && (focused || value.isNotEmpty())
        val borderColor = when {
            isError -> m2Colors.error
            !enabled -> m2Colors.onSurface.copy(alpha = 0.12f)
            focused -> roles.accentText
            else -> m2Colors.onSurface.copy(alpha = 0.42f)
        }
        val labelColor = when {
            isError -> m2Colors.error
            !enabled -> m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
            focused -> roles.accentText
            else -> m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
        }
        val textColor = if (enabled) {
            m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
        } else {
            m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        }
        // Draw the MD2 4dp outlined field directly on BasicTextField instead of the M2
        // material OutlinedTextField, which crashed when composed on the config editor.
        // MD2: 1dp outline at rest, 2dp when focused, resting label 16sp / floating 12sp.
        val outlineWidth = if (focused) 2.dp else 1.dp
        val placeholderColor = if (enabled) {
            m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
        } else {
            m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        }
        Column(modifier = modifier) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .onFocusChanged { focused = it.isFocused }
                    // Draw the outline behind the content so the floating label's surface
                    // background cuts a clean notch instead of the stroke crossing the text.
                    .drawBehind {
                        val stroke = outlineWidth.toPx()
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(M2Tokens.Corner.toPx()),
                            style = Stroke(stroke),
                        )
                    },
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled,
                    readOnly = readOnly,
                    textStyle = M2MaterialTheme.typography.body1.copy(color = textColor),
                    keyboardOptions = keyboardOptions,
                    singleLine = singleLine,
                    visualTransformation = visualTransformation,
                    cursorBrush = SolidColor(if (isError) m2Colors.error else roles.accentText),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 16.dp, vertical = if (floating) 14.dp else 10.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (label != null && !floating) {
                                CompositionLocalProvider(
                                    LocalContentColor provides labelColor,
                                    LocalTextStyle provides M2MaterialTheme.typography.body1,
                                ) {
                                    label()
                                }
                            } else if (placeholder != null && value.isEmpty()) {
                                // With a floating label the placeholder sits in the input
                                // line; without a label it is the only hint for the field.
                                CompositionLocalProvider(
                                    LocalContentColor provides placeholderColor,
                                    LocalTextStyle provides M2MaterialTheme.typography.body1,
                                ) {
                                    placeholder()
                                }
                            }
                            innerTextField()
                        }
                    },
                )
                if (label != null && floating) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = 12.dp, y = (-8).dp)
                            .background(m2Colors.surface, RoundedCornerShape(2.dp))
                            .padding(horizontal = 4.dp),
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides labelColor,
                            LocalTextStyle provides M2MaterialTheme.typography.caption,
                        ) {
                            label()
                        }
                    }
                }
            }
            if (supportingText != null) {
                CompositionLocalProvider(
                    LocalContentColor provides if (isError) {
                        m2Colors.error
                    } else {
                        m2Colors.onSurface.copy(alpha = 0.6f)
                    },
                    LocalTextStyle provides M2MaterialTheme.typography.caption,
                ) {
                    Box(modifier = Modifier.padding(start = 16.dp, top = 4.dp)) {
                        supportingText()
                    }
                }
            }
        }
        return
    }
    M3OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        label = label,
        placeholder = placeholder,
        isError = isError,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        supportingText = supportingText,
    )
}

/**
 * Fluent search bar: Fluent token surface, 4dp corner, 1dp stroke and Fluent icon actions,
 * driven by the caller's [TextFieldState] so clearing/focus stay controlled like the other skins.
 */
@Composable
internal fun AppSearchField(
    textFieldState: TextFieldState,
    hint: String,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val roles = LocalFluentRoles.current
    val shape = RoundedCornerShape(FluentTokens.Corner)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLowest)
            .border(1.dp, scheme.outlineVariant, shape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(org.fossify.gallery.next.R.string.search_back),
            )
        }
        BasicTextField(
            state = textFieldState,
            modifier = (if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .weight(1f)
                .padding(horizontal = 4.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            onKeyboardAction = KeyboardActionHandler {
                onSearch()
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(roles.accentText),
            decorator = TextFieldDecorator { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (textFieldState.text.isEmpty()) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
        if (textFieldState.text.isNotEmpty()) {
            AppIconButton(onClick = { textFieldState.clearText() }) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(org.fossify.gallery.next.R.string.search_clear),
                )
            }
        }
    }
}

/**
 * Top-bar window insets for a page. M3E keeps its existing insets (the home scaffold owns
 * the status bar padding); M2 top bars paint their own status-bar strip, so home pages pass
 * status-bar insets to the bar instead.
 */
@Composable
internal fun appTopBarWindowInsets(default: WindowInsets): WindowInsets =
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        WindowInsets.statusBars
    } else {
        default
    }

/**
 * Small top app bar used by the albums, content grid, selection, search and folder-picker
 * screens. M3E keeps the existing [M3TopAppBar] call (surface container, same insets and slots).
 * M2 uses the real M2 [M2TopAppBar] on the neutral MD2 surface (no seed coloring): 56dp bar
 * with 4dp elevation, 87% ink title/actions and M2 h6 type. Slots are wrapped in
 * [M2TopBarSlotLocals] so call-site `Text`/`Icon` and the icon/text button wrappers read the
 * top-bar foreground role.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = M3TopAppBarDefaults.windowInsets,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    /** Fluent: plain-text title/subtitle for Fluent AppBar (which cannot take composable slots). */
    fluentTitle: String? = null,
    fluentSubtitle: String? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(roles.topBar),
        ) {
            // Fluent AppBar has no windowInsets parameter; paint the status-bar strip first.
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(roles.statusBar),
            )
            if (fluentTitle != null) {
                FluentAppBar(
                    title = fluentTitle,
                    subTitle = fluentSubtitle,
                    appBarSize = AppBarSize.Medium,
                    style = FluentStyle.Neutral,
                    appBarTokens = rememberFluentAppBarTokens(),
                    logo = navigationIcon?.let { icon ->
                        {
                            CompositionLocalProvider(
                                LocalContentColor provides roles.onTopBar,
                                LocalFluentTopBarContentColor provides roles.onTopBar,
                            ) {
                                Box(modifier = Modifier.padding(start = 8.dp)) { icon() }
                            }
                        }
                    },
                    rightAccessoryView = {
                        CompositionLocalProvider(
                            LocalContentColor provides roles.onTopBar,
                            LocalFluentTopBarContentColor provides roles.onTopBar,
                        ) {
                            actions()
                        }
                    },
                )
            } else {
                // Callers whose title is not plain text (view toggle, live search field) keep
                // their composable slots in a Fluent-token bar.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FluentTokens.TopBarHeight)
                        .padding(start = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides roles.onTopBar,
                        LocalFluentTopBarContentColor provides roles.onTopBar,
                    ) {
                        navigationIcon?.invoke()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp, end = 4.dp),
                        ) {
                            title()
                        }
                        actions()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(roles.divider),
                )
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val roles = LocalM2Roles.current
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(roles.topBar),
        ) {
            // M2 bars paint their own status-bar strip so it matches the bar surface. Pages
            // that pass zero insets (M3E lets its Scaffold handle the status bar) used to
            // leave the strip to the page background, which is #FAFAFA in light mode and
            // did not match the white bar. windowInsetsTopHeight subtracts insets already
            // consumed by an ancestor (StandaloneActivityFrame), so this never double-pads.
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(roles.statusBar),
            )
            M2TopAppBar(
                title = { M2TopBarSlotLocals(title) },
                windowInsets = WindowInsets(0),
                // A null navigation icon lets M2 use the 16dp title keyline; an empty lambda
                // would still reserve the 72dp navigation slot.
                navigationIcon = navigationIcon?.let { icon -> m2WrappedTopBarSlot(icon) },
                actions = {
                    M2TopBarSlotLocals { actions() }
                },
                backgroundColor = roles.topBar,
                contentColor = roles.onTopBar,
                elevation = M2Tokens.TopBarElevation,
            )
        }
        return
    }
    M3TopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = { navigationIcon?.invoke() },
        actions = actions,
        windowInsets = windowInsets,
        colors = M3TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
    )
}
