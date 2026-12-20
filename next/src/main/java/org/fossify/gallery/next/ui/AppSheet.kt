@file:OptIn(
    androidx.compose.material.ExperimentalMaterialApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.ModalBottomSheetDefaults as M2ModalBottomSheetDefaults
import androidx.compose.material.ModalBottomSheetLayout as M2ModalBottomSheetLayout
import androidx.compose.material.ModalBottomSheetValue
import androidx.compose.material.rememberModalBottomSheetState as rememberM2ModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * Modal bottom sheet shared by the conflict decision, viewer details, brush color picker, editor
 * resize sheet and editor about sheet.
 *
 * M3E forwards the same M3 [ModalBottomSheet] arguments the call sites used (including its
 * predictive-back/drag dismissal). M2 uses the real M2 [M2ModalBottomSheetLayout] in a
 * full-screen dialog so nested call sites (editor crop/draw panels) still overlay the whole
 * window, with the M2 scrim, 16dp elevation, 300ms slide hide, and the same dismiss callback
 * fired once the sheet reaches Hidden (back, scrim tap, or drag down).
 */
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    skipPartiallyExpanded: Boolean = false,
    shape: Shape = appSheetShape(),
    containerColor: Color = appSheetContainerColor(),
    dragHandle: @Composable (() -> Unit)? = appSheetDragHandle(),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        AppModalBottomSheetM2(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            shape = shape,
            containerColor = containerColor,
            content = content,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent has no modal bottom sheet (its BottomSheet is an in-page overlay): keep the
        // M3 ModalBottomSheet host (back, IME, insets, predictive back) and only paint Fluent
        // tokens: Background2 surface, 8dp top corners, Stroke2 handle and 40% scrim.
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
            shape = shape,
            containerColor = containerColor,
            scrimColor = LocalFluentRoles.current.scrim,
            dragHandle = dragHandle,
            content = content,
        )
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
        shape = shape,
        containerColor = containerColor,
        dragHandle = dragHandle,
        content = content,
    )
}

@Composable
private fun AppModalBottomSheetM2(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    shape: Shape,
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberM2ModalBottomSheetState(
        initialValue = ModalBottomSheetValue.Hidden,
        skipHalfExpanded = true,
    )
    val scope = rememberCoroutineScope()
    var notified by remember { mutableStateOf(false) }
    fun notifyDismiss() {
        if (!notified) {
            notified = true
            onDismissRequest()
        }
    }
    fun hideAndNotify() {
        scope.launch {
            if (sheetState.currentValue != ModalBottomSheetValue.Hidden) {
                runCatching { sheetState.hide() }
            }
            notifyDismiss()
        }
    }
    Dialog(
        onDismissRequest = { hideAndNotify() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            // The M2 layout draws its own scrim; keep the dialog window undimmed.
            scrimAlpha = 0f,
        ),
    ) {
        // The dialog window needs its own system-bar appearance (and must not add the
        // platform dim on top of the M2 scrim drawn below).
        AppDialogSystemBars(zeroDim = true)
        LaunchedEffect(sheetState) {
            // Wait for the dialog's first layout so the sheet anchors exist before animating.
            withFrameNanos { }
            runCatching { sheetState.show() }
        }
        LaunchedEffect(sheetState) {
            var first = true
            snapshotFlow { sheetState.currentValue }.collect { value ->
                if (first) {
                    first = false
                } else if (value == ModalBottomSheetValue.Hidden) {
                    // Scrim tap or drag-to-dismiss hides the sheet inside the M2 layout.
                    notifyDismiss()
                }
            }
        }
        M2ModalBottomSheetLayout(
            modifier = Modifier.fillMaxSize().then(modifier),
            sheetState = sheetState,
            sheetShape = shape,
            sheetElevation = M2ModalBottomSheetDefaults.Elevation,
            sheetBackgroundColor = containerColor,
            // MD2 scrim is always black at 32%. The library default is
            // `MaterialTheme.colors.onSurface.copy(alpha = 0.32f)`, and in a dark M2 theme
            // onSurface is white — it washed the whole stage behind the sheet to gray.
            scrimColor = Color.Black.copy(alpha = M2Tokens.ScrimAlpha),
            sheetContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding(),
                    content = content,
                )
            },
        ) {}
    }
}
