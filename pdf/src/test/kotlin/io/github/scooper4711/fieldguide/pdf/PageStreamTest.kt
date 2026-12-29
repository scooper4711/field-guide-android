package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.TextLine
import io.github.scooper4711.fieldguide.lore.TextPage
import io.github.scooper4711.fieldguide.lore.TextRun
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.time.Instant
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PageStreamTest {
    private val runs = listOf(TextRun("Edicts ", "A-Bold", 9.0), TextRun("oil the hinges \u2013 caf\u00E9", "A", 9.5))
    private val line = TextLine(runs, Box(72.4, 600.0, 200.0, 10.0))
    private val word = TextLine(listOf(TextRun("DEITY", "A-Bold", 9.0)), Box(72.4, 580.0, 20.0, 10.0))
    private val page = TextPage(Box(0.0, 0.0, 603.0, 783.0), listOf(line), listOf(word))
    private val bytes = ByteArrayOutputStream()
    private val writer = PageWriter(bytes)

    private fun read(from: ByteArray = bytes.toByteArray()): Pair<List<BookPage>, Verdict> {
        val pages = mutableListOf<BookPage>()
        val verdict = PageReader(from.inputStream()).read(pages::add)
        return pages to verdict
    }

    @Test
    fun givesBackThePagesAndTheVerdict() {
        writer.take(BookPage(1, 2, page))
        writer.take(BookPage(2, 2, TextPage(page.frame, emptyList())))
        writer.end(Verdict.READ)
        val (pages, verdict) = read()
        assertEquals(listOf(page, TextPage(page.frame, emptyList())), pages.map { it.text })
        assertEquals(listOf(1 to 2, 2 to 2), pages.map { it.number to it.count })
        assertEquals(Verdict.READ, verdict)
    }

    @Test
    fun aStreamThatStopsHasNoVerdict() {
        writer.take(BookPage(1, 2, page))
        val whole = bytes.toByteArray()
        for (size in listOf(whole.size, whole.size - 1, 1, 0)) {
            assertFailsWith<EOFException>("$size bytes") { read(whole.copyOf(size)) }
        }
    }

    @Test
    fun onlyAWholeBookIsGiven() {
        val heard = mutableListOf<Pair<Int, Int>>()
        fun reading(from: ByteArray) =
            PageReader(from.inputStream()).reading { number, count -> heard += number to count }
        writer.take(BookPage(1, 1, page))
        val unended = bytes.toByteArray()
        assertEquals(Verdict.NOT_THIS_TIME to emptyList(), reading(unended).let { it.verdict to it.pages })
        val broken = unended + byteArrayOf(2, Verdict.BROKEN.ordinal.toByte()) + ByteArray(Long.SIZE_BYTES)
        assertEquals(Verdict.BROKEN to emptyList(), reading(broken).let { it.verdict to it.pages })
        writer.end(Verdict.READ)
        assertEquals(Verdict.READ to listOf(page), reading(bytes.toByteArray()).let { it.verdict to it.pages })
        assertEquals(List(3) { 1 to 1 }, heard)
    }

    @Test
    fun theBooksDateComesWithTheVerdictWhenItCanBeRight() {
        val today = Instant.parse("2026-12-29T12:00:00Z")
        fun sent(modified: Instant?, verdict: Verdict = Verdict.READ): Instant? {
            bytes.reset()
            writer.end(verdict, modified)
            return PageReader(bytes.toByteArray().inputStream(), today = today).reading { _, _ -> }.modified
        }
        val right = listOf("1993-01-01T00:00:00Z", "2026-03-01T08:30:15Z", "2026-12-30T12:00:00Z").map(Instant::parse)
        assertEquals(right, right.map { sent(it) })
        val wrong = listOf("1992-12-31T23:59:59Z", "2026-12-30T12:00:01Z", "9999-01-01T00:00:00Z").map(Instant::parse)
        assertEquals(List(4) { null }, (wrong + null).map { sent(it) })
        assertEquals(null, sent(right.first(), Verdict.BROKEN))
        val cut = bytes.toByteArray().let { it.copyOf(it.size - 1) }
        assertEquals(Verdict.NOT_THIS_TIME, PageReader(cut.inputStream()).reading { _, _ -> }.verdict)
    }

    @Test
    fun everyLimitHolds() {
        writer.take(BookPage(1, 1, page))
        writer.end(Verdict.READ)
        val tight = listOf(
            PageReader.Limits(pages = 0), PageReader.Limits(lines = 0), PageReader.Limits(words = 0),
            PageReader.Limits(runs = 1), PageReader.Limits(bookLines = 1),
            PageReader.Limits(textBytes = 5), PageReader.Limits(allBytes = 100),
        )
        for (limits in tight) {
            val reading = PageReader(bytes.toByteArray().inputStream(), limits).reading { _, _ -> }
            assertEquals(Verdict.TOO_LARGE to emptyList(), reading.let { it.verdict to it.pages })
        }
    }

    @Test
    fun aNumberThatIsNoneAndPagesOutOfOrderAreRefused() {
        writer.take(BookPage(1, 1, TextPage(Box(0.0, Double.NaN, 1.0, 1.0), emptyList())))
        assertFailsWith<IOException> { read() }
        for ((number, count) in listOf(2 to 2, 1 to 0)) {
            bytes.reset()
            writer.take(BookPage(number, count, page))
            assertFailsWith<IOException>("$number of $count") { read() }
        }
    }

    @Test
    fun whatNoWriterWritesIsRefused() {
        assertFailsWith<IOException> { read(byteArrayOf(7)) }
        assertFailsWith<IOException> { read(byteArrayOf(2, 99)) }
        assertFailsWith<IOException> { read(byteArrayOf(2, Verdict.TOO_LARGE.ordinal.toByte())) }
        for (count in listOf(-1, Int.MAX_VALUE)) {
            val stream = byteArrayOf(1) + ByteBuffer.allocate(4).putInt(count).array()
            assertFailsWith<IOException> { read(stream) }
            val verdict = PageReader(stream.inputStream()).reading { _, _ -> }.verdict
            assertEquals(if (count < 0) Verdict.NOT_THIS_TIME else Verdict.TOO_LARGE, verdict)
        }
    }
}
