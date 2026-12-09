package org.fossify.gallery.next.security

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-scoped unlock session. Survives rotation, dies with the process, never hits disk. */
class SecurityViewModel : ViewModel() {
    val generation: StateFlow<Int> = generations.asStateFlow()

    fun isUnlocked(kind: LockKind, now: Long): Boolean = session.isUnlocked(kind, now)

    fun unlockUntil(kind: LockKind): Long? = session.unlockUntil(kind)

    fun grant(kind: LockKind, now: Long) {
        session.grant(kind, now)
        generations.value = generations.value + 1
    }

    companion object {
        /** Shared by every activity in this process so a folder window sees the same unlock. */
        private val session = UnlockSession()
        private val generations = MutableStateFlow(0)
    }
}
