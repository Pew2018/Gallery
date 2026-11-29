package org.fossify.gallery.helpers

import androidx.recyclerview.widget.ListUpdateCallback
import androidx.recyclerview.widget.RecyclerView

/**
 * Counts what a [androidx.recyclerview.widget.DiffUtil.DiffResult] actually dispatches while
 * forwarding every notification to the adapter, so diagnostics can tell a pure append from a
 * large reshuffle instead of guessing from item counts alone.
 *
 * The forwarding is deliberately identical to what `DiffResult.dispatchUpdatesTo(adapter)`
 * does internally - one call per operation, in the same order - so behaviour is unchanged.
 */
internal class ListUpdateCounter(
    private val adapter: RecyclerView.Adapter<*>? = null
) : ListUpdateCallback {
    var inserted = 0
        private set
    var removed = 0
        private set
    var moved = 0
        private set
    var changed = 0
        private set
    var firstAffectedPosition = -1
        private set
    var lastAffectedPosition = -1
        private set

    override fun onInserted(position: Int, count: Int) {
        if (count <= 0) return
        inserted += count
        markAffected(position)
        markAffected(position + count - 1)
        adapter?.notifyItemRangeInserted(position, count)
    }

    override fun onRemoved(position: Int, count: Int) {
        if (count <= 0) return
        removed += count
        markAffected(position)
        markAffected(position + count - 1)
        adapter?.notifyItemRangeRemoved(position, count)
    }

    override fun onMoved(fromPosition: Int, toPosition: Int) {
        moved++
        markAffected(fromPosition)
        markAffected(toPosition)
        adapter?.notifyItemMoved(fromPosition, toPosition)
    }

    override fun onChanged(position: Int, count: Int, payload: Any?) {
        if (count <= 0) return
        changed += count
        markAffected(position)
        markAffected(position + count - 1)
        adapter?.notifyItemRangeChanged(position, count, payload)
    }

    val isEmpty: Boolean get() = inserted == 0 && removed == 0 && moved == 0 && changed == 0

    /** Smallest window of positions the diff touched; -1/-1 when nothing changed. */
    val affectedSpan: Int
        get() = if (firstAffectedPosition < 0) 0 else lastAffectedPosition - firstAffectedPosition + 1

    private fun markAffected(position: Int) {
        if (position < 0) return
        if (firstAffectedPosition < 0 || position < firstAffectedPosition) firstAffectedPosition = position
        if (position > lastAffectedPosition) lastAffectedPosition = position
    }
}
