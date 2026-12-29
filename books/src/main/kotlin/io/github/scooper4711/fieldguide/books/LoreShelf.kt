package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.DeityLore
import io.github.scooper4711.fieldguide.lore.DetailsLore
import io.github.scooper4711.fieldguide.lore.SourcedLore
import io.github.scooper4711.fieldguide.lore.TextRepair

/**
 * What the user's books give an entry's page, chosen as Field Guide chooses it, or null when no book gives it anything.
 *
 * A phone with little memory can't hold every book's lore. So an index says which books have something for the page,
 * only those are opened, and the last two stay in memory.
 */
class LoreShelf(private val lore: LoreFolder, private val list: SourcebookList) {
    private val index = LoreIndex(lore.indexFile)
    private val contents by lazy { index.load().toMutableMap() }
    private val opened = LinkedHashMap<ReadingName, BookLore>()

    /** The deity's stat lines, prose and divine intercession, each from the book the list names, else its sample's. */
    @Synchronized
    fun deity(id: String): SourcedLore<DeityLore>? {
        val sources = list.deities[id] ?: return sampleDeity(id)
        val intercession = deityIn(sources.intercession, id)?.intercession
        val found = DeityLore(
            statLines = deityIn(sources.stats, id)?.statLines.orEmpty(),
            paragraphs = deityIn(sources.prose, id)?.paragraphs.orEmpty(),
            intercession = intercession,
            intercessionNote = if (intercession == null) null else legacyNote(sources.intercession),
        )
        return if (found.isEmpty) sampleDeity(id) else SourcedLore(found, shownSources(found, sources))
    }

    /** The lore of the bestiary creature it shares lore with, else its own, from the best book that prints it. */
    @Synchronized
    fun creature(entry: EntryReference): SourcedLore<CreatureLore>? {
        val shared = list.creatures[entry.id]?.let { EntryReference(entry.id, it.name, it.book) }
        return shared?.let(::printed) ?: printed(entry)
    }

    /** The Details of an ancestry or class, from the book Foundry credits, else its game's sample. */
    @Synchronized
    fun details(entry: EntryReference): SourcedLore<DetailsLore>? {
        val key = TextRepair.matchKey(entry.name)
        return (listOf(list.titleOf(entry.credited)) + sampleTitles(entry.id)).firstNotNullOfOrNull { title ->
            book(title) { key in it.details }?.details?.get(key)?.let { SourcedLore(it, listOf(title)) }
        }
    }

    private fun printed(creature: EntryReference): SourcedLore<CreatureLore>? {
        val keys = CreatureLore.keys(creature.name)
        val titles = list.creatureBooks(creature.credited) + sampleTitles(creature.id)
        return titles.firstNotNullOfOrNull { title ->
            val creatures = book(title) { found -> keys.any { it in found.creatures } }?.creatures.orEmpty()
            keys.firstNotNullOfOrNull(creatures::get)?.let { SourcedLore(it, listOf(title)) }
        }
    }

    private fun sampleDeity(id: String): SourcedLore<DeityLore>? =
        sampleTitles(id).firstNotNullOfOrNull { title -> deityIn(title, id)?.let { SourcedLore(it, listOf(title)) } }

    private fun sampleTitles(id: String): List<String> = listOfNotNull(list.sampleFor(id)?.title)

    private fun deityIn(title: String, id: String): DeityLore? = book(title) { id in it.deities }?.deities?.get(id)

    /** The books to name under the page. An intercession's note names its book already. */
    private fun shownSources(found: DeityLore, sources: LoreSources): List<String> = listOfNotNull(
        sources.stats.takeIf { found.shownLines.isNotEmpty() },
        sources.prose.takeIf { found.paragraphs.isNotEmpty() },
        sources.intercession.takeIf { found.intercession != null && found.intercessionNote == null },
    )

    private fun legacyNote(title: String): String? = list.titled(title)?.takeIf { it.isLegacy }
        ?.let { "Intercession from ${it.title}, written for the rules before the remaster." }

    /** The lore of the book `title`, when it was read and `hasAnswer` for what it holds. */
    private fun book(title: String, hasAnswer: (FileContents) -> Boolean): BookLore? {
        fitIndex()
        val name = lore.readings()[ReadingName.bookKey(title)] ?: return null
        val held = contents[name.fileName] ?: return null
        return if (hasAnswer(held)) loreOf(name) else null
    }

    /**
     * Makes the index fit the files. A file that turns out broken makes room for an older reading of its book, so the
     * files are looked at until they stay the same. One that can't be opened right now is tried at the next question.
     */
    private fun fitIndex() {
        var sizes = lore.sizes()
        while (!fits(sizes)) {
            val fitting = sizes.mapNotNull { (name, size) -> contentsOf(name, size)?.let { name.fileName to it } }
                .toMap()
            if (contents != fitting) {
                contents.clear()
                contents.putAll(fitting)
                index.save(contents)
            }
            opened.keys.retainAll(sizes.keys)
            val before = sizes
            sizes = lore.sizes()
            if (sizes == before) return
        }
    }

    private fun fits(sizes: Map<ReadingName, Long>): Boolean =
        contents.mapValues { it.value.size } == sizes.mapKeys { it.key.fileName }

    private fun contentsOf(name: ReadingName, size: Long): FileContents? =
        contents[name.fileName]?.takeIf { it.size == size } ?: loreOf(name)?.let { FileContents.of(it, size) }

    private fun loreOf(name: ReadingName): BookLore? {
        val book = opened.remove(name) ?: (lore.open(name) as? Opened.Lore)?.reading?.book ?: return null
        opened[name] = book
        if (opened.size > MOST_OPEN) opened.remove(opened.keys.first())
        return book
    }

    private companion object {
        const val MOST_OPEN = 2
    }
}
