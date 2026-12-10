package org.fossify.gallery.next.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.view.View
import android.widget.RemoteViews
import java.io.File
import org.fossify.gallery.next.NextActivity
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.browse.isPathHidden
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.peekAppSettings

class FolderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        Thread {
            try {
                for (id in appWidgetIds) {
                    updateWidget(context, appWidgetManager, id)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(FOLDER_WIDGET_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (id in appWidgetIds) {
            for (key in removeWidgetBindingKeys(id)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FolderWidgetProvider::class.java))
            if (ids.isEmpty()) return
            update(context, ids)
        }

        fun update(context: Context, ids: IntArray) {
            val appContext = context.applicationContext
            Thread {
                val manager = AppWidgetManager.getInstance(appContext)
                for (id in ids) {
                    updateWidget(appContext, manager, id)
                }
            }.start()
        }
    }
}

internal fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
    // Widget text must follow the in-app language, not the system locale.
    val texts = context.widgetLocale()
    val prefs = context.getSharedPreferences(FOLDER_WIDGET_PREFS, Context.MODE_PRIVATE)
    val binding = readWidgetBinding(preferenceStrings(prefs.all), widgetId)
    val views = RemoteViews(context.packageName, R.layout.widget_folder)
    if (binding == null) {
        views.setViewVisibility(R.id.widget_cover, View.GONE)
        views.setViewVisibility(R.id.widget_name, View.GONE)
        views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
        views.setTextViewText(R.id.widget_empty, texts.getString(R.string.widget_folder_missing))
        manager.updateAppWidget(widgetId, views)
        return
    }
    val folderPath = binding.folderPath
    val directoryExists = File(folderPath).isDirectory
    // A hidden folder must not advertise itself on the home screen. Reported as
    // missing on purpose: the widget should not reveal that the folder still
    // exists behind the hidden-items lock.
    val hidden = isBoundFolderHidden(context, folderPath)
    val cover = if (directoryExists && !hidden) lookupCover(context, folderPath) else null
    val model = renderFolderWidget(
        folderPath = folderPath,
        showName = binding.showName,
        directoryExists = directoryExists && !hidden,
        coverPath = cover,
    )
    if (model.missing) {
        views.setViewVisibility(R.id.widget_cover, View.GONE)
        views.setViewVisibility(R.id.widget_name, View.GONE)
        views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
        views.setTextViewText(R.id.widget_empty, texts.getString(R.string.widget_folder_missing))
    } else {
        views.setViewVisibility(R.id.widget_empty, View.GONE)
        views.setViewVisibility(R.id.widget_cover, View.VISIBLE)
        val bitmap = model.coverPath?.let { decodeCover(it) }
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.widget_cover, bitmap)
        } else {
            views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
        }
        if (model.title == null) {
            views.setViewVisibility(R.id.widget_name, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_name, View.VISIBLE)
            views.setTextViewText(R.id.widget_name, model.title)
        }
    }
    views.setOnClickPendingIntent(R.id.widget_root, openFolderIntent(context, widgetId, folderPath))
    try {
        manager.updateAppWidget(widgetId, views)
    } catch (_: Exception) {
        // The host may drop a widget while we are drawing it.
    }
}

private fun Context.widgetLocale(): Context =
    wrapAppLanguage(peekAppSettings(File(filesDir, "userdata")))

/**
 * True when the bound folder is hidden. Reads the same store the library does,
 * on the background thread [updateWidget] already runs on.
 */
private fun isBoundFolderHidden(context: Context, folderPath: String): Boolean {
    val state = FileFolderUserStore(File(context.filesDir, "userdata")).state.value
    return isPathHidden(folderPath, state.hiddenPaths)
}

private fun lookupCover(context: Context, folderPath: String): String? {
    val snapshot = FileSnapshotCache(File(context.filesDir, "index")).read()
    val auto = snapshot?.folders?.find { it.path == folderPath }?.coverPath
    return widgetCoverPath(
        folderPath = folderPath,
        snapshotCover = auto,
        fileExists = { path -> File(path).isFile },
    )
}

private fun decodeCover(path: String): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    val sample = bitmapSampleSize(bounds.outWidth, bounds.outHeight, MAX_COVER_EDGE)
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, opts)
}

private fun openFolderIntent(context: Context, widgetId: Int, folderPath: String): PendingIntent {
    val intent = Intent(context, NextActivity::class.java).apply {
        action = ACTION_OPEN_FOLDER
        putExtra(EXTRA_FOLDER_PATH, folderPath)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getActivity(context, widgetId, intent, flags)
}

private const val MAX_COVER_EDGE = 512
