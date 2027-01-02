package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.LoreStorageError
import io.github.scooper4711.fieldguide.books.PagesRead
import io.github.scooper4711.fieldguide.catalog.CatalogException
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SourcebooksTest {
    private val root = Files.createTempDirectory("sourcebooks").toFile()
    private val made = MadeUpBooks(root)
    private val books = made.sourcebooks()
    private val shown get() = books.state.value
    private val teapot = made.pdf("Teapot Core")
    private val kettle = made.pdf("Kettle Book")
    private val holiday = made.pdf("Holiday")

    @AfterTest
    fun cleanUp() {
        made.loreFolder.setWritable(true)
        root.deleteRecursively()
    }

    private fun states() = shown.rows.associate { it.book.title to it.state }

    private fun chooseFolder() {
        made.folders["Books"] = listOf(teapot, kettle)
        books.chooseFolder("Books")
    }

    private fun readFolder() {
        chooseFolder()
        books.work()
    }

    @Test
    fun aFirstLookShowsTheListAndReadsNothing() {
        books.refresh()
        assertEquals(listOf(BookState.NotProcessed), shown.rows.map { it.state }.distinct())
        assertEquals(SourcebooksState(shown.rows), shown)
        assertEquals(0 to emptyList<String>(), made.starts to made.read.toList())
    }

    @Test
    fun aChosenFolderIsReadByTheWorker() {
        books.refresh()
        chooseFolder()
        assertEquals(1 to RunProgress(), made.starts to shown.progress)
        assertEquals(emptyList(), made.read)
        books.work()
        assertEquals(listOf("Teapot Core.pdf", "Kettle Book.pdf"), made.read)
        val states = mapOf("Teapot Core" to BookState.Processed, "Kettle Book" to BookState.Processed,
                           "Old Lamps" to BookState.NotProcessed)
        assertEquals(states, states())
        assertNull(shown.progress)
        assertEquals(RunMessage.Processed(2) to ChosenFolder("Books", true), shown.message to shown.folder)
        assertEquals(2, books.loreChanges.value)
        books.checkAgain()
        assertNull(shown.message)
        books.work()
        assertEquals(RunMessage.NothingNew to 2, shown.message to books.loreChanges.value)
    }

    @Test
    fun whileABookIsReadTheScreenSaysHowFarItIs() {
        made.reading[kettle.name] = {
            assertEquals(RunProgress("Kettle Book", 2, 2, page = 1, pages = 2), shown.progress)
            assertEquals(BookState.Processed to BookState.BeingRead,
                         states()["Teapot Core"] to states()["Kettle Book"])
            PagesRead.Failed
        }
        readFolder()
        assertEquals(BookState.Failed, states()["Kettle Book"])
        assertEquals(RunMessage.Processed(1), shown.message)
    }

    @Test
    fun aPdfAddedMeanwhileIsReadAfterwardByTheSameWorker() {
        made.reading[teapot.name] = {
            books.add(listOf(made.pdf("Old Lamps")))
            books.work()
            assertEquals("Teapot Core", shown.progress?.title, "a second worker does nothing")
            PagesRead.Failed
        }
        readFolder()
        assertEquals(listOf("Teapot Core.pdf", "Kettle Book.pdf", "Old Lamps.pdf"), made.read)
        assertEquals(BookState.Processed, states()["Old Lamps"])
        assertNull(shown.progress)
    }

    @Test
    fun cancelingStopsTheRunAndForgetsWhatWaits() {
        made.reading[teapot.name] = {
            books.add(listOf(holiday))
            books.cancel()
            PagesRead.Failed
        }
        readFolder()
        assertEquals(listOf("Teapot Core.pdf"), made.read)
        assertEquals(BookState.NotProcessed, states()["Teapot Core"])
        assertEquals(null to null, shown.progress to shown.message)
        books.checkAgain()
        books.removeLore()
        assertEquals(RunProgress(), shown.progress)
        books.cancel()
        books.work()
        assertEquals(1 to null, made.read.size to shown.progress)
    }

    @Test
    fun anAddedPdfSaysWhatCameOfItAndTheFoldersResultsStay() {
        made.reading[kettle.name] = { PagesRead.NoRoom(310) }
        readFolder()
        books.add(listOf(holiday, teapot))
        books.work()
        assertEquals(listOf(AddedPdf(holiday, BookState.Unknown), AddedPdf(teapot, BookState.AlreadyProcessed)),
                     shown.added)
        assertEquals(BookState.NeedsRoom(310), states()["Kettle Book"])
        made.reading.clear()
        books.checkAgain()
        books.work()
        assertEquals(BookState.Processed, states()["Kettle Book"])
    }

    @Test
    fun aFolderThatIsGoneIsSaid() {
        readFolder()
        made.folders.clear()
        books.checkAgain()
        books.work()
        assertEquals(RunMessage.FolderGone to ChosenFolder(null, false), shown.message to shown.folder)
        assertEquals(BookState.Processed, states()["Teapot Core"])
        assertNull(shown.progress)
    }

    @Test
    fun anotherFolderOrNoneGivesThePermissionBackAndKeepsTheLore() {
        readFolder()
        books.chooseFolder("Books")
        assertEquals(emptyList(), made.letGo)
        made.folders["More"] = emptyList()
        books.chooseFolder("More")
        books.work()
        assertEquals(listOf("Books"), made.letGo)
        assertEquals(RunMessage.NothingNew, shown.message)
        books.stopReadingFolder()
        assertEquals(listOf("Books", "More"), made.letGo)
        assertNull(shown.message)
        assertNull(shown.folder)
        assertEquals(BookState.Processed, states()["Teapot Core"])
    }

    @Test
    fun aReadingThatAndroidEndsSaysSoUntilTheNextOne() {
        books.stopForTime()
        assertNull(shown.message)
        made.reading[kettle.name] = {
            books.stopForTime()
            PagesRead.Failed
        }
        readFolder()
        assertEquals(null to RunMessage.TimeUp, shown.progress to shown.message)
        books.checkAgain()
        assertNull(shown.message)
    }

    @Test
    fun removingTheLoreWaitsUntilNothingIsRead() {
        made.reading[kettle.name] = {
            books.removeLore()
            PagesRead.Failed
        }
        readFolder()
        assertEquals(BookState.Processed, states()["Teapot Core"])
        val changes = books.loreChanges.value
        books.removeLore()
        assertEquals(setOf(BookState.NotProcessed), states().values.toSet())
        assertEquals(changes + 1 to null, books.loreChanges.value to shown.message)
        assertEquals(ChosenFolder("Books", true), shown.folder)
    }

    /** The other way around, the next sync would bring the lore back. */
    @Test
    fun syncIsTurnedOffBeforeTheLoreGoesAndOnlyWhenNothingIsRead() {
        val held = mutableListOf<Int>()
        made.turnSyncOff = { held += made.lore.readings().size }
        made.reading[kettle.name] = {
            books.removeLore()
            PagesRead.Failed
        }
        readFolder()
        assertEquals(emptyList(), held)
        books.removeLore()
        assertEquals(listOf(1) to 0, held.toList() to made.lore.readings().size)
    }

    @Test
    fun theLoreStaysWhenSyncCannotBeTurnedOff() {
        readFolder()
        made.turnSyncOff = { throw LoreStorageError("Removing the note", "the disk is full") }
        books.removeLore()
        assertEquals(2 to RunMessage.NotSaved, made.lore.readings().size to shown.message)
    }

    @Test
    fun withoutAListNothingIsReadAndTheScreenSaysSo() {
        for (failure in listOf(IOException(), IllegalArgumentException(), CatalogException("", IOException()))) {
            made.knowledge = { throw failure }
            val broken = made.sourcebooks()
            broken.refresh()
            assertTrue(broken.state.value.isListBroken)
            broken.add(listOf(teapot))
            broken.work()
            assertNull(broken.state.value.progress)
        }
        assertEquals(emptyList(), made.read)
    }

    @Test
    fun aDeviceThatDoesNotWriteEndsEverything() {
        readFolder()
        made.loreFolder.setWritable(false)
        books.add(listOf(made.pdf("Old Lamps")))
        books.add(listOf(holiday))
        books.work()
        assertEquals(2, made.read.size)
        assertEquals(RunMessage.NotSaved to null, shown.message to shown.progress)
        books.stopReadingFolder()
        assertEquals(RunMessage.NotSaved to ChosenFolder("Books", true), shown.message to shown.folder)
        assertEquals(emptyList(), made.letGo)
    }

    @Test
    fun aWorkerThatFailsLeavesRoomForTheNext() {
        made.reading[teapot.name] = { error("a bug") }
        assertFailsWith<IllegalStateException> { readFolder() }
        made.reading.clear()
        books.checkAgain()
        books.work()
        assertEquals(BookState.Processed, states()["Kettle Book"])
        assertNull(shown.progress)
    }

    @Test
    fun aThreadThatSomeoneElseWantsIsGivenUp() {
        made.reading[teapot.name] = {
            Thread.currentThread().interrupt()
            PagesRead.Failed
        }
        chooseFolder()
        books.add(listOf(holiday))
        books.work()
        assertTrue(Thread.interrupted())
        assertEquals(listOf("Teapot Core.pdf"), made.read)
        assertEquals(BookState.NotProcessed, states()["Teapot Core"])
        assertNull(shown.progress)
    }
}
