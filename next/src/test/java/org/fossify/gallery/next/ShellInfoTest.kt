package org.fossify.gallery.next

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the only user-visible fact this stage ships: the shell is called Gallery.
 *
 * Runs on the JVM: it touches no Android framework class, so `:next:testDebugUnitTest` really
 * exercises it instead of skipping it.
 */
class ShellInfoTest {

    @Test
    fun shellIsNamedGallery() {
        assertEquals("Gallery", ShellInfo.NAME)
    }

    @Test
    fun shellNameIsNotBlank() {
        assertTrue(ShellInfo.NAME.isNotBlank())
    }
}
