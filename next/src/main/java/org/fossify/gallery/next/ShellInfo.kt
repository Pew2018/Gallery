package org.fossify.gallery.next

/**
 * Identity of the stage-0 shell.
 *
 * Deliberately free of Android imports so the unit test can assert it without a device or a
 * Robolectric runtime.
 */
object ShellInfo {
    const val NAME: String = "Gallery"
}
