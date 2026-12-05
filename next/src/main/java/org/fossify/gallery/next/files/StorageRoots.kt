package org.fossify.gallery.next.files

import android.content.Context
import android.os.Environment
import java.io.File

/** Primary and mounted secondary storage roots for AllFiles traversal. */
fun storageRoots(context: Context): List<File> {
    val roots = LinkedHashSet<File>()
    Environment.getExternalStorageDirectory()?.let { roots.add(it) }
    context.getExternalFilesDirs(null)?.forEach { filesDir ->
        if (filesDir == null) return@forEach
        // .../Android/data/<pkg>/files → storage root four parents up.
        val root = filesDir.parentFile
            ?.parentFile
            ?.parentFile
            ?.parentFile
        if (root != null) roots.add(root)
    }
    return roots.filter { it.isDirectory }
}
