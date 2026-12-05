package org.fossify.gallery.next.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.collect

/**
 * Registers a predictive-aware back callback that ignores scrub progress and
 * runs [onCommit] when the gesture finishes (or on button back).
 */
@Composable
fun PredictiveBackCommit(
    enabled: Boolean = true,
    onCommit: () -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { }
            onCommit()
        } catch (e: CancellationException) {
            throw e
        }
    }
}
