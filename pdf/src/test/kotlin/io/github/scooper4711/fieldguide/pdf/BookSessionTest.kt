package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookSessionTest {
    private val folder = Files.createTempDirectory("session").toFile()
    private val disk = MemoryDisk()
    private val session = BookSession(ScratchFiles(folder, disk), limitMillis = 60_000)
    private val heard = mutableListOf<Pair<Int, Int>>()
    private var isCanceled = false
    private val watch = object : ReadingWatch {
        override val isCanceled get() = this@BookSessionTest.isCanceled
        override fun onPage(number: Int, count: Int) {
            heard += number to count
        }
    }

    private class FakeReader(private val sent: ByteArray, private val refusal: Exception? = null) : RemoteReader {
        private val input = sent.inputStream()
        var closings = 0
        override fun start() {
            refusal?.let { throw it }
        }
        override fun isReadable(millis: Int) = sent.isNotEmpty()
        override fun readSome(into: ByteArray, offset: Int, count: Int) =
            input.read(into, offset, count).coerceAtLeast(0)
        override fun close() {
            closings++
        }
    }

    private val wholeBook = ByteArrayOutputStream().also { bytes ->
        PageWriter(bytes).run {
            take(BookPage(1, 1, TextPage(Box(0.0, 0.0, 1.0, 1.0), emptyList())))
            end(Verdict.READ)
        }
    }.toByteArray()

    private fun read(reader: FakeReader, bookBytes: Long = 100) = session.read(bookBytes, watch) { reader }

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun readsABookAndClosesEverything() {
        val reader = FakeReader(wholeBook)
        val reading = read(reader)
        assertEquals(Verdict.READ to 1, reading.verdict to reading.pages.size)
        assertEquals(listOf(1 to 1), heard)
        assertEquals(1, reader.closings)
        assertEquals(1, disk.opened.single().closings)
        assertEquals(roomToRead(100), disk.reserved)
    }

    @Test
    fun onlyAFullDiskIsNoRoom() {
        disk.free = roomToRead(100) - 1
        val refused = read(FakeReader(wholeBook))
        assertEquals(Verdict.NO_ROOM to roomToRead(100), refused.verdict to refused.needed)
        assertEquals(emptyList(), disk.opened)
        disk.free++
        assertEquals(Verdict.READ, read(FakeReader(wholeBook)).verdict)
        disk.refusal = IOException("no such file")
        assertEquals(Verdict.NOT_THIS_TIME, read(FakeReader(wholeBook)).verdict)
        assertEquals(Verdict.NOT_THIS_TIME, read(FakeReader(wholeBook), bookBytes = -1).verdict)
    }

    @Test
    fun aReaderThatDoesNotStartIsNotThisTimeAndIsClosed() {
        val reader = FakeReader(wholeBook, IOException("refused"))
        assertEquals(Verdict.NOT_THIS_TIME, read(reader).verdict)
        assertEquals(1, reader.closings)
        assertEquals(1, disk.opened.single().closings)
    }

    @Test
    fun aMistakeOfOursIsLoudAndClosesTheReaderToo() {
        val reader = FakeReader(wholeBook, IllegalArgumentException("Illegal instanceName"))
        assertFailsWith<IllegalArgumentException> { read(reader) }
        assertEquals(1, reader.closings)
    }

    @Test
    fun aReaderThatHangsIsLeftWhenTheUserCancels() {
        isCanceled = true
        val reader = FakeReader(ByteArray(0))
        assertEquals(Verdict.NOT_THIS_TIME, read(reader).verdict)
        assertEquals(1, reader.closings)
    }

    /** A limit of 10 ms, less the 5 seconds the app waits longer. */
    @Test
    fun aReaderThatHangsIsLeftShortlyAfterItsLimit() {
        val impatient = BookSession(ScratchFiles(folder, disk), limitMillis = -4_990)
        val start = System.nanoTime()
        assertEquals(Verdict.NOT_THIS_TIME, impatient.read(100, watch) { FakeReader(ByteArray(0)) }.verdict)
        assertEquals(true, System.nanoTime() - start >= 9_000_000)
    }
}
