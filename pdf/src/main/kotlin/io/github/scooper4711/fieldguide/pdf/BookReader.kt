package io.github.scooper4711.fieldguide.pdf

import com.tom_roush.pdfbox.pdfparser.PDFParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.IOException
import java.io.Writer
import java.time.Instant

/** A page of a book: `number` of `count`, counted from 1. */
class BookPage(val number: Int, val count: Int, val text: TextPage)

/** Where a reader's pages go. It throws an [IOException] when nobody takes them anymore. */
internal fun interface PageSink {
    fun take(page: BookPage)
}

/** Reads one book's pages with PDFBox, in one thread, and says how it went. */
internal class BookReader(private val book: PlacedFile, private val scratch: PlacedFile) {
    private var isProtected = false
    private var isUnwanted = false

    /** When the PDF was last changed, by its own word: known once it is read, null when it doesn't say. */
    var modified: Instant? = null
        private set

    fun read(sink: PageSink): Verdict {
        val verdict = attempt(sink)
        // PDFBox may have mended over a failed read or write, and then even a whole-looking book isn't one.
        return if (isUnwanted || book.failure != null || scratch.failure != null) Verdict.NOT_THIS_TIME else verdict
    }

    /**
     * What the parser says. It catches errors too, since a PDF nobody has checked decides what happens here: a deeply
     * nested one overflows the stack, and one with a certificate asks for a library that is left out on purpose.
     */
    @Suppress("TooGenericExceptionCaught")
    private fun attempt(sink: PageSink): Verdict =
        try {
            BookScratch(scratch).use { storage ->
                val parser = PDFParser(BookSource(book), "", storage)
                parse(parser)
                parser.pdDocument.use { document ->
                    modified = date(document)
                    handOver(document, sink)
                }
            }
            Verdict.READ
        } catch (_: InvalidPasswordException) {
            Verdict.PROTECTED
        } catch (_: OutOfMemoryError) {
            Verdict.NOT_THIS_TIME
        } catch (_: Throwable) {
            if (isProtected) Verdict.PROTECTED else Verdict.BROKEN
        }

    /** Parses the book. When that fails on an encrypted one, the encryption is why. */
    private fun parse(parser: PDFParser) {
        var isParsed = false
        try {
            parser.parse()
            isParsed = true
        } finally {
            if (!isParsed) isProtected = runCatching { parser.document.isEncrypted }.getOrDefault(false)
        }
    }

    /** A date that is none leaves the book undated: it doesn't make it a broken one. */
    private fun date(document: PDDocument): Instant? =
        runCatching { document.documentInformation.modificationDate?.toInstant() }.getOrNull()

    private fun handOver(document: PDDocument, sink: PageSink) {
        val count = document.numberOfPages
        var given = 0
        fun give(page: TextPage) {
            if (given == count) throw IOException("reading the pages: more than the $count it says it has")
            given++
            try {
                sink.take(BookPage(given, count, page))
            } catch (error: IOException) {
                isUnwanted = true
                throw error
            }
        }
        fun giveBlanksUpTo(number: Int) {
            while (given < number) give(TextPage(LetterStripper.frame(document.getPage(given)), emptyList()))
        }
        LetterStripper { number, page ->
            giveBlanksUpTo(number - 1)
            give(page)
        }.writeText(document, Nowhere)
        giveBlanksUpTo(count)
    }

    /** The stripper writes the text it reads somewhere, too. */
    private object Nowhere : Writer() {
        override fun write(letters: CharArray, offset: Int, count: Int) = Unit
        override fun flush() = Unit
        override fun close() = Unit
    }
}
