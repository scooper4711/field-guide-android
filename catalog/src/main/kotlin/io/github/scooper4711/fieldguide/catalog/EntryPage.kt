package io.github.scooper4711.fieldguide.catalog

/** An entry's page, ready to show. */
data class EntryPage(
    val id: String,
    val name: String,
    val system: GameSystem,
    val html: String,
    /** An ancestry's or class's page from the rules journals, shown beside its overview; empty for others. */
    val details: String = "",
    /** The category the entry is listed in; null for a trait's description, which no list holds. */
    val category: EntryCategory? = null,
    /** The entry's level, shown over a painted page; null when it has none. */
    val level: Int? = null,
    /** The book the entry is credited to; empty for none. */
    val source: String = "",
    /** What the user's own books say about the entry, as HTML; empty when they say nothing. No catalog holds it. */
    val bookLore: String = "",
) {
    /**
     * The Details as shown: the import leaves a marker where the setting's lore was, which is Paizo's, and the lore
     * of the user's own book takes its place.
     */
    val shownDetails: String get() = details.replace(LORE_MARKER, bookLore)

    /** The page's description section: a deity's or a creature's lore; empty when it has none. */
    val lore: String get() = PageDescription.section(html)

    companion object {
        const val LORE_MARKER = "<!--details-lore-->"
    }
}

/** The description section the import writes after an entry's details or stat block. */
object PageDescription {
    const val OPENING = "<section class=\"description\">"
    const val CLOSING = "</section>"

    /** The description section of `page`, which comes last before the source line; empty when it has none. */
    fun section(page: String): String {
        val start = page.indexOf(OPENING)
        val end = page.lastIndexOf(CLOSING)
        return if (start < 0 || end < start) "" else page.substring(start, end + CLOSING.length)
    }

    /** `page` without its description section, for a page whose lore shows in a tab of its own. */
    fun removingSection(page: String): String {
        val section = section(page)
        return if (section.isEmpty()) page else page.replace(section, "")
    }
}

/**
 * How links lead to an entry's Details (`EntryPage.details`), `entry:<id>#details`, or to a heading on its page,
 * `entry:<id>#<heading id>`. Entry ids never hold a `#`.
 */
object EntryLink {
    const val DETAILS_SUFFIX = "#details"

    /** Where a link target leads: an entry, its Details or not, and the heading to scroll to ("" for the top). */
    data class Target(val id: String, val isDetails: Boolean, val anchor: String)

    /** The link target of `entryID`'s Details. */
    fun details(of: String): String = of + DETAILS_SUFFIX

    fun entry(of: String): Target {
        val id = of.substringBefore("#")
        val fragment = of.substringAfter("#", missingDelimiterValue = "")
        val isDetails = "#$fragment" == DETAILS_SUFFIX
        return Target(id, isDetails, anchor = if (isDetails) "" else fragment)
    }
}
