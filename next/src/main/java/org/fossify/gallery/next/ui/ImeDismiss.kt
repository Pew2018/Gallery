package org.fossify.gallery.next.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Fully dismisses the soft keyboard and drops focus from whatever field was active.
 *
 * `KeyboardController.hide()` alone only requests a hide; a search field that keeps focus
 * can bring the IME straight back (for example when the viewer overlay opens on top of
 * the search results in the same window). Clearing focus across the window plus an
 * explicit insets-controller hide makes the dismissal stick, and leaving the field
 * unfocused means returning from the viewer does not pop the keyboard up again.
 */
internal fun dismissIme(view: View, focusManager: FocusManager?, keyboard: SoftwareKeyboardController?) {
    focusManager?.clearFocus(force = true)
    keyboard?.hide()
    view.clearFocus()
    val imm = view.context.getSystemService(InputMethodManager::class.java)
    imm?.hideSoftInputFromWindow(view.windowToken, 0)
    runCatching {
        val activity = view.context.findActivity() ?: return@runCatching
        WindowCompat.getInsetsController(activity.window, view).hide(WindowInsetsCompat.Type.ime())
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun rememberImeDismisser(): () -> Unit {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(view, focusManager, keyboard) {
        { dismissIme(view, focusManager, keyboard) }
    }
}
