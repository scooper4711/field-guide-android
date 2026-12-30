package io.github.scooper4711.fieldguide.books

import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookPlanTest {
    private val root = Files.createTempDirectory("plan").toFile()
    private val books = MadeUpRun(root.resolve("lore"))

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    private fun read(): List<String> {
        books.done.clear()
        books.readFolder()
        books.nextRun()
        return books.done.filter { it.startsWith("pages") }.map { it.removePrefix("pages ") }
    }

    @Test
    fun ofAFolderTheLargestPdfOfEachBookIsRead() {
        books.put("Holiday.pdf")
        books.put("Maps.pdf", folder = "Teapot Core", size = 50)
        books.put("Teapot Core.pdf", size = 200)
        books.put("PZO00002E.pdf", size = 10)
        assertEquals(listOf("Teapot Core.pdf", "PZO00002E.pdf"), read())
        assertEquals(listOf("Teapot Core 1/2", "page 1/1", "Lamps & Spoons 2/2", "page 1/1"), books.shown)
    }

    @Test
    fun aChangedPdfIsReadAgainAndAnUnchangedOneIsNotEvenOpened() {
        books.put("Teapot Core.pdf")
        assertEquals(1, read().size)
        assertEquals(emptyList(), read())
        assertEquals(emptyList(), books.done)
        books.put("Teapot Core.pdf", modified = 2)
        assertEquals(1, read().size)
    }

    @Test
    fun aMovedPdfIsOpenedOnlyForItsDigest() {
        val old = books.put("Teapot Core.pdf")
        read()
        books.files.clear()
        books.put("Teapot Core.pdf", folder = "moved")
        assertEquals(emptyList(), read())
        assertEquals(listOf("open Teapot Core.pdf"), books.done)
        assertEquals(2, books.lore.notes().looked.size)
        assertTrue(old.address in books.lore.notes().looked)
    }

    @Test
    fun aBookWhoseLoreIsGoneIsReadAgain() {
        books.put("Teapot Core.pdf")
        read()
        books.folder.listFiles().orEmpty().filter { it.name.startsWith("fg-lore") }.forEach { it.delete() }
        assertEquals(1, read().size)
        assertEquals(1, books.done.size - books.done.count { it.startsWith("rules") })
    }

    @Test
    fun otherQuestionsOrRulesReadTheBookAgainWithoutANewDigest() {
        val file = books.put("Lamps & Spoons.pdf")
        read()
        val looked = books.lore.notes().looked.getValue(file.address)
        for (older in listOf(looked.copy(asked = Samples.asked), looked.copy(readerVersion = 0))) {
            books.lore.removeAll()
            books.lore.noteLookedAt(file.address, older)
            assertEquals(1, read().size)
            assertEquals(emptyList(), books.done.filter { it.startsWith("open") })
            assertEquals(looked, books.lore.notes().looked.getValue(file.address))
        }
    }

    @Test
    fun onlyTheSameLoreFromAnotherDeviceSparesTheReading() {
        books.put("Teapot Core.pdf")
        read()
        val own = books.lore.readings().values.single()
        val held = (books.lore.open(own) as Opened.Lore).reading
        val others = listOf(
            held to 0,
            held.copy(book = held.book.copy(readerVersion = BookAnswer.RULES_VERSION + 1)) to 0,
            held.copy(book = held.book.copy(readerVersion = 0)) to 1,
            held.copy(book = held.book.copy(sourceDigest = Samples.secondPrinting)) to 1,
            held.copy(asked = Samples.asked) to 1,
            held.copy(reader = "ios") to 1,
        )
        for ((other, readings) in others) {
            books.lore.removeAll()
            books.lore.keepReceived(other.name, ReadingFormat.bytes(other))
            assertEquals(readings, read().size, "${other.name}")
        }
    }

    @Test
    fun aChosenPdfThatAnsweredIsNotReadAgainButItsAnswerIsTold() {
        val teapot = books.put("Teapot Core.pdf")
        val kettle = books.put("Kettle Book.pdf")
        books.pagesOf[kettle.name] = { PagesRead.Refused(Verdict.IsProtected) }
        read()
        books.done.clear()
        val known = listOf(teapot to Verdict.GaveLore, kettle to Verdict.IsProtected)
            .map { (file, verdict) -> BookResult(file, Outcome.Answered(verdict)) }
        assertEquals(RunResult(emptyList(), RunResult.End.Done, known), books.readChosen(teapot, kettle))
        assertEquals(emptyList(), books.done)
    }

    private fun standings(vararg files: BookFile) = BookStanding.all(files.toList(), books.asking, books.lore)

    @Test
    fun everyBookOfTheListStandsSomewhereAndNoPdfIsOpened() {
        val none = standings(books.put("Holiday.pdf"))
        assertEquals(MadeUpList.list.books.map { BookStanding(it, null, Standing.Unread) }, none)
        val small = books.put("Maps.pdf", folder = "Teapot Core", size = 50)
        val large = books.put("Teapot Core.pdf", size = 200)
        assertEquals(large to Standing.Unread, standings(small, large).first().run { file to standing })
        assertEquals(emptyList(), books.done)
    }

    @Test
    fun aBookStandsAsItsLastTurnEnded() {
        val kettle = books.put("Kettle Book.pdf")
        fun standing(file: BookFile = kettle) =
            standings(file).single { it.book.title == "Kettle Book" }.standing
        books.pagesOf[kettle.name] = { PagesRead.Failed }
        for (expected in listOf(Standing.Failed, Standing.Parked)) {
            read()
            assertEquals(expected, standing())
        }
        assertEquals(Standing.Unread, standing(kettle.copy(modified = 2)))
        books.pagesOf[kettle.name] = { PagesRead.Refused(Verdict.CannotBeRead) }
        books.readChosen(kettle)
        assertEquals(Standing.Answered(Verdict.CannotBeRead), standing())
        books.nextRun()
        books.pagesOf.remove(kettle.name)
        val changed = books.put(kettle.name, modified = 2)
        books.readChosen(changed)
        assertEquals(Standing.Answered(Verdict.GaveLore), standing(changed))
    }

    @Test
    fun loreThatIsHereCountsWithoutItsPdf() {
        books.put("Kettle Book.pdf")
        read()
        val kettle = standings().single { it.book.title == "Kettle Book" }
        assertEquals(null to Standing.Answered(Verdict.GaveLore), kettle.file to kettle.standing)
    }

    @Test
    fun aFailureOfTheOldFileIsNotCountedForTheNewOne() {
        val file = books.put("Teapot Core.pdf")
        books.pagesOf[file.name] = { PagesRead.Failed }
        read()
        val changed = books.put(file.name, modified = 2)
        read()
        assertEquals(1, books.lore.notes().tries.getValue(changed.address).count)
    }

    @Test
    fun aTryOfAnotherFileOrOtherRulesDoesNotCount() {
        val file = books.put("Kettle Book.pdf")
        val asked = BookQuestions(emptyMap(), emptyMap(), wantsCreatures = true).asked
        val tries = Tries(file.size, file.modified, BookAnswer.RULES_VERSION, asked, Tries.MOST)
        books.lore.noteTries(file.address, tries)
        assertEquals(emptyList(), read())
        val others = listOf(
            tries.copy(size = 1), tries.copy(modified = 9), tries.copy(readerVersion = 0),
            tries.copy(asked = Samples.asked),
        )
        for (other in others) {
            books.lore.removeAll()
            books.lore.noteTries(file.address, other)
            assertEquals(1, read().size, "$other")
        }
    }

    @Test
    fun theTimeLimitGivesItsOrderUnlessItIsClosed() {
        val isUp = CountDownLatch(1)
        TimeLimit.of(1).start(isUp::countDown).use { assertTrue(isUp.await(1, TimeUnit.MINUTES)) }
        TimeLimit.of(Long.MAX_VALUE / 4).start { error("Closed before") }.close()
    }
}
