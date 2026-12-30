package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.EntryReference
import io.github.scooper4711.fieldguide.books.LoreSubjects
import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.Facet
import io.github.scooper4711.fieldguide.catalog.GameSystem

/**
 * What the catalog has that a book can hold lore for.
 *
 * @property lore what is looked for by name
 * @property creatures how many creatures Foundry credits to each book, by title
 */
data class BookSubjects(val lore: LoreSubjects = LoreSubjects(), val creatures: Map<String, Int> = emptyMap()) {
    companion object {
        /** The entries of both games. */
        fun of(catalog: Catalog): BookSubjects {
            fun entries(category: EntryCategory) = GameSystem.entries.flatMap { catalog.summaries(category, it) }
            val details = entries(EntryCategory.ANCESTRIES) + entries(EntryCategory.CLASSES)
            return BookSubjects(
                LoreSubjects(
                    deityNames = entries(EntryCategory.DEITIES).associate { it.id to it.name },
                    details = details.mapNotNull(::reference),
                ),
                creatures = entries(EntryCategory.BESTIARY).mapNotNull(::credited).groupingBy { it }.eachCount(),
            )
        }

        private fun reference(entry: EntrySummary): EntryReference? =
            credited(entry)?.let { EntryReference(entry.id, entry.name, it) }

        private fun credited(entry: EntrySummary): String? = entry.values(of = Facet.SOURCE).firstOrNull()
    }
}
