package io.github.scooper4711.fieldguide.books

/**
 * Which books hold lore, and which book gives what: Field Guide's `sourcebooks.json`. IDs the catalog doesn't have are
 * no error, since the list and the catalog can be of different days.
 *
 * @property deities where each deity's lore comes from, by entry ID
 * @property creatures the bestiary creature whose lore an adventure's creature shares, by entry ID
 * @property volumes the volumes a compilation collects, by the compilation's title: they have its lore too
 * @property bestiaries in the order they are tried
 * @param sold the books without the samples
 */
class SourcebookList(
    sold: List<Sourcebook> = emptyList(),
    val deities: Map<String, LoreSources> = emptyMap(),
    val creatures: Map<String, CreatureSource> = emptyMap(),
    val volumes: Map<String, List<String>> = emptyMap(),
    val bestiaries: List<Bestiary> = emptyList(),
    val samples: List<Sample> = emptyList(),
) {
    /** Every book a PDF can be, the samples last. */
    val books: List<Sourcebook> = sold + samples.map { it.book }
    private val byTitle = books.associateBy { it.title }

    /** By every name they go by; of two books with one name, the first in the list. */
    private val byName = books.asReversed().flatMap { book ->
        (listOf(book.title) + book.aliases).map { Sourcebook.key(it) to book }
    }.toMap()

    fun titled(title: String): Sourcebook? = byTitle[title]

    /** The book a file is, by its own name, its folder's, or the product's number in its name. */
    fun named(file: String, folder: String = ""): Sourcebook? =
        byName[Sourcebook.key(file)] ?: byName[Sourcebook.key(folder)] ?: numbered(file)

    /** The title of the book Foundry credits as `credited`: it credits some books under two titles. */
    fun titleOf(credited: String): String =
        if (credited in byTitle) credited else byName[Sourcebook.key(credited)]?.title ?: credited

    /** The deities that `title` gives something, by entry ID. */
    fun deitiesFrom(title: String): Map<String, LoreSources> = deities.filterValues { title in it.books }

    /** The sample of the game that the entry `id` belongs to. */
    fun sampleFor(id: String): Sourcebook? = samples.firstOrNull { it.game == gameOf(id) }?.book

    fun isSample(title: String): Boolean = samples.any { it.book.title == title }

    /** The titles of the books that a creature credited to `credited` takes its lore from, the best first. */
    fun creatureBooks(credited: String): List<String> {
        val title = titleOf(credited)
        return editions(title).flatMap { if (it == title) listOf(it) + volumes[it].orEmpty() else listOf(it) }
    }

    /** For a bestiary, the new editions, then itself, then the others; for any other book, itself. */
    private fun editions(title: String): List<String> {
        val all = bestiaries.map { it.title }
        if (title !in all) return listOf(title)
        return (bestiaries.filter { it.isNewEdition }.map { it.title } + title + all).distinct()
    }

    private fun numbered(file: String): Sourcebook? {
        val number = NUMBER.find(file)?.value ?: return null
        return books.firstOrNull { it.sku == number }
    }

    /** "sf2e" for "Compendium.sf2e.deities.Item.d56paSkcwvll2OhR", or empty. */
    private fun gameOf(id: String): String {
        val parts = id.split(".", limit = ID_PARTS)
        return if (parts.size == ID_PARTS && parts.first() == "Compendium") parts[1] else ""
    }

    companion object {
        private val NUMBER = Regex("""PZO\w+""")
        private const val ID_PARTS = 3

        /** The list in `text`, as `sourcebooks.json` holds it. What this version doesn't know in it is skipped. */
        @Throws(IllegalArgumentException::class)
        fun parse(text: String): SourcebookList = SourcebookListRecord.parse(text).list()
    }
}
