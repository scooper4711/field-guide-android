package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.EntryReference
import io.github.scooper4711.fieldguide.books.LoreShelf
import io.github.scooper4711.fieldguide.catalog.EntryCategory
import io.github.scooper4711.fieldguide.catalog.EntryPage
import io.github.scooper4711.fieldguide.lore.HtmlText

/** What the user's own books add to an entry's page. */
fun interface PageLore {
    /** `page` with the lore the books have for it, or as it is. Reads files, so never on the screens' thread. */
    fun adding(to: EntryPage): EntryPage

    companion object {
        val NONE = PageLore { it }
    }
}

/**
 * The lore of the books on a shelf.
 *
 * @param report hears why pages show without the books' lore, as a text for Android's log: the reader isn't told
 * @param open gives the shelf, when the first page asks for it. The list of books is a file, and without a list that
 *   can be read there is no shelf: the pages then show without the books' lore.
 */
class ShelvedLore(private val report: (String) -> Unit, private val open: () -> LoreShelf) : PageLore {
    private val shelf: LoreShelf? by lazy { opened() }

    /**
     * The books' lore is only an addition, so any exception here costs the page that, and never the page itself. An
     * error such as running out of memory still passes.
     */
    @Suppress("TooGenericExceptionCaught")
    override fun adding(to: EntryPage): EntryPage = try {
        val lore = shelf?.let { found(to, it) }
        if (lore == null) to else to.copy(bookLore = lore)
    } catch (failure: Exception) {
        report(failure.traceWithoutMessages())
        to
    }

    private fun found(page: EntryPage, shelf: LoreShelf): String? {
        val entry = EntryReference(page.id, page.name, page.source)
        return when {
            page.category == EntryCategory.DEITIES -> shelf.deity(page.id)?.html
            page.category == EntryCategory.BESTIARY -> shelf.creature(entry)?.html
            EntryPage.LORE_MARKER in page.details -> shelf.details(entry)?.html ?: missing(entry)
            else -> null
        }
    }

    /** Where the Details have a gap, which book fills it, as Field Guide says it; null when no book is credited. */
    private fun missing(entry: EntryReference): String? {
        if (entry.credited.isEmpty()) return null
        val note = "Add your copy of ${entry.credited} in Sourcebooks to read the lore for ${entry.name}."
        return "<p class=\"note\"><em>${HtmlText.escape(note)}</em></p>"
    }

    /** Whatever fails, no shelf is the answer for good: else every page would try again. */
    @Suppress("TooGenericExceptionCaught")
    private fun opened(): LoreShelf? = try {
        open()
    } catch (failure: Exception) {
        report(failure.traceWithoutMessages())
        null
    }
}
