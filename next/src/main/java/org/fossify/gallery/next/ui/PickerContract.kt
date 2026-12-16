package org.fossify.gallery.next.ui

import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import org.fossify.gallery.next.FolderPickerActivity
import org.fossify.gallery.next.files.ConflictPolicy

/**
 * The folder picker as the host sees it (D057).
 *
 * PickerSelection (what the user ticked) and PickerCursor (where they are browsing) live in
 * [FolderPickerActivity]; the host only sends a request and receives an answer, so neither
 * of those states can leak into the browsing page's own selection.
 */
enum class PickerMode {
    /** Destinations for a copy/move: tick one or more folders. */
    Destination,

    /** Source picker: tick folders, and files when [PickerRequest.allowFiles]. */
    Sources,
}

data class PickerRequest(
    val mode: PickerMode,
    /** Where the picker opens. Empty means the primary storage root. */
    val startPath: String,
    val allowFiles: Boolean = false,
    val title: String? = null,
    /** Files being moved, so the picker can refuse a destination inside them. */
    val sources: List<String> = emptyList(),
    val move: Boolean = false,
    val recycleRoot: String? = null,
) {
    fun toIntent(context: Context): Intent = Intent(context, FolderPickerActivity::class.java).apply {
        putExtra(FolderPickerActivity.EXTRA_MODE, mode.name)
        putExtra(FolderPickerActivity.EXTRA_START, startPath)
        putExtra(FolderPickerActivity.EXTRA_ALLOW_FILES, allowFiles)
        putExtra(FolderPickerActivity.EXTRA_TITLE, title)
        putStringArrayListExtra(FolderPickerActivity.EXTRA_SOURCES, ArrayList(sources))
        putExtra(FolderPickerActivity.EXTRA_MOVE, move)
        putExtra(FolderPickerActivity.EXTRA_RECYCLE, recycleRoot)
    }
}

data class PickerResult(
    /** Ticked folders, in the order they were ticked. */
    val folders: List<String>,
    /** Ticked files; empty when the mode only accepts folders. */
    val files: List<String>,
)

/** Reads a result back. Null when the user backed out. */
fun pickerResultFrom(resultCode: Int, data: Intent?): PickerResult? {
    if (resultCode != android.app.Activity.RESULT_OK || data == null) return null
    return PickerResult(
        folders = data.getStringArrayListExtra(FolderPickerActivity.EXTRA_RESULT_FOLDERS).orEmpty(),
        files = data.getStringArrayListExtra(FolderPickerActivity.EXTRA_RESULT_FILES).orEmpty(),
    )
}

/** Launch a picker and hand the answer to [onPicked]. */
fun ActivityResultLauncher<Intent>.launchPicker(request: PickerRequest, context: Context) {
    launch(request.toIntent(context))
}

/**
 * What the host does with the answer. Copy and move share this shape: the conflict policy is
 * decided later, by the sheet, once the collisions are known.
 */
data class TransferPending(
    val paths: List<String>,
    val move: Boolean,
    val destination: String = "",
    /** Number of incoming names that already exist in [destination]. */
    val conflicts: Int = 0,
    /** Source paths that collide, in incoming order. Empty until the check runs. */
    val colliding: List<String> = emptyList(),
)

/** An album copy/move waiting for the picker's answer. */
data class AlbumTransfer(val path: String, val move: Boolean)
