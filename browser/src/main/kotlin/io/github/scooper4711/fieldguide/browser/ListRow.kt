package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.catalog.EntryGroup
import io.github.scooper4711.fieldguide.catalog.EntrySummary
import io.github.scooper4711.fieldguide.catalog.SectionOrder

/** One row of a category's list: a section's title or an entry. */
sealed interface ListRow {
    /** What tells the row from every other row of its list. */
    val key: String

    data class Title(val text: String) : ListRow {
        override val key: String get() = "section:$text"
    }

    data class Entry(val entry: EntrySummary) : ListRow {
        override val key: String get() = entry.id
    }

    companion object {
        /** The results as rows: under their sections where the category has them (`order`), else one flat list. */
        fun of(results: List<EntrySummary>, order: SectionOrder?): List<ListRow> {
            if (order == null) return results.map(::Entry)
            return EntryGroup.bySection(results, order).flatMap { group ->
                listOfNotNull(Title(group.title).takeIf { group.title.isNotEmpty() }) + group.entries.map(::Entry)
            }
        }

        /** Where the entry `id` is among `rows`, for scrolling to it; null when it isn't listed. */
        fun position(id: String, rows: List<ListRow>): Int? =
            rows.indexOfFirst { it is Entry && it.entry.id == id }.takeIf { it >= 0 }
    }
}
