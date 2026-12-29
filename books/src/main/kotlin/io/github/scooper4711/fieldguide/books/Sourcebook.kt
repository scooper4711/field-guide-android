package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.TextRepair

/**
 * A product whose PDF holds lore.
 *
 * @property title the product's name as Foundry credits it
 * @property sku Paizo's number for it, or empty
 * @property aliases other names its PDF or folder goes by
 * @property downloadUrl where a free product can be downloaded, or empty
 * @property supplies what this app looks for in it; what only a later version looks for is left out
 * @property isLegacy whether it was written for the rules before the remaster
 */
data class Sourcebook(
    val title: String,
    val sku: String = "",
    val aliases: List<String> = emptyList(),
    val downloadUrl: String = "",
    val supplies: Set<Supply> = emptySet(),
    val isLegacy: Boolean = false,
) {
    enum class Supply { DeityLore, CreatureLore, DetailsLore }

    companion object {
        private val extension = Regex("""\.pdf$""", RegexOption.IGNORE_CASE)
        private val number = Regex("""^PZO\w+\s+""")
        private val decorations =
            Regex("""\s*(PDF)?\s*(-\s*)?(Single[- ]File)?\s*(PDF)?$""", RegexOption.IGNORE_CASE)

        /** A name without what Paizo's file names add ("PDF", "Single File", the number), as a match key. */
        fun key(name: String): String =
            TextRepair.matchKey(name.replace(extension, "").replace(number, "").replace(decorations, ""))
    }
}

/** The titles of the books that a deity's stat lines, prose and divine intercession come from; empty for none. */
data class LoreSources(val stats: String = "", val prose: String = "", val intercession: String = "") {
    val books: Set<String> get() = setOf(stats, prose, intercession) - ""
}

/** The bestiary creature whose lore an adventure's creature shares, and the book Foundry credits it to. */
data class CreatureSource(val name: String, val book: String)

/** One of the bestiaries that print the same creatures. */
data class Bestiary(val title: String, val isNewEdition: Boolean = false)

/** The free sample book of a game: made-up lore, for the entries of that game which no real book has given any. */
data class Sample(val game: String, val book: Sourcebook)

/** An entry of the catalog, and the book Foundry credits. */
data class EntryReference(val id: String, val name: String, val credited: String)
