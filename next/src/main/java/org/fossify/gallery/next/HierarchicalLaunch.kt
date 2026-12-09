package org.fossify.gallery.next

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityOptionsCompat
import org.fossify.gallery.next.ui.SettingsPage
import org.fossify.gallery.next.ui.settingsActivityStack

/**
 * Forward transition only. The close animation is left unset so Android 14+ can
 * play the system predictive-back card when the new activity finishes.
 */
fun hierarchicalActivityOptions(context: Context): ActivityOptionsCompat =
    ActivityOptionsCompat.makeCustomAnimation(
        context,
        R.anim.m3e_activity_enter,
        R.anim.m3e_activity_exit,
    )

fun Context.launchHierarchical(intent: Intent) {
    val options = hierarchicalActivityOptions(this)
    if (this is Activity) {
        startActivity(intent, options.toBundle())
    } else {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }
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
    stack.forEach { step ->
        launchHierarchical(SettingsActivity.intent(this, step))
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
