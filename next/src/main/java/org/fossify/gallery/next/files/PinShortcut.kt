package org.fossify.gallery.next.files

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import org.fossify.gallery.next.NextActivity
import org.fossify.gallery.next.R
import java.io.File

const val EXTRA_SHORTCUT_MEDIA_PATH = "org.fossify.gallery.next.EXTRA_SHORTCUT_MEDIA_PATH"

/** Builds a launcher shortcut that opens [path] via VIEW in [NextActivity]. */
fun buildMediaShortcutInfo(
    context: Context,
    path: String,
): ShortcutInfoCompat {
    val label = File(path).name.ifBlank { path }
    val intent = Intent(context, NextActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        putExtra(EXTRA_SHORTCUT_MEDIA_PATH, path)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return ShortcutInfoCompat.Builder(context, "media:${path.hashCode()}")
        .setShortLabel(label.take(20))
        .setLongLabel(label)
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_launcher_foreground))
        .setIntent(intent)
        .build()
}

/**
 * Requests the launcher to pin a shortcut for [path].
 * Shows a Chinese toast when the launcher does not support pinning or rejects the request.
 */
fun requestPinMediaShortcut(context: Context, path: String): Boolean {
    if (path.isBlank()) {
        Toast.makeText(context, R.string.action_shortcut_failed, Toast.LENGTH_SHORT).show()
        return false
    }
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
        Toast.makeText(context, R.string.action_shortcut_unsupported, Toast.LENGTH_SHORT).show()
        return false
    }
    val info = buildMediaShortcutInfo(context, path)
    val ok = ShortcutManagerCompat.requestPinShortcut(context, info, null)
    if (!ok) {
        Toast.makeText(context, R.string.action_shortcut_failed, Toast.LENGTH_SHORT).show()
    }
    return ok
}
