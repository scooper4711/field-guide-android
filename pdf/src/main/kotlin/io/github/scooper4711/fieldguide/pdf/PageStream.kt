package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.lore.Box
import io.github.scooper4711.fieldguide.lore.TextLine
import io.github.scooper4711.fieldguide.lore.TextPage
import io.github.scooper4711.fieldguide.lore.TextRun
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Pages on their way from the reader's process to the app's: each after a [PAGE], then an [END], the verdict
 * and the book's own date. A
 * stream without an end is a reader that died. **Never store it:** it goes between two processes of one build, so it
 * has no version.
 */
internal class PageWriter(output: OutputStream) : PageSink {
    private val out = DataOutputStream(output.buffered())

    override fun take(page: BookPage) {
        out.writeByte(PAGE)
        out.writeInt(page.number)
        out.writeInt(page.count)
        write(page.text.frame)
        out.writeInt(page.text.lines.size)
        page.text.lines.forEach(::write)
        out.writeInt(page.text.words.size)
        page.text.words.forEach(::write)
        out.flush()
    }

    fun end(verdict: Verdict, modified: Instant? = null) {
        out.writeByte(END)
        out.writeByte(verdict.ordinal)
        out.writeLong(modified?.toEpochMilli() ?: NO_DATE)
        out.flush()
    }

    private fun write(line: TextLine) {
        write(line.box)
        out.writeInt(line.runs.size)
        for (run in line.runs) {
            write(run.text)
            write(run.font)
            out.writeDouble(run.size)
        }
    }

    private fun write(box: Box) = listOf(box.left, box.bottom, box.width, box.height).forEach(out::writeDouble)

    private fun write(text: String) {
        val bytes = text.toByteArray()
        out.writeInt(bytes.size)
        out.write(bytes)
    }
}

/**
 * Reads what a [PageWriter] wrote. The reader's process has had a PDF nobody checked in it, so its word isn't taken
 * for anything: every count, every number and the whole have limits, and what passes one is an [IOException].
 */
internal class PageReader(
    input: InputStream, private val limits: Limits = Limits(), private val today: Instant = Instant.now(),
) {
    /**
     * More than any book we have counted: the largest of thirteen has 70,643 lines and words, and 7 MB. A book beyond
     * them is remembered as one that can't be read, so raising one of them takes a new `BookAnswer.RULES_VERSION` too,
     * or that book is never read again.
     *
     * `bookLines` and `allBytes` are also what fits in memory. Android 10 promises an app on a phone of 280 to 320 dpi
     * 80 MB, and the worst books of this size take up to 60 MB there, the rules' work included. That was measured with
     * nothing beside them, so the other 20 MB are all the app has for itself. With 200,000 lines two of them ran out
     * of memory, so raising these two takes that measurement again.
     */
    class Limits(
        val pages: Int = 5_000,
        val lines: Int = 5_000,
        val words: Int = 10_000,
        val bookLines: Int = 100_000,
        val runs: Int = 2_000,
        val textBytes: Int = 100_000,
        val allBytes: Long = 12_000_000,
    )

    private val input = DataInputStream(input.buffered())
    private var bytesLeft = limits.allBytes
    private var linesLeft = limits.bookLines

    /**
     * The book, when the stream says that all of it was read. `onPage` hears each page's number and how many there are.
     * A stream that stops, or that no [PageWriter] wrote, is the device's fault and not the book's; one with too much
     * in it is a book the app doesn't take.
     */
    fun reading(onPage: (Int, Int) -> Unit): Reading {
        val pages = mutableListOf<TextPage>()
        return try {
            val verdict = read { page ->
                pages += page.text
                onPage(page.number, page.count)
            }
            val modified = date()
            if (verdict == Verdict.READ) Reading(verdict, pages, modified) else Reading(verdict)
        } catch (_: OverLimit) {
            Reading(Verdict.TOO_LARGE)
        } catch (_: IOException) {
            Reading(Verdict.NOT_THIS_TIME)
        }
    }

    /** Gives each page to `use` and returns the verdict the stream ends in. */
    fun read(use: (BookPage) -> Unit): Verdict {
        var count = 0
        while (true) {
            when (val mark = input.readByte().toInt()) {
                PAGE -> use(page(number = ++count))
                END -> return verdict()
                else -> throw IOException("no such mark: $mark")
            }
        }
    }

    private fun verdict(): Verdict =
        Verdict.entries.getOrNull(input.readByte().toInt())?.takeIf { it != Verdict.TOO_LARGE }
            ?: throw IOException("no verdict of a reader's")

    /**
     * The newest edition of a book wins on every device, and this date is only what the PDF says: one before there were
     * PDFs, or later than tomorrow, is none.
     */
    private fun date(): Instant? =
        Instant.ofEpochMilli(input.readLong()).takeIf { it >= FIRST_PDF && it <= today.plus(1, ChronoUnit.DAYS) }

    private fun page(number: Int): BookPage {
        val page = BookPage(count(limits.pages), count(limits.pages), text())
        if (page.number != number || page.count < number) throw IOException("page ${page.number} instead of $number")
        return page
    }

    private fun text() = TextPage(box(), list(limits.lines, ::line), list(limits.words, ::line))

    /** A line or a word: in memory each is many times what it is here. */
    private fun line(): TextLine {
        if (--linesLeft < 0) throw OverLimit("more than ${limits.bookLines} lines and words")
        val box = box()
        return TextLine(list(limits.runs) { TextRun(string(), string(), number()) }, box)
    }

    private fun box() = Box(number(), number(), number(), number())

    private fun number(): Double {
        spend(Double.SIZE_BYTES)
        return input.readDouble().also { if (!it.isFinite()) throw IOException("a number that is none") }
    }

    private fun string(): String {
        val bytes = ByteArray(count(limits.textBytes))
        spend(bytes.size)
        input.readFully(bytes)
        return String(bytes)
    }

    private fun <T> list(most: Int, item: () -> T): List<T> = List(count(most)) { item() }

    private fun count(most: Int): Int {
        spend(Int.SIZE_BYTES)
        val count = input.readInt()
        if (count < 0) throw IOException("a count of $count")
        if (count > most) throw OverLimit("a count of $count, over $most")
        return count
    }

    private fun spend(bytes: Int) {
        bytesLeft -= bytes
        if (bytesLeft < 0) throw OverLimit("more than ${limits.allBytes} bytes")
    }
}

/** The book has more of something than any book has. The app counts for itself, so this is about the book. */
private class OverLimit(what: String) : IOException(what)

private const val PAGE = 1
private const val END = 2

/** What goes over the pipe for a book without a date: long before the first PDF. */
private const val NO_DATE = Long.MIN_VALUE
private val FIRST_PDF: Instant = Instant.parse("1993-01-01T00:00:00Z")
