package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.PagesRead
import io.github.scooper4711.fieldguide.books.PagesWatch
import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.Closeable
import java.io.IOException
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import io.github.scooper4711.fieldguide.books.Verdict as Answer

class PickedBooksTest {
    private class OpenFile(val address: String, private val failsToClose: Boolean) : Closeable {
        var closings = 0
        override fun close() {
            closings++
            if (failsToClose) throw IOException("closing")
        }
    }

    private class MadeUpFiles : PickedFiles<OpenFile> {
        var isThere = true
        var failToClose = false
        val opened = mutableListOf<OpenFile>()

        override fun facts(address: String) = ifThere { FileFacts(7, 8) }
        override fun stream(address: String) = ifThere { address.byteInputStream() }
        override fun open(address: String) = ifThere { OpenFile(address, failToClose).also(opened::add) }
        private fun <T> ifThere(give: () -> T) = if (isThere) give() else throw IOException("gone")
    }

    private val files = MadeUpFiles()
    private val file = BookFile("content://kettle", "Kettle Book.pdf", folder = "Kettles", size = 1, modified = 2)
    private val heard = mutableListOf<Pair<Int, Int>>()
    private var isCanceled = false
    private val watch = object : PagesWatch {
        override val isCanceled get() = this@PickedBooksTest.isCanceled
        override fun onPage(number: Int, count: Int) {
            heard += number to count
        }
    }

    private fun read(reading: Reading) = PickedBooks(files) { _, _ -> reading }.read(file, watch)

    @Test
    fun everyVerdictOfTheReaderHasItsAnswer() {
        val pages = listOf(TextPage(Box(0.0, 0.0, 1.0, 1.0), emptyList()))
        val date = Instant.parse("2026-03-01T08:30:00Z")
        val expected = mapOf(
            Verdict.READ to PagesRead.Pages(pages, date),
            Verdict.PROTECTED to PagesRead.Refused(Answer.IsProtected),
            Verdict.BROKEN to PagesRead.Refused(Answer.CannotBeRead),
            Verdict.TOO_LARGE to PagesRead.Refused(Answer.CannotBeRead),
            Verdict.NOT_THIS_TIME to PagesRead.Failed,
            Verdict.NO_ROOM to PagesRead.NoRoom(310),
        )
        assertEquals(expected, Verdict.entries.associateWith { read(Reading(it, pages, date, needed = 310)) })
        assertEquals(List(Verdict.entries.size) { 1 }, files.opened.map { it.closings })
    }

    @Test
    fun aFileThatFailsToCloseWasReadAllTheSame() {
        files.failToClose = true
        assertEquals(PagesRead.Pages(emptyList(), null), read(Reading(Verdict.READ)))
        assertEquals(1, files.opened.single().closings)
    }

    @Test
    fun theReaderGetsTheFileAndTheRunHearsOfItsPages() {
        val books = PickedBooks(files) { book, reading ->
            assertEquals(file.address to 0, book.address to book.closings)
            reading.onPage(1, 2)
            assertFalse(reading.isCanceled)
            isCanceled = true
            assertTrue(reading.isCanceled)
            Reading(Verdict.NOT_THIS_TIME)
        }
        books.read(file, watch)
        assertEquals(listOf(1 to 2), heard)
    }

    @Test
    fun aFileIsFoundByItsAddressAsItIsNow() {
        val books = PickedBooks(files) { _, _ -> error("Nothing is read") }
        assertEquals(file.copy(size = 7, modified = 8), books.now(file))
        assertEquals(file.address, books.open(file).reader().readText())
        files.isThere = false
        assertNull(books.now(file))
        assertFailsWith<IOException> { books.open(file) }
        assertEquals(PagesRead.Unreachable, books.read(file, watch))
    }
}
