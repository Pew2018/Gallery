package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.OutlinedTextField as M2OutlinedTextField
import androidx.compose.material.TopAppBar as M2TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField as M3OutlinedTextField
import androidx.compose.material3.TopAppBar as M3TopAppBar
import androidx.compose.material3.TopAppBarDefaults as M3TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    isError: Boolean = false,
    singleLine: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    supportingText: @Composable (() -> Unit)? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val m2Colors = M2MaterialTheme.colors
        val wrappedLabel = label?.let(::m2WrappedSlot)
        Column(modifier = modifier) {
            M2OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                readOnly = readOnly,
                label = wrappedLabel,
                isError = isError,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                singleLine = singleLine,
            )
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
        isError = isError,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        supportingText = supportingText,
    )
}

/**
 * Small top app bar used by the albums, content grid, selection, search and folder-picker
 * screens. M3E keeps the existing [M3TopAppBar] call (surface container, same insets and slots).
 * M2 uses the real M2 [M2TopAppBar]: 56dp, surface background with 4dp elevation, and M2 h6
 * title / content-alpha emphasis. Slots are wrapped in [M2SlotLocals] so the M3 `Text`/`Icon`
 * composed by call sites read the M2 color and type style.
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
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val m2Colors = M2MaterialTheme.colors
        M2TopAppBar(
            title = { M2TopBarSlotLocals(title) },
            windowInsets = windowInsets,
            modifier = modifier,
            // A null navigation icon lets M2 use the 16dp title keyline; an empty lambda
            // would still reserve the 72dp navigation slot.
            navigationIcon = navigationIcon?.let { icon -> m2WrappedTopBarSlot(icon) },
            actions = {
                M2TopBarSlotLocals { actions() }
            },
            backgroundColor = containerColor,
            contentColor = m2Colors.onSurface,
            elevation = M2Tokens.TopBarElevation,
        )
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
