package org.fossify.gallery.next

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import org.fossify.gallery.next.ui.SettingsPage
import org.fossify.gallery.next.ui.settingsActivityStack

/**
 * Starts [intent] with no activity options.
 *
 * A custom [ActivityOptions] bundle is a framework transition. On Android 14+
 * that kind of transition cannot be seeked, so the system predictive-back card
 * is skipped, and the options can stick to a later close (the old slide plays
 * again, or the card is missing). The opened activity installs its own open
 * animation in [ComponentActivity.installHierarchicalTransitions].
 */
fun Context.launchHierarchical(intent: Intent) {
    if (this !is Activity) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}

/**
 * Opaque forward slide for this activity, and an explicit empty close so a
 * previous custom exit cannot stay installed.
 *
 * Android 14+ plays the system predictive-back card when the close exit
 * animation is 0. [animateOpen] is false for settings ancestors started in the
 * same frame as the page on top of them: animating each of those opens stacks
 * window transitions and is what leaves a stale close animation behind.
 */
fun ComponentActivity.installHierarchicalTransitions(animateOpen: Boolean = true) {
    if (Build.VERSION.SDK_INT >= 34) {
        if (animateOpen) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                R.anim.m3e_activity_enter,
                R.anim.m3e_activity_exit,
            )
        } else {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
        }
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        return
    }
    if (!animateOpen) return
    @Suppress("DEPRECATION")
    overridePendingTransition(R.anim.m3e_activity_enter, R.anim.m3e_activity_exit)
}

/**
 * Toolbar and in-app back. Goes through the dispatcher so an idle activity
 * finishes with the same close transition as the system gesture. A selection
 * or the viewer still owns the callback and runs first.
 */
fun ComponentActivity.performSystemBack() {
    onBackPressedDispatcher.onBackPressed()
}

/**
 * Opens [page] with each ancestor already on the back stack, so system back
 * walks Theme colors → Appearance → Settings the way the in-app stack did.
 * A settings activity that is already showing an ancestor only starts [page].
 */
internal fun Context.launchSettings(page: SettingsPage) {
    val stack = settingsActivityStack(page)
    if (this is SettingsActivity) {
        launchHierarchical(SettingsActivity.intent(this, page))
        return
    }
    stack.forEachIndexed { index, step ->
        launchHierarchical(
            SettingsActivity.intent(
                context = this,
                page = step,
                suppressOpenAnimation = index != stack.lastIndex,
            ),
        )
    }
}

fun ComponentActivity.galleryEdgeToEdge() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.auto(
            lightScrim = AndroidColor.TRANSPARENT,
            darkScrim = AndroidColor.TRANSPARENT,
        ),
        navigationBarStyle = SystemBarStyle.auto(
            lightScrim = AndroidColor.TRANSPARENT,
            darkScrim = AndroidColor.TRANSPARENT,
        ),
    )
}
