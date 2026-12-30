package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookResult
import io.github.scooper4711.fieldguide.books.BookStanding
import io.github.scooper4711.fieldguide.books.EntryReference
import io.github.scooper4711.fieldguide.books.LoreSources
import io.github.scooper4711.fieldguide.books.LoreSubjects
import io.github.scooper4711.fieldguide.books.Outcome
import io.github.scooper4711.fieldguide.books.Sample
import io.github.scooper4711.fieldguide.books.Sourcebook
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.books.Standing
import io.github.scooper4711.fieldguide.books.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourcebookRowsTest {
    private val lamps = Sourcebook("Lamps & Spoons")
    private val kettle = Sourcebook("Kettle Book", aliases = listOf("The Old Pot\u00E9 Book"))
    private val sample = Sourcebook("Sample Teapots")
    private val list = SourcebookList(
        listOf(lamps, kettle),
        deities = mapOf(
            "lamp" to LoreSources(stats = lamps.title, prose = lamps.title),
            "spoon" to LoreSources(stats = kettle.title, prose = lamps.title),
        ),
        samples = listOf(Sample("pf2e", sample)),
    )
    private val subjects = BookSubjects(
        LoreSubjects(details = listOf(EntryReference("potter", "Potter", lamps.title))), mapOf(kettle.title to 3),
    )
    private val rows = SourcebookRows(list, subjects)
    private val file = BookFile("content://kettle", "Kettle Book.pdf", size = 1, modified = 1)

    private fun standings(kettleStands: Standing = Standing.Unread) = listOf(
        BookStanding(lamps, null, Standing.Unread),
        BookStanding(kettle, file, kettleStands),
        BookStanding(sample, null, Standing.Unread),
    )

    private fun kettleState(standing: Standing, last: Outcome? = null, reading: String? = null): BookState {
        val results = listOfNotNull(last).map { BookResult(file, it) }
        return rows.of(standings(standing), results, reading).single { it.book == kettle }.state
    }

    @Test
    fun aRowSaysWhatItsBookMaySupply() {
        val supplies = rows.of(standings()).associate { it.book.title to it.supplies }
        val expected =
            mapOf(lamps.title to Supplies(2, 0, 1), kettle.title to Supplies(1, 3, 0), sample.title to null)
        assertEquals(expected, supplies)
    }

    @Test
    fun theSamplesDropOutOnceTheUserHasABookOfTheirOwn() {
        val processed = Standing.Answered(Verdict.GaveLore)
        val onlySample = standings().map { if (it.book == sample) it.copy(standing = processed) else it }
        assertEquals(listOf(lamps, kettle, sample), rows.of(onlySample).map { it.book })
        assertEquals(listOf(lamps, kettle), rows.of(standings(processed)).map { it.book })
    }

    @Test
    fun eachStandingHasItsWords() {
        val expected = mapOf(
            Standing.Unread to BookState.NotProcessed,
            Standing.Failed to BookState.Failed,
            Standing.Parked to BookState.Parked,
            Standing.Answered(Verdict.GaveLore) to BookState.Processed,
            Standing.Answered(Verdict.HasNone) to BookState.HasNoLore,
            Standing.Answered(Verdict.IsProtected) to BookState.IsProtected,
            Standing.Answered(Verdict.CannotBeRead) to BookState.CannotBeRead,
        )
        assertEquals(expected, expected.mapValues { kettleState(it.key) })
        assertEquals(setOf(BookState.Failed, BookState.Parked), expected.values.filter { it.canTryAgain }.toSet())
    }

    @Test
    fun whatTheLastRunDoesNotRememberIsToldUntilTheNext() {
        assertEquals(BookState.NeedsRoom(310), kettleState(Standing.Unread, Outcome.NoRoom(310)))
        assertEquals(BookState.Unreachable, kettleState(Standing.Failed, Outcome.Unreachable))
        assertEquals(BookState.Parked, kettleState(Standing.Parked, Outcome.Failed))
        assertEquals(BookState.NotProcessed, kettleState(Standing.Unread, Outcome.Changed))
        assertEquals(BookState.Processed, kettleState(Standing.Answered(Verdict.GaveLore), Outcome.Unreachable))
    }

    /** A try is noted before a book is read, so without this it would say that it failed while it is being read. */
    @Test
    fun theBookThatIsBeingReadSaysSo() {
        assertEquals(BookState.BeingRead, kettleState(Standing.Failed, reading = kettle.title))
        assertEquals(BookState.Failed, kettleState(Standing.Failed, reading = lamps.title))
    }

    @Test
    fun theFilterAndTheSearchNarrowTheList() {
        val all = rows.of(standings(Standing.Answered(Verdict.GaveLore)))
        fun shown(filter: SourcebookFilter, search: String = "") = filter.rows(all, search).map { it.book }
        assertEquals(listOf(lamps, kettle), shown(SourcebookFilter.ALL))
        assertEquals(listOf(kettle), shown(SourcebookFilter.PROCESSED))
        assertEquals(listOf(lamps), shown(SourcebookFilter.NOT_PROCESSED))
        for (name in listOf("kettle", "BOOK ket", " old pote ")) {
            assertEquals(listOf(kettle), shown(SourcebookFilter.ALL, name), name)
        }
        assertTrue(shown(SourcebookFilter.NOT_PROCESSED, "kettle").isEmpty())
        assertTrue(shown(SourcebookFilter.ALL, "old kettle").isEmpty(), "words of two names")
    }
}
