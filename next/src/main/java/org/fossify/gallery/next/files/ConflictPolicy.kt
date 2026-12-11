package org.fossify.gallery.next.files

import java.io.File

/**
 * What to do when a copy or a move finds a name that already exists in the destination.
 *
 * The user picks one of these per operation; the picker asks every time a conflict is
 * found, with an "apply to all" switch so a batch does not turn into twenty dialogs.
 */
enum class ConflictPolicy {
    /** Keep both. The incoming item gets ` (1)`, ` (2)`, … via [uniqueDestination]. */
    Rename,

    /** Leave the destination alone and do not touch the source during a copy. */
    Skip,

    /**
     * Replace the destination item. Nothing is moved to the recycle bin, so this is not
     * recoverable; the UI says so in red before it runs. When the executor is called
     * without a policy it falls back to [Rename], the safe default.
     */
    Replace,
}

/**
 * Which entries in [destination] already collide with [names]. Read-only; used by the host
 * to decide whether it has to ask the user before running the change.
 */
fun findConflicts(destination: File, names: Collection<String>): List<String> =
    names.filter { name -> File(destination, name).exists() }
