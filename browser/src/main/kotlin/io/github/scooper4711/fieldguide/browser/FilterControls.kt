package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.FacetOptions
import io.github.scooper4711.fieldguide.catalog.TextOrder

/** Which control a facet gets in the filters, by how many values it has. */
enum class FacetControl {
    /** Every value shows, with its count. */
    PILLS,

    /** The values are in a menu, the chosen ones checked. */
    MENU,

    /** A field suggests values as the user types, and the chosen ones show as chips. */
    FIELD;

    companion object {
        const val PILL_LIMIT = 5
        const val MENU_LIMIT = 12

        fun of(valueCount: Int): FacetControl = when {
            valueCount <= PILL_LIMIT -> PILLS
            valueCount <= MENU_LIMIT -> MENU
            else -> FIELD
        }

        /** The facets that have values, those with a field last, each group in its own order. */
        fun ordered(facets: List<Facet>, options: FacetOptions): List<Facet> {
            val shown = facets.filter { options.values(of = it).isNotEmpty() }
            val (fields, others) = shown.partition { of(options.values(of = it).size) == FIELD }
            return others + fields
        }

        /** What a menu says of its choices: "Any" while nothing is chosen, the value when one is, else how many. */
        fun menuLabel(chosen: Set<String>): String = when (chosen.size) {
            0 -> "Any"
            1 -> chosen.first()
            else -> "${chosen.size} Chosen"
        }
    }
}

/**
 * The levels each end of the level range may take, so that the lower can't pass the upper: both may be the same
 * level. The other end may lie outside the range, as a level kept from a longer list: it counts as the range's
 * nearest end.
 */
object LevelBounds {
    fun lowerChoices(range: IntRange, upper: Int): IntRange = range.first..upper.coerceIn(range)

    fun upperChoices(range: IntRange, lower: Int): IntRange = lower.coerceIn(range)..range.last

    /** `level` as a search's limit: none at `unset`, the end of the range, where it doesn't narrow the list. */
    fun limit(level: Int, unset: Int): Int? = level.takeIf { it != unset }
}

/** What a filter's field suggests for the text typed into it. */
object FacetSuggestions {
    const val LIMIT = 6

    /**
     * The values not chosen yet that contain `typed`, those starting with it first; none before anything is typed.
     * Case and accents don't count.
     */
    fun of(typed: String, values: List<String>, chosen: Set<String>): List<String> {
        val text = TextOrder.folded(typed.trim())
        if (text.isEmpty()) return emptyList()
        val matching = values.filter { it !in chosen && text in TextOrder.folded(it) }
        val (starting, containing) = matching.partition { TextOrder.folded(it).startsWith(text) }
        return (starting + containing).take(LIMIT)
    }
}

/** The facet's name for one of its values, as in "Type a trait". */
val Facet.singular: String
    get() = when (this) {
        Facet.TRAITS -> "trait"
        Facet.SOURCE -> "source"
        else -> title.lowercase()
    }
