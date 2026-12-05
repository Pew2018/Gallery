package org.fossify.gallery.next.security

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-scoped unlock session. Survives rotation, dies with the process, never hits disk. */
class SecurityViewModel : ViewModel() {
    private val session = UnlockSession()
    private val generations = MutableStateFlow(0)
    val generation: StateFlow<Int> = generations.asStateFlow()

    fun isUnlocked(kind: LockKind, now: Long): Boolean = session.isUnlocked(kind, now)

    fun unlockUntil(kind: LockKind): Long? = session.unlockUntil(kind)

    fun grant(kind: LockKind, now: Long) {
        session.grant(kind, now)
        generations.value = generations.value + 1
    }
}
