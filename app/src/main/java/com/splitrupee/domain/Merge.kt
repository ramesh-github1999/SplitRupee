package com.splitrupee.domain

/**
 * Merges two copies of the same group (e.g. yours and a friend's shared copy).
 * Every item has a unique id; when both sides have it, the most recently updated wins.
 * Deletions are kept as "deleted" markers so they carry across phones too.
 */
object Merge {
    fun groups(a: Group, b: Group): Group {
        require(a.id == b.id) { "Different groups" }
        val newer = if (b.updatedAt > a.updatedAt) b else a
        return Group(
            id = a.id,
            name = newer.name,
            updatedAt = maxOf(a.updatedAt, b.updatedAt),
            members = byId(a.members, b.members, { it.id }, { it.updatedAt }),
            expenses = byId(a.expenses, b.expenses, { it.id }, { it.updatedAt })
                .sortedBy { it.createdAt },
            settlements = byId(a.settlements, b.settlements, { it.id }, { it.updatedAt })
                .sortedBy { it.createdAt },
        )
    }

    private fun <T> byId(a: List<T>, b: List<T>, id: (T) -> String, updated: (T) -> Long): List<T> {
        val out = LinkedHashMap<String, T>()
        for (item in a + b) {
            val existing = out[id(item)]
            if (existing == null || updated(item) > updated(existing)) out[id(item)] = item
        }
        return out.values.toList()
    }
}
