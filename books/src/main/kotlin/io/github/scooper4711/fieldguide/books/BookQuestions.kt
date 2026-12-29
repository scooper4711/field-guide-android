package io.github.scooper4711.fieldguide.books

/**
 * What to look for in one book. Which names are looked for decides what is found, so a reading holds the digest of
 * these: when the catalog or the list brings other ones, the book is read again.
 *
 * @property deities the deities to look for, by entry ID
 * @property details the names of the ancestries and classes to look for, by entry ID
 * @property wantsCreatures whether to take the lore of every creature it prints; no names are needed for those
 */
data class BookQuestions(
    val deities: Map<String, DeityQuestion>,
    val details: Map<String, String>,
    val wantsCreatures: Boolean,
) {
    val asked: String get() = ReadingName.key(lines().sorted().joinToString("\n"))

    private fun lines(): List<String> =
        deities.map { (id, deity) -> line("deity", id, deity.name, deity.parts) } +
            details.map { (id, name) -> line("details", id, name) } +
            listOf("creatures").filter { wantsCreatures }

    /** With a separator that no name holds, so that two different questions never make one line. */
    private fun line(vararg fields: String) = fields.joinToString("\u001F")

    companion object {
        /** What `book` is asked, for the deities, ancestries and classes of the catalog. */
        fun of(book: Sourcebook, list: SourcebookList, subjects: LoreSubjects) = BookQuestions(
            deities = if (list.isSample(book.title)) sampleDeities(book, list, subjects)
            else assignedDeities(book, list, subjects),
            details = if (Sourcebook.Supply.DetailsLore in book.supplies) details(book, list, subjects) else emptyMap(),
            wantsCreatures = Sourcebook.Supply.CreatureLore in book.supplies,
        )

        private fun sampleDeities(book: Sourcebook, list: SourcebookList, subjects: LoreSubjects) =
            subjects.deityNames.filterKeys { list.sampleFor(it) == book }
                .mapValues { DeityQuestion(it.value, true, true, true) }

        /** A deity the catalog doesn't have has no name to look for. */
        private fun assignedDeities(book: Sourcebook, list: SourcebookList, subjects: LoreSubjects) = buildMap {
            for ((id, sources) in list.deitiesFrom(book.title)) {
                val name = subjects.deityNames[id] ?: continue
                put(
                    id,
                    DeityQuestion(
                        name, sources.stats == book.title, sources.prose == book.title,
                        sources.intercession == book.title,
                    ),
                )
            }
        }

        private fun details(book: Sourcebook, list: SourcebookList, subjects: LoreSubjects) =
            subjects.details.filter { entry ->
                if (list.isSample(book.title)) list.sampleFor(entry.id) == book
                else list.titleOf(entry.credited) == book.title
            }.associate { it.id to it.name }
    }
}

/** A deity to look for in a book, and which parts of its lore are taken from that book. */
data class DeityQuestion(
    val name: String,
    val isAskedStats: Boolean,
    val isAskedProse: Boolean,
    val isAskedIntercession: Boolean,
) {
    internal val parts: String
        get() = listOfNotNull(
            "stats".takeIf { isAskedStats }, "prose".takeIf { isAskedProse },
            "intercession".takeIf { isAskedIntercession },
        ).joinToString(",")
}

/** The entries of the catalog that are looked for by name: the deities' names by entry ID, the ancestries, classes. */
data class LoreSubjects(
    val deityNames: Map<String, String> = emptyMap(),
    val details: List<EntryReference> = emptyList(),
)
