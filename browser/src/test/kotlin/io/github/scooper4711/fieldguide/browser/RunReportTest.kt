package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookResult
import io.github.scooper4711.fieldguide.books.Outcome
import io.github.scooper4711.fieldguide.books.RunResult
import io.github.scooper4711.fieldguide.books.RunResult.End
import io.github.scooper4711.fieldguide.books.Verdict
import kotlin.test.Test
import kotlin.test.assertEquals

class RunReportTest {
    private val gaveLore = Outcome.Answered(Verdict.GaveLore)

    private fun results(vararg outcomes: Outcome) = outcomes.mapIndexed { index, outcome ->
        BookResult(BookFile("content://$index", "$index.pdf", size = 1, modified = 1), outcome)
    }

    @Test
    fun aRunSaysHowManyBooksGaveLore() {
        val two = results(gaveLore, Outcome.Failed, gaveLore)
        assertEquals(RunMessage.Processed(2), RunMessage.of(RunResult(two, End.Done)))
        assertEquals(RunMessage.Processed(2), RunMessage.of(RunResult(two, End.Canceled)))
        assertEquals(RunMessage.NotSaved, RunMessage.of(RunResult(two, End.StorageFailed)))
    }

    @Test
    fun nothingNewIsOnlySaidWhenNothingWasThere() {
        assertEquals(RunMessage.NothingNew, RunMessage.of(RunResult(emptyList(), End.Done)))
        val others = listOf(
            RunResult(emptyList(), End.Canceled),
            RunResult(emptyList(), End.Interrupted),
            RunResult(results(Outcome.Failed), End.Canceled),
            RunResult(emptyList(), End.Done, known = results(gaveLore)),
        )
        for (other in others) assertEquals(null, RunMessage.of(other), "$other")
    }

    @Test
    fun booksThatGaveNoLoreAreNotPassedOver() {
        val tried = results(Outcome.Answered(Verdict.HasNone), Outcome.Failed)
        assertEquals(RunMessage.WithoutLore(2), RunMessage.of(RunResult(tried, End.Done)))
    }

    @Test
    fun anAddedPdfSaysWhatCameOfItUnlessTheListShowsIt() {
        val read = results(
            gaveLore, Outcome.UnknownBook, Outcome.Answered(Verdict.HasNone), Outcome.Failed, Outcome.Changed,
            Outcome.NoRoom(310), Outcome.Unreachable,
        )
        val known = results(gaveLore, Outcome.Answered(Verdict.IsProtected))
        val added = AddedPdf.of(RunResult(read, End.Done, known))
        val states = listOf(
            BookState.Unknown, BookState.HasNoLore, BookState.Failed, BookState.Failed, BookState.NeedsRoom(310),
            BookState.Unreachable, BookState.AlreadyProcessed, BookState.IsProtected,
        )
        assertEquals(states, added.map { it.state })
        assertEquals("1.pdf", added.first().file.name)
    }
}
