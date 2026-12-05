package org.fossify.gallery.next.files

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import java.io.File

fun fileProviderUri(context: Context, path: String): Uri {
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(path),
    )
}

fun shareMedia(context: Context, paths: List<String>) {
    if (paths.isEmpty()) return
    val uris = ArrayList<Uri>(paths.size)
    for (path in paths) {
        uris.add(fileProviderUri(context, path))
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = mimeGuess(paths.first())
            putExtra(Intent.EXTRA_STREAM, uris.first())
            clipData = ClipData.newUri(context.contentResolver, "media", uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            val clip = ClipData.newUri(context.contentResolver, "media", uris.first())
            for (i in 1 until uris.size) {
                clip.addItem(ClipData.Item(uris[i]))
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, context.getString(org.fossify.gallery.next.R.string.action_share)))
}

fun openWithMedia(context: Context, path: String) {
    val uri = fileProviderUri(context, path)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeGuess(path))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(org.fossify.gallery.next.R.string.action_open_with)))
}

fun setAsMedia(context: Context, path: String) {
    val uri = fileProviderUri(context, path)
    val intent = Intent(Intent.ACTION_ATTACH_DATA).apply {
        setDataAndType(uri, mimeGuess(path))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra("mimeType", mimeGuess(path))
    }
    context.startActivity(Intent.createChooser(intent, context.getString(org.fossify.gallery.next.R.string.action_set_as)))
}

fun copyPathToClipboard(context: Context, path: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("path", path))
    Toast.makeText(context, org.fossify.gallery.next.R.string.action_copied_clipboard, Toast.LENGTH_SHORT).show()
}

fun printImage(context: Context, path: String) {
    val bitmap = BitmapFactory.decodeFile(path)
    if (bitmap == null) {
        Toast.makeText(context, org.fossify.gallery.next.R.string.action_print_failed, Toast.LENGTH_SHORT).show()
        return
    }
    val printer = PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }
    printer.printBitmap(File(path).name, bitmap)
}

fun createShortcutHint(context: Context) {
    Toast.makeText(context, org.fossify.gallery.next.R.string.action_shortcut_hint, Toast.LENGTH_SHORT).show()
}

private fun mimeGuess(path: String): String {
    val ext = path.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return mimeForExtension(ext)
}
