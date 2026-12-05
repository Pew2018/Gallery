package org.fossify.gallery.next.browse

enum class HomeNavSlot {
    Albums,
    All,
    Favorites,
    Photos,
}

const val MIN_NAV_SLOTS = 2
const val MAX_NAV_SLOTS = 4

val DEFAULT_NAV_SLOTS: List<HomeNavSlot> = listOf(
    HomeNavSlot.Albums,
    HomeNavSlot.All,
    HomeNavSlot.Favorites,
    HomeNavSlot.Photos,
)

/**
 * Keeps a user-ordered selection of two to four known destinations.
 * Unknown tokens are dropped. Duplicates are dropped. Fewer than two
 * valid entries falls back to [DEFAULT_NAV_SLOTS].
 */
fun sanitizeNavSlots(raw: Iterable<String>): List<HomeNavSlot> {
    val parsed = raw.mapNotNull { token ->
        val name = token.trim()
        if (name.isEmpty()) {
            null
        } else {
            runCatching { HomeNavSlot.valueOf(name) }.getOrNull()
        }
    }.distinct()
    return if (parsed.size < MIN_NAV_SLOTS) DEFAULT_NAV_SLOTS else parsed.take(MAX_NAV_SLOTS)
}

fun encodeNavSlots(slots: List<HomeNavSlot>): String =
    sanitizeNavSlots(slots.map { it.name }).joinToString(",")

fun toggleNavSlot(
    current: List<HomeNavSlot>,
    slot: HomeNavSlot,
    enabled: Boolean,
): List<HomeNavSlot> {
    val base = sanitizeNavSlots(current.map { it.name })
    val next = if (enabled) {
        when {
            slot in base -> base
            base.size >= MAX_NAV_SLOTS -> base
            else -> base + slot
        }
    } else if (base.size <= MIN_NAV_SLOTS || slot !in base) {
        base
    } else {
        base.filterNot { it == slot }
    }
    return sanitizeNavSlots(next.map { it.name })
}

fun moveNavSlot(current: List<HomeNavSlot>, index: Int, delta: Int): List<HomeNavSlot> {
    val base = sanitizeNavSlots(current.map { it.name }).toMutableList()
    val to = index + delta
    if (index !in base.indices || to !in base.indices) return base
    val item = base.removeAt(index)
    base.add(to, item)
    return base
}
