package io.github.scooper4711.fieldguide.catalog

/** How a list is narrowed and ordered: name search, level range, chosen facet values and sort. */
data class EntryQuery(
    val text: String = "",
    /** When true, `text` is matched against the entries' whole text by the catalog instead of their names. */
    val searchesText: Boolean = false,
    val minimumLevel: Int? = null,
    val maximumLevel: Int? = null,
    val chosen: Map<Facet, Set<String>> = emptyMap(),
    /** The user's All or Any for facets that hold several values; a facet without one uses its default. */
    val matchAll: Map<Facet, Boolean> = emptyMap(),
    val sort: Sort = Sort.NAME,
) {
    enum class Sort { NAME, LEVEL }

    val isFiltered: Boolean
        get() = minimumLevel != null || maximumLevel != null || chosen.values.any { it.isNotEmpty() }

    /**
     * The matching entries in order. `textMatches` holds the catalog's text-search results when `searchesText`
     * is on.
     */
    fun apply(entries: List<EntrySummary>, textMatches: Set<String>? = null): List<EntrySummary> {
        val words = TextOrder.folded(text).split(" ").filter { it.isNotEmpty() }
        val matching = entries.filter { matchesText(it, words, textMatches) && matchesLevel(it) && matchesFacets(it) }
        return if (sort == Sort.LEVEL) matching.sortedWith(byLevel) else matching
    }

    /** Whether an entry must have every chosen value of `facet`. Only a facet that holds several can require all. */
    fun requiresAll(facet: Facet): Boolean = facet.holdsSeveral && (matchAll[facet] ?: facet.requiresAllAtFirst)

    /** The values chosen for `facet`. */
    fun chosen(facet: Facet): Set<String> = chosen[facet].orEmpty()

    /** This query with `value` of `facet` chosen if it wasn't, and not chosen if it was. */
    fun toggling(value: String, facet: Facet): EntryQuery {
        val values = chosen(facet)
        return copy(chosen = chosen + (facet to if (value in values) values - value else values + value))
    }

    /** This query without its level range and chosen values; the search text and the sort stay. */
    fun unfiltered(): EntryQuery = copy(minimumLevel = null, maximumLevel = null, chosen = emptyMap())

    private fun matchesText(entry: EntrySummary, words: List<String>, textMatches: Set<String>?): Boolean {
        if (searchesText && textMatches != null) return words.isEmpty() || entry.id in textMatches
        val name = TextOrder.folded(entry.name)
        return words.all(name::contains)
    }

    private fun matchesLevel(entry: EntrySummary): Boolean {
        if (minimumLevel == null && maximumLevel == null) return true
        val level = entry.level ?: return false
        return level >= (minimumLevel ?: Int.MIN_VALUE) && level <= (maximumLevel ?: Int.MAX_VALUE)
    }

    private fun matchesFacets(entry: EntrySummary): Boolean = chosen.all { (facet, values) ->
        val entryValues = entry.values(of = facet).toSet()
        when {
            values.isEmpty() -> true
            requiresAll(facet) -> entryValues.containsAll(values)
            else -> values.any(entryValues::contains)
        }
    }

    private companion object {
        /** Lowest level first, entries without a level last, then by name. */
        val byLevel: Comparator<EntrySummary> =
            compareBy<EntrySummary> { it.level ?: Int.MAX_VALUE }.thenBy(TextOrder.natural) { it.name }
    }
}

/** The values each facet takes among some entries, with how many entries have each. */
class FacetOptions(entries: List<EntrySummary>, facets: List<Facet>) {
    private val counts: Map<Facet, Map<String, Int>> = facets.associateWith { facet ->
        entries.flatMap { it.values(of = facet) }.groupingBy { it }.eachCount()
    }

    /** The facet's values in display order. */
    fun values(of: Facet): List<String> = of.sorted(counts[of].orEmpty().keys)

    fun count(of: String, facet: Facet): Int = counts[facet]?.get(of) ?: 0

    companion object {
        /** The lowest and highest level among the entries, or null when none has a level. */
        fun levelRange(of: List<EntrySummary>): IntRange? {
            val levels = of.mapNotNull { it.level }
            return if (levels.isEmpty()) null else levels.min()..levels.max()
        }
    }
}
