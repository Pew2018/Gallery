package org.fossify.gallery.next.ui

import android.graphics.Color as AndroidColor
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import org.fossify.gallery.next.ui.settings.LocalDarkTheme

/**
 * Shared system-bar appearance for one activity composition.
 *
 * `backdropDark` is null when no full-screen viewer is on top (use the theme's own bar
 * appearance) or the viewer's matte darkness while one is showing. [NextTheme] reads this
 * state and writes the activity window's icon flags from one place; [ViewerScreen] publishes
 * the matte through a DisposableEffect so recomposition can never overwrite it with the
 * theme default.
 */
class SystemBarAppearanceState {
    var backdropDark: Boolean? by mutableStateOf(null)
}

val LocalSystemBarAppearance = staticCompositionLocalOf { SystemBarAppearanceState() }

/**
 * Applies the current backdrop/theme appearance to the Compose Dialog window that hosts this
 * content. Dialog windows do not inherit the activity's WindowInsetsController, and with the
 * activity keeping its launch-time platform theme they can otherwise show dark status-bar
 * icons over a dark scrim after a theme switch.
 *
 * Set [zeroDim] for full-screen sheet dialogs that draw their own 32% black scrim so the
 * platform dialog dim is not applied a second time.
 */
@Suppress("DEPRECATION")
@Composable
internal fun AppDialogSystemBars(zeroDim: Boolean = false) {
    val view = LocalView.current
    val systemBars = LocalSystemBarAppearance.current
    val darkTheme = LocalDarkTheme.current
    val backdropDark = systemBars.backdropDark ?: darkTheme
    SideEffect {
        val window = findDialogWindow(view) ?: return@SideEffect
        if (zeroDim) window.setDimAmount(0f)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !backdropDark
            isAppearanceLightNavigationBars = !backdropDark
        }
    }
}

private fun findDialogWindow(view: View): Window? {
    var current: Any? = view
    while (current != null) {
        if (current is DialogWindowProvider) return current.window
        current = (current as? View)?.parent
    }
    return null
}
