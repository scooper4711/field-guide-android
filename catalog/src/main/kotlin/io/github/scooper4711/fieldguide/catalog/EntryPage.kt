package io.github.scooper4711.fieldguide.catalog

/** An entry's page, ready to show. */
data class EntryPage(
    val id: String,
    val name: String,
    val system: GameSystem,
    val html: String,
    /** An ancestry's or class's page from the rules journals, shown beside its overview; empty for others. */
    val details: String = "",
) {
    /**
     * The Details as shown without the user's books: the import leaves a marker where the setting's lore was,
     * which is Paizo's and comes from the user's own book in the Apple apps.
     */
    val detailsWithoutLore: String get() = details.replace(LORE_MARKER, "")

    companion object {
        const val LORE_MARKER = "<!--details-lore-->"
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
