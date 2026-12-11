package org.fossify.gallery.next.ui

import org.fossify.gallery.next.files.DestinationCheck
import org.fossify.gallery.next.files.DestinationProblem
import org.fossify.gallery.next.files.validateDestination
import org.fossify.gallery.next.index.normalizeAbsolutePath

/** One row in the picker list: a folder the user can enter, or a file they can tick. */
data class PickerEntry(
    val path: String,
    val name: String,
    val isFolder: Boolean,
    val childCount: Int = 0,
    val sizeBytes: Long = 0L,
)

/**
 * Folder browsing model, separated from the Compose screen so the rules can be tested
 * without Android.
 *
 * Two independent parts, on purpose:
 *  - [cursor]   where the user is browsing (breadcrumb position),
 *  - [chosen]   what they have ticked, which may live in folders they are no longer looking at.
 * "Browse A but already ticked B and C" is the whole point of a multi-folder picker, and it
 * breaks the moment those two share one path variable.
 */
data class PickerState(
    val mode: PickerMode,
    val cursor: String,
    val chosenFolders: List<String> = emptyList(),
    val chosenFiles: List<String> = emptyList(),
    val allowFiles: Boolean = false,
    val error: PickerError? = null,
) {
    /** Folders are ticked in order: the first one is the "primary" target. */
    val folderCount: Int get() = chosenFolders.size
    val fileCount: Int get() = chosenFiles.size
    val selecting: Boolean get() = chosenFolders.isNotEmpty() || chosenFiles.isNotEmpty()

    fun isChosenFolder(path: String): Boolean = path in chosenFolders
    fun isChosenFile(path: String): Boolean = path in chosenFiles
}

/** Why the confirm button is off, rendered as one line above the action row. */
enum class PickerError {
    Missing,
    NotDirectory,
    NotWritable,
    Descendant,
    SameParent,
    InRecycle,
    LowSpace,
    NoSelection,
    NotAllowed,
}

/**
 * Tick or untick a folder.
 *
 * Refuses a folder whose ancestor or descendant is already ticked: copying both a folder and
 * something inside it has no correct meaning (the same files would be written twice), and the
 * copy executor treats the destination as a flat list.
 */
fun PickerState.toggleFolder(path: String): PickerState {
    val normalised = normalizeAbsolutePath(path)
    if (normalised in chosenFolders) {
        return copy(chosenFolders = chosenFolders - normalised, error = null)
    }
    if (chosenFolders.any { other -> relatedFolders(normalised, other) }) {
        // A folder and something inside it cannot both be copied: the same files would be
        // written twice, and the executor treats the destination as a flat list.
        return copy(error = PickerError.NotAllowed)
    }
    return copy(chosenFolders = chosenFolders + normalised, error = null)
}

fun PickerState.toggleFile(path: String): PickerState {
    if (!allowFiles) return this
    val normalised = normalizeAbsolutePath(path)
    return if (normalised in chosenFiles) {
        copy(chosenFiles = chosenFiles - normalised)
    } else {
        copy(chosenFiles = chosenFiles + normalised)
    }
}

/** True when one folder contains the other (either direction). */
fun relatedFolders(a: String, b: String): Boolean {
    if (a == b) return true
    val aPrefix = "$a/"
    val bPrefix = "$b/"
    return a.startsWith(bPrefix) || b.startsWith(aPrefix)
}

/** A parent/child pair among the ticked folders, which the picker refuses to keep. */
fun findNestedChoice(folders: List<String>): Pair<String, String>? {
    for (i in folders.indices) {
        for (j in i + 1 until folders.size) {
            if (relatedFolders(folders[i], folders[j])) return folders[i] to folders[j]
        }
    }
    return null
}

/**
 * What the confirm button says for the current state. The label carries the destination, so
 * the user never confirms blind.
 */
data class PickerConfirm(
    val enabled: Boolean,
    val error: PickerError?,
    /** The failing check, so the sheet can show free/needed bytes instead of a bare message. */
    val check: DestinationCheck? = null,
)

/**
 * Validates the current tick against the page. Destination mode validates the ticked folders
 * (or the current cursor when nothing is ticked); source mode only needs a non-empty selection.
 */
fun PickerState.confirmState(
    recycleRoot: String?,
    move: Boolean,
    sources: List<String>,
    neededBytes: Long = -1L,
): PickerConfirm {
    if (mode == PickerMode.Sources) {
        return if (selecting) {
            PickerConfirm(enabled = true, error = null)
        } else {
            PickerConfirm(enabled = false, error = PickerError.NoSelection)
        }
    }
    val targets = chosenFolders.ifEmpty { listOf(cursor) }
    if (targets.isEmpty()) return PickerConfirm(enabled = false, error = PickerError.NoSelection)
    var worst: PickerError? = null
    var worstCheck: DestinationCheck? = null
    for (target in targets) {
        val check = validateDestination(
            destination = target,
            sources = sources,
            move = move,
            recycleRoot = recycleRoot,
            neededBytes = neededBytes,
        )
        val error = check.problem.toPickerError() ?: continue
        worst = error
        worstCheck = check
        // Being inside the source is the one problem the user must fix by navigating, so it
        // wins over the rest of the list.
        if (error == PickerError.Descendant) break
    }
    return PickerConfirm(enabled = worst == null, error = worst, check = worstCheck)
}

fun DestinationProblem.toPickerError(): PickerError? = when (this) {
    DestinationProblem.None -> null
    DestinationProblem.Missing -> PickerError.Missing
    DestinationProblem.NotDirectory -> PickerError.NotDirectory
    DestinationProblem.NotWritable -> PickerError.NotWritable
    DestinationProblem.SameParent -> PickerError.SameParent
    DestinationProblem.Descendant -> PickerError.Descendant
    DestinationProblem.InRecycle -> PickerError.InRecycle
    DestinationProblem.CrossVolume -> null
    DestinationProblem.LowSpace -> PickerError.LowSpace
}

/** Ancestors of [path], outermost first, for the breadcrumb. */
fun crumbsOf(path: String, root: String): List<String> {
    val normalRoot = normalizeAbsolutePath(root)
    val normal = normalizeAbsolutePath(path)
    if (normal == normalRoot) return listOf(normalRoot)
    if (!normal.startsWith("$normalRoot/")) return listOf(normalRoot, normal)
    val relative = normal.removePrefix("$normalRoot/").split('/').filter { it.isNotEmpty() }
    val out = ArrayList<String>(relative.size + 1)
    out.add(normalRoot)
    var acc = normalRoot
    for (part in relative) {
        acc = "$acc/$part"
        out.add(acc)
    }
    return out
}

/** Parent folder of [path], never above [root]. */
fun parentWithin(path: String, root: String): String {
    val normalRoot = normalizeAbsolutePath(root)
    val normal = normalizeAbsolutePath(path)
    if (normal == normalRoot) return normalRoot
    val parent = normal.substringBeforeLast('/', "")
    return if (parent.isEmpty() || parent.length < normalRoot.length) normalRoot else parent
}
