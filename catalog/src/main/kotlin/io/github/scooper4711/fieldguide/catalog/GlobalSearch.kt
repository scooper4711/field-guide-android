package io.github.scooper4711.fieldguide.catalog

/**
 * Search across every category of a system, grouped by category with the first few matches of each, the group
 * with the best match first: entries whose name has every word, as the lists match them, or the catalog's ranked
 * matches of their text.
 *
 * `entries` are every entry of the system, in the order ties are broken: by name.
 */
class GlobalSearch(entries: List<EntrySummary>) {
    /** One category's matches: the first few, and how many there are in all. */
    data class Group(val category: EntryCategory, val entries: List<EntrySummary>, val total: Int)

    private class Named(val entry: EntrySummary) {
        /** The name folded for matching, as `EntryQuery` folds it. */
        val name = TextOrder.folded(entry.name)

        /** The folded name without its quotation marks, so `'Zombie' Flesh Golem` ranks as a name starting "zombie". */
        val ranked = TextOrder.unquoted(name)
    }

    private val named = entries.map(::Named)
    private val entriesByID = entries.asReversed().associateBy { it.id }

    /**
     * Entries whose name contains every word of `text`: names starting with it first, then names with a word
     * starting with each word, then the rest.
     */
    fun byName(text: String, limit: Int = LIMIT): List<Group> {
        val query = TextOrder.folded(text).trim()
        val words = query.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        // Worked out once: the sort asks for a name's rank at every comparison.
        val rankedQuery = TextOrder.unquoted(query)
        val rankedWords = words.map(TextOrder::unquoted)
        val ranked = named.filter { words.all(it.name::contains) }
            .sortedBy { rank(it.ranked, rankedQuery, rankedWords) }
            .map { it.entry }
        return grouped(ranked, limit)
    }

    /** The entries `ids` names, in their order: the catalog's text matches, best first. */
    fun byIDs(ids: List<String>, limit: Int = LIMIT): List<Group> = grouped(ids.mapNotNull(entriesByID::get), limit)

    companion object {
        /** How many matches a group shows. */
        const val LIMIT = 10

        private fun rank(name: String, query: String, words: List<String>): Int {
            if (name.startsWith(query)) return 0
            val starts = words.all { name.startsWith(it) || name.contains(" $it") || name.contains("($it") }
            return if (starts) 1 else 2
        }

        /** `ordered`, best first, by category: each keeping its order, the category of the best match first. */
        private fun grouped(ordered: List<EntrySummary>, limit: Int): List<Group> =
            ordered.groupBy { it.category }.map { (category, entries) ->
                Group(category, entries.take(limit), entries.size)
            }
    }
}
