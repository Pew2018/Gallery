@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.ButtonDefaults as M2ButtonDefaults
import androidx.compose.material.CircularProgressIndicator as M2CircularProgressIndicator
import androidx.compose.material.LinearProgressIndicator as M2LinearProgressIndicator
import androidx.compose.material.Snackbar as M2Snackbar
import androidx.compose.material.SnackbarDefaults as M2SnackbarDefaults
import androidx.compose.material.Text as M2Text
import androidx.compose.material.TextButton as M2TextButton
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.LinearProgressIndicator as M3LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost as M3SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * Linear progress: M3E keeps the M3 indicator the scan strip and folder picker already use;
 * M2 uses the 4dp M2 indeterminate bar in the shared primary color.
 */
@Composable
fun AppLinearProgressIndicator(modifier: Modifier = Modifier) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2LinearProgressIndicator(modifier = modifier)
        return
    }
    M3LinearProgressIndicator(modifier = modifier)
}

/** The M3 Expressive loading glyph (editor, system screens). M2 uses the 40dp M2 circular spinner. */
@Composable
fun AppLoadingIndicator(modifier: Modifier = Modifier) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2LoadingIndicator(modifier = modifier, extent = 40.dp)
        return
    }
    LoadingIndicator(modifier = modifier)
}

/**
 * The 48dp contained loading glyph (library first load, viewer details). M2 keeps the same 48dp
 * footprint so the surrounding centered box does not shift, with the M2 circular spinner inside.
 */
@Composable
fun AppContainedLoadingIndicator(modifier: Modifier = Modifier) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2LoadingIndicator(modifier = modifier, extent = 48.dp)
        return
    }
    ContainedLoadingIndicator(modifier = modifier)
}

@Composable
private fun M2LoadingIndicator(modifier: Modifier, extent: Dp) {
    Box(
        modifier = modifier.size(extent),
        contentAlignment = Alignment.Center,
    ) {
        M2CircularProgressIndicator()
    }
}

/**
 * Snackbar host used by the viewer frame-export notices. M3E forwards the M3 host unchanged;
 * the M2 branch keeps the M3 [SnackbarHostState] queue/timeout (the viewer's suspend calls do
 * not know about the skin) and renders each current item as the real M2 [M2Snackbar] with the
 * same duration-to-millis rules and action callback.
 */
@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        AppSnackbarHostM2(hostState = hostState, modifier = modifier)
        return
    }
    M3SnackbarHost(hostState = hostState, modifier = modifier)
}

@Composable
private fun AppSnackbarHostM2(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val data = hostState.currentSnackbarData
    val accessibilityManager = LocalAccessibilityManager.current
    LaunchedEffect(data) {
        if (data != null) {
            delay(snackbarDurationMillis(data.visuals, accessibilityManager))
            data.dismiss()
        }
    }
    Box(modifier = modifier) {
        if (data != null) {
            val actionLabel = data.visuals.actionLabel
            val action: (@Composable () -> Unit)? = if (actionLabel != null) {
                {
                    M2TextButton(
                        onClick = { data.performAction() },
                        colors = M2ButtonDefaults.textButtonColors(
                            contentColor = M2SnackbarDefaults.primaryActionColor,
                        ),
                    ) {
                        M2Text(text = actionLabel)
                    }
                }
            } else {
                null
            }
            M2Snackbar(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                action = action,
            ) {
                M2Text(text = data.visuals.message)
            }
        }
    }
}

private fun snackbarDurationMillis(
    visuals: SnackbarVisuals,
    accessibilityManager: AccessibilityManager?,
): Long {
    val original = when (visuals.duration) {
        SnackbarDuration.Indefinite -> Long.MAX_VALUE
        SnackbarDuration.Long -> 10_000L
        SnackbarDuration.Short -> 4_000L
    }
    if (accessibilityManager == null) return original
    return accessibilityManager.calculateRecommendedTimeoutMillis(
        original,
        containsIcons = true,
        containsText = true,
        containsControls = visuals.actionLabel != null,
    )
}
