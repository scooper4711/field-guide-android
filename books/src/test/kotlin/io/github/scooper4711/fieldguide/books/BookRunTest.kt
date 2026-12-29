package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.CreatureLore
import io.github.scooper4711.fieldguide.lore.PageFixture.page
import io.github.scooper4711.fieldguide.lore.PageFixture.text
import io.github.scooper4711.fieldguide.lore.ReadingStopped
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Every way a book's turn can end: what is written, what is remembered, and whether the book is tried again. */
class BookRunTest {
    private val root = Files.createTempDirectory("run").toFile()
    private val folder = File(root, "lore")
    private val books = MadeUpRun(folder)
    private val teapot = books.put("Teapot Core.pdf")
    private val kettle = books.put("Kettle Book.pdf")

    @AfterTest
    fun cleanUp() {
        Thread.interrupted()
        folder.setWritable(true)
        root.deleteRecursively()
    }

    private fun answered(verdict: Verdict) = Outcome.Answered(verdict)

    private fun RunResult.outcomes() = books.map { it.outcome }

    private fun tries(file: BookFile = teapot) = books.lore.notes().tries[file.address]?.count ?: 0

    private fun verdict(file: BookFile = teapot) = books.lore.notes().looked[file.address]?.verdict

    /** Runs again as after the app's next start, and says which books' pages were asked for, in order. */
    private fun next(): List<String> {
        books.restart()
        books.done.clear()
        books.pagesOf.clear()
        books.rulesOf.clear()
        assertEquals(RunResult.End.Done, books.readFolder().end)
        return books.done.filter { it.startsWith("pages") }.map { it.removePrefix("pages ").removeSuffix(".pdf") }
    }

    /** The rules of the teapot book do `before` and then look whether to stop. */
    private fun whileRulesRun(before: () -> Unit) {
        books.rulesOf[teapot.name] = {
            before()
            ReadingStopped.look()
            MadeUpRun.gaveLore
        }
    }

    private fun assertBothAnswered(first: Verdict, result: RunResult = books.readFolder()) {
        assertEquals(RunResult.End.Done, result.end)
        assertEquals(listOf(answered(first), answered(Verdict.GaveLore)), result.outcomes())
        assertEquals(first to Verdict.GaveLore, verdict() to verdict(kettle))
        assertEquals(0 to 0, tries() to tries(kettle))
        assertEquals(emptyList(), next())
    }

    @Test
    fun row1LoreIsKeptAndTheBookIsNotReadAgain() {
        assertBothAnswered(Verdict.GaveLore)
        assertEquals(2, books.lore.readings().size)
        assertEquals(books.lore.readings().values.toSet(), books.lore.readHere().toSet())
        assertTrue(books.lore.readings().values.all { it.edition.text == "2026-03-01T08:30:00Z" && it.catalog == 750 })
    }

    @Test
    fun row2ABookWithoutLoreIsRemembered() {
        books.rulesOf[teapot.name] = { BookAnswer(Verdict.HasNone) }
        assertBothAnswered(Verdict.HasNone)
        assertEquals(1, books.lore.readings().size)
    }

    @Test
    fun row3ABookARuleFailsOnIsRemembered() {
        books.rulesOf[teapot.name] = { BookAnswer(Verdict.CannotBeRead) }
        assertBothAnswered(Verdict.CannotBeRead)
    }

    @Test
    fun row4TooMuchLoreIsAboutThatBookAndTheOthersGoOn() {
        val much = CreatureLore(listOf("x".repeat(ReadingFormat.MOST_UNPACKED)))
        books.rulesOf[teapot.name] = { BookAnswer(Verdict.GaveLore, creatures = mapOf("tinmouse" to much)) }
        assertBothAnswered(Verdict.CannotBeRead)
    }

    @Test
    fun row5And6ABookThePdfReaderRefusesIsRemembered() {
        for (verdict in listOf(Verdict.IsProtected, Verdict.CannotBeRead)) {
            books.lore.removeAll()
            books.nextRun()
            books.pagesOf[teapot.name] = { PagesRead.Refused(verdict) }
            assertBothAnswered(verdict)
        }
    }

    @Test
    fun row7AFailureCountsAndAfterTwoOnlyTheUserStartsItAgain() {
        books.pagesOf[teapot.name] = { PagesRead.Failed }
        assertEquals(listOf(Outcome.Failed, answered(Verdict.GaveLore)), books.readFolder().outcomes())
        assertEquals(1 to null, tries() to verdict())
        books.nextRun()
        assertEquals(listOf<Outcome>(Outcome.Failed), books.readFolder().outcomes())
        assertEquals(2, tries())
        assertEquals(emptyList(), next())
        books.nextRun()
        assertEquals(listOf<Outcome>(answered(Verdict.GaveLore)), books.readChosen(teapot).outcomes())
        assertEquals(0, tries())
    }

    @Test
    fun row8CanceledWhileThePagesAreReadLeavesNothing() {
        books.pagesOf[teapot.name] = { watch ->
            assertFalse(watch.isCanceled)
            books.run.cancel()
            assertTrue(watch.isCanceled)
            PagesRead.Failed
        }
        assertEquals(RunResult(emptyList(), RunResult.End.Canceled), books.readFolder())
        assertEquals(0 to null, tries() to verdict())
        assertFalse(Thread.currentThread().isInterrupted)
        assertEquals(listOf("Teapot Core", "Kettle Book"), next())
    }

    @Test
    fun row8CanceledWhileTheRulesRunLeavesNothing() {
        whileRulesRun { books.run.cancel() }
        assertEquals(RunResult(emptyList(), RunResult.End.Canceled), books.readFolder())
        assertEquals(0 to null, tries() to verdict())
        assertFalse(Thread.currentThread().isInterrupted)
        assertEquals(listOf("Teapot Core", "Kettle Book"), next())
    }

    @Test
    fun row8CanceledWhileTheDigestIsMadeLeavesNothing() {
        books.onOpen = { books.run.cancel() }
        assertEquals(RunResult(emptyList(), RunResult.End.Canceled), books.readFolder())
        assertEquals(listOf("open Teapot Core.pdf"), books.done)
        assertEquals(DeviceNotes(), books.lore.notes())
    }

    @Test
    fun row8TheDigestOfALargeFileStopsInTheMiddle() {
        var pieces = 0
        books.streamOf = {
            object : InputStream() {
                override fun read() = 1

                override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                    if (++pieces == 2) books.run.cancel()
                    return if (pieces > 9) -1 else length
                }
            }
        }
        assertEquals(RunResult.End.Canceled, books.readFolder().end)
        assertEquals(2, pieces)
    }

    @Test
    fun row8CanceledBeforeTheRulesStartTheyDoNot() {
        books.pagesOf[teapot.name] = {
            books.run.cancel()
            MadeUpRun.pages
        }
        assertEquals(RunResult(emptyList(), RunResult.End.Canceled), books.readFolder())
        assertFalse(books.done.any { it.startsWith("rules") })
        assertEquals(0 to null, tries() to verdict())
    }

    @Test
    fun row8AnAnswerThatIsThereIsKeptWhenCanceled() {
        books.rulesOf[teapot.name] = {
            books.run.cancel()
            MadeUpRun.gaveLore
        }
        val result = books.readFolder()
        assertEquals(RunResult.End.Canceled, result.end)
        assertEquals(listOf<Outcome>(answered(Verdict.GaveLore)), result.outcomes())
        assertEquals(listOf("Kettle Book"), next())
    }

    @Test
    fun row9ABookThatIsTooSlowWaitsForTheUser() {
        whileRulesRun { books.limits.last()() }
        assertEquals(listOf(Outcome.Failed, answered(Verdict.GaveLore)), books.readFolder().outcomes())
        assertEquals(Tries.MOST to null, tries() to verdict())
        assertFalse(Thread.currentThread().isInterrupted)
        assertEquals(emptyList(), next())
    }

    @Test
    fun row9AnAnswerThatIsThereIsKeptWhenTheTimeIsUp() {
        books.rulesOf[teapot.name] = {
            books.limits.last()()
            MadeUpRun.gaveLore
        }
        assertBothAnswered(Verdict.GaveLore)
    }

    @Test
    fun aLateTimeLimitLeavesTheNextBookAlone() {
        books.rulesOf[kettle.name] = {
            books.limits.first()()
            ReadingStopped.look()
            MadeUpRun.gaveLore
        }
        assertBothAnswered(Verdict.GaveLore)
        assertEquals(2, books.limits.size)
    }

    private fun assertInterrupted(result: RunResult) {
        assertEquals(RunResult(emptyList(), RunResult.End.Interrupted), result)
        assertTrue(Thread.interrupted(), "Whoever wanted the thread finds it interrupted")
        assertEquals(0 to null, tries() to verdict())
        assertEquals(listOf("Teapot Core", "Kettle Book"), next())
    }

    @Test
    fun row10AnInterruptionNobodyOrderedEndsTheRunAndCountsNothing() {
        whileRulesRun { Thread.currentThread().interrupt() }
        assertInterrupted(books.readFolder())
    }

    @Test
    fun row10AlsoWhileThePagesAreRead() {
        books.pagesOf[teapot.name] = {
            Thread.currentThread().interrupt()
            PagesRead.Failed
        }
        assertInterrupted(books.readFolder())
    }

    @Test
    fun row10AlsoBeforeTheFirstBook() {
        Thread.currentThread().interrupt()
        assertInterrupted(books.readFolder())
    }

    @Test
    fun row10AfterABookThatWasTooSlowIsStillRow10() {
        whileRulesRun { books.limits.last()() }
        books.rulesOf[kettle.name] = {
            Thread.currentThread().interrupt()
            ReadingStopped.look()
            MadeUpRun.gaveLore
        }
        val result = books.readFolder()
        assertEquals(RunResult.End.Interrupted to listOf<Outcome>(Outcome.Failed), result.end to result.outcomes())
        assertTrue(Thread.interrupted())
        assertEquals(0, tries(kettle))
    }

    @Test
    fun row10AnAnswerOfThePdfReaderIsKept() {
        books.pagesOf[teapot.name] = {
            Thread.currentThread().interrupt()
            PagesRead.Refused(Verdict.IsProtected)
        }
        val result = books.readFolder()
        assertEquals(RunResult.End.Interrupted, result.end)
        assertEquals(listOf<Outcome>(answered(Verdict.IsProtected)), result.outcomes())
        assertTrue(Thread.interrupted())
    }

    @Test
    fun row10AnAnswerThatIsThereIsKept() {
        books.rulesOf[teapot.name] = {
            Thread.currentThread().interrupt()
            MadeUpRun.gaveLore
        }
        val result = books.readFolder()
        assertEquals(RunResult.End.Interrupted, result.end)
        assertEquals(listOf<Outcome>(answered(Verdict.GaveLore)), result.outcomes())
        assertTrue(Thread.interrupted())
        assertEquals(listOf("Kettle Book"), next())
    }

    /** An answer whose lore does `action` just when it is packed for its file. */
    private fun whenPacked(action: () -> Unit) = BookAnswer(
        Verdict.GaveLore,
        creatures = object : AbstractMap<String, CreatureLore>() {
            override val entries: Set<Map.Entry<String, CreatureLore>>
                get() {
                    action()
                    return MadeUpRun.gaveLore.creatures.entries
                }
        },
    )

    @Test
    fun row8ACancelDoesNotInterruptTheWritingOfAFile() {
        val interrupted = mutableListOf<Boolean>()
        books.rulesOf[teapot.name] = {
            whenPacked {
                books.run.cancel()
                interrupted += Thread.currentThread().isInterrupted
            }
        }
        val result = books.readFolder()
        assertEquals(RunResult.End.Canceled, result.end)
        assertEquals(listOf<Outcome>(answered(Verdict.GaveLore)), result.outcomes())
        assertEquals(setOf(false), interrupted.toSet())
    }

    @Test
    fun row10WinsOverAFolderThatCantBeWritten() {
        books.rulesOf[teapot.name] = {
            whenPacked {
                Thread.currentThread().interrupt()
                folder.setWritable(false)
            }
        }
        assertEquals(RunResult(emptyList(), RunResult.End.Interrupted), books.readFolder())
        assertTrue(Thread.interrupted())
        folder.setWritable(true)
        assertEquals(null, verdict())
    }

    @Test
    fun row11ABookTheAppDiedOfComesLastAndAfterTwoTimesWaitsForTheUser() {
        books.pagesOf[teapot.name] = { throw OutOfMemoryError("made up") }
        assertFailsWith<OutOfMemoryError> { books.readFolder() }
        assertEquals(1, tries())
        books.restart()
        books.done.clear()
        assertFailsWith<OutOfMemoryError> { books.readFolder() }
        assertEquals(listOf("pages Kettle Book.pdf", "pages Teapot Core.pdf"), books.done.filter { "pages" in it })
        assertEquals(2, tries())
        assertEquals(emptyList(), next())
    }

    private fun assertNothingKept(outcome: Outcome) {
        assertEquals(listOf(outcome, answered(Verdict.GaveLore)), books.readFolder().outcomes())
        assertEquals(0 to null, tries() to verdict())
    }

    @Test
    fun row12AFileThatIsGoneIsNoAnswer() {
        books.onOpen = { if (it == teapot) books.files -= teapot.address }
        assertNothingKept(Outcome.Unreachable)
        assertFalse("pages Teapot Core.pdf" in books.done)
    }

    @Test
    fun row12AlsoWhenItGoesWhileItIsRead() {
        books.pagesOf[teapot.name] = { PagesRead.Unreachable }
        assertNothingKept(Outcome.Unreachable)
        books.nextRun()
        books.pagesOf[teapot.name] = {
            books.files -= teapot.address
            MadeUpRun.pages
        }
        assertEquals(listOf<Outcome>(Outcome.Unreachable), books.readFolder().outcomes())
        assertEquals(0 to null, tries() to verdict())
    }

    @Test
    fun row13AFileThatChangesWhileItIsReadIsNoAnswer() {
        for (read in listOf(MadeUpRun.pages, PagesRead.Refused(Verdict.CannotBeRead))) {
            for (changed in listOf(teapot.copy(size = 101), teapot.copy(modified = 2))) {
                books.lore.removeAll()
                books.nextRun()
                books.files[teapot.address] = teapot
                books.pagesOf[teapot.name] = {
                    books.files[teapot.address] = changed
                    read
                }
                assertNothingKept(Outcome.Changed)
            }
        }
        assertEquals(listOf("Teapot Core"), next())
    }

    @Test
    fun row14WithoutRoomTheOthersGoOn() {
        books.pagesOf[teapot.name] = { PagesRead.NoRoom(5_000) }
        assertNothingKept(Outcome.NoRoom(5_000))
        assertEquals(listOf("Teapot Core"), next())
    }

    @Test
    fun row15WhenTheTryCantBeWrittenTheBookIsNotRead() {
        folder.mkdirs()
        folder.setWritable(false)
        assertEquals(RunResult(emptyList(), RunResult.End.StorageFailed), books.readFolder())
        assertFalse(books.done.any { it.startsWith("pages") })
        folder.setWritable(true)
        assertEquals(listOf("Teapot Core", "Kettle Book"), next())
    }

    @Test
    fun row16WhenTheReadingCantBeWrittenTheRunEnds() {
        books.rulesOf[teapot.name] = {
            folder.setWritable(false)
            MadeUpRun.gaveLore
        }
        assertEquals(RunResult(emptyList(), RunResult.End.StorageFailed), books.readFolder())
        folder.setWritable(true)
        assertEquals(1 to null, tries() to verdict())
        assertEquals(listOf("Kettle Book", "Teapot Core"), next())
    }

    @Test
    fun row17AReadingWithoutItsNoteIsFoundByTheDigest() {
        books.readFolder()
        val kept = books.lore.readings()
        File(folder, "device.json").delete()
        books.restart()
        books.lore.noteTries(teapot.address, Tries(100, 1, 1, "x", 1))
        assertEquals(emptyList(), next())
        assertEquals(kept, books.lore.readings())
        assertEquals(Verdict.GaveLore to 0, verdict() to tries())
    }

    @Test
    fun row18APdfThatNamesNoBookIsNotRemembered() {
        val holiday = books.put("Holiday.pdf")
        assertEquals(listOf<Outcome>(Outcome.UnknownBook), books.readChosen(holiday).outcomes())
        assertEquals(DeviceNotes(), books.lore.notes())
        assertEquals(listOf("Holiday.pdf 1/1", "page 1/1"), books.shown)
    }

    @Test
    fun row18AlsoWhenTheNoticeCantBeRead() {
        val holiday = books.put("Holiday.pdf")
        for (failure in listOf(IllegalStateException("a page"), StackOverflowError("a page"))) {
            val broken = object : AbstractList<TextPage>() {
                override val size = 1

                override fun get(index: Int) = throw failure
            }
            books.pagesOf[holiday.name] = { PagesRead.Pages(broken, null) }
            assertEquals(listOf<Outcome>(Outcome.UnknownBook), books.readChosen(holiday).outcomes())
            books.nextRun()
        }
    }

    @Test
    fun aChosenPdfUnderAnotherNameIsKnownByItsNotice() {
        val renamed = books.put("Holiday.pdf")
        books.pagesOf[renamed.name] = {
            PagesRead.Pages(listOf(page(text("Kettle Book \u00A9 2026, Paizo Inc.", 80, 700))), null)
        }
        assertEquals(listOf<Outcome>(answered(Verdict.GaveLore)), books.readChosen(renamed).outcomes())
        val name = books.lore.readings().getValue(ReadingName.bookKey("Kettle Book"))
        assertFalse(name.edition.isDated)
    }
}
