package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookResult
import io.github.scooper4711.fieldguide.books.BookStanding
import io.github.scooper4711.fieldguide.books.Outcome
import io.github.scooper4711.fieldguide.books.Sourcebook
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.books.Standing
import io.github.scooper4711.fieldguide.books.Verdict
import io.github.scooper4711.fieldguide.catalog.TextOrder

/**
 * A book of the list on the Sourcebooks screen.
 *
 * @property supplies how many entries' lore it may have; null for a sample, whose lore is made up
 * @property file its PDF in the user's folder, to try again with; null without one
 */
data class SourcebookRow(
    val book: Sourcebook, val supplies: Supplies?, val state: BookState, val file: BookFile?,
) {
    /** Whether its title, or another name it goes by, has every word of `name`. */
    fun isFound(by: String): Boolean {
        val words = TextOrder.folded(by).split(" ").filter { it.isNotEmpty() }
        return (listOf(book.title) + book.aliases).map(TextOrder::folded).any { title -> words.all(title::contains) }
    }
}

/** How many entries' lore a book may have; the details are those of ancestries and classes. */
data class Supplies(val deities: Int, val creatures: Int, val details: Int)

/** What the Sourcebooks screen says about a book, or about a PDF the user added. */
sealed interface BookState {
    data object Processed : BookState

    data object NotProcessed : BookState

    data object BeingRead : BookState

    data object HasNoLore : BookState

    data object IsProtected : BookState

    data object CannotBeRead : BookState

    /** Not this time; the user can try again. */
    data object Failed : BookState

    /** Field Guide skips it until the user tries again. */
    data object Parked : BookState

    /** @property bytes how many have to be free */
    data class NeedsRoom(val bytes: Long) : BookState

    /** The file is gone, or the permission to open it. */
    data object Unreachable : BookState

    /** Only of an added PDF: it is no book of the list. */
    data object Unknown : BookState

    /** Only of an added PDF: it gave its lore before. */
    data object AlreadyProcessed : BookState

    val canTryAgain: Boolean get() = this == Failed || this == Parked

    companion object {
        fun of(standing: Standing): BookState = when (standing) {
            is Standing.Answered -> of(standing.verdict)
            Standing.Unread -> NotProcessed
            Standing.Failed -> Failed
            Standing.Parked -> Parked
        }

        fun of(outcome: Outcome): BookState = when (outcome) {
            is Outcome.Answered -> of(outcome.verdict)
            is Outcome.NoRoom -> NeedsRoom(outcome.needed)
            Outcome.Unreachable -> Unreachable
            Outcome.UnknownBook -> Unknown
            Outcome.Failed, Outcome.Changed -> Failed
        }

        private fun of(verdict: Verdict): BookState = when (verdict) {
            Verdict.GaveLore -> Processed
            Verdict.HasNone -> HasNoLore
            Verdict.IsProtected -> IsProtected
            Verdict.CannotBeRead -> CannotBeRead
        }
    }
}

/** Makes the rows of the Sourcebooks screen: what each book may supply, and how it stands. */
class SourcebookRows(private val list: SourcebookList, private val subjects: BookSubjects) {
    private val deities = list.deities.values.flatMap { it.books }.groupingBy { it }.eachCount()
    private val details = subjects.lore.details.groupingBy { it.credited }.eachCount()

    /**
     * The books of the list. The samples are only for trying Field Guide, so they drop out once the user has a book of
     * their own. What the last run found out but doesn't remember, such as a missing file, is told as well.
     *
     * @param reading the title of the book that is being read right now
     */
    fun of(
        standings: List<BookStanding>, last: List<BookResult> = emptyList(), reading: String? = null,
    ): List<SourcebookRow> {
        val passing = last.filter { it.outcome is Outcome.NoRoom || it.outcome == Outcome.Unreachable }
            .associate { it.file to BookState.of(it.outcome) }
        val hasOwn = standings.any { it.isProcessed && !list.isSample(it.book.title) }
        return standings.filterNot { hasOwn && list.isSample(it.book.title) }.map { book ->
            val state = when {
                book.book.title == reading -> BookState.BeingRead
                book.isProcessed -> BookState.Processed
                else -> passing[book.file] ?: BookState.of(book.standing)
            }
            SourcebookRow(book.book, supplies(book.book), state, book.file)
        }
    }

    private val BookStanding.isProcessed get() = standing == Standing.Answered(Verdict.GaveLore)

    private fun supplies(book: Sourcebook): Supplies? {
        if (list.isSample(book.title)) return null
        fun Map<String, Int>.of(title: String) = this[title] ?: 0
        return Supplies(deities.of(book.title), subjects.creatures.of(book.title), details.of(book.title))
    }
}
