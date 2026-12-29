package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.IOException
import java.io.InputStream
import java.time.Instant

/**
 * One of the user's PDFs, as Android's file picker tells of it.
 *
 * @property folder the name of the folder it is in, or empty
 * @property size in bytes
 * @property modified when it last changed, in milliseconds
 */
data class BookFile(
    val address: String,
    val name: String,
    val folder: String = "",
    val size: Long,
    val modified: Long,
)

/** The user's PDFs as a [BookRun] needs them. What opens them is another module's, and Android's. */
interface BookPages {
    /** The file as it is now, or null when it is gone or may not be opened anymore. */
    fun now(file: BookFile): BookFile?

    @Throws(IOException::class)
    fun open(file: BookFile): InputStream

    /** Reads the pages. It takes minutes on a slow phone, so it asks `watch` a few times a second whether to stop. */
    fun read(file: BookFile, watch: PagesWatch): PagesRead
}

/** What the reader of a book's pages tells, and asks. */
interface PagesWatch {
    fun onPage(number: Int, count: Int)

    val isCanceled: Boolean
}

/** What came of reading a book's pages. */
sealed interface PagesRead {
    /** @property modified the PDF's own date, if it has one */
    data class Pages(val pages: List<TextPage>, val modified: Instant?) : PagesRead

    /**
     * The book itself is the reason that there are no pages, now and later.
     *
     * @property verdict that it is protected, or can't be read: broken, or with more in it than any book has
     */
    data class Refused(val verdict: Verdict) : PagesRead

    /** @property needed how many bytes have to be free */
    data class NoRoom(val needed: Long) : PagesRead

    /** The file is gone or may not be opened. */
    data object Unreachable : PagesRead

    /** The reader died, was too slow, or was stopped. Nothing is known about the book. */
    data object Failed : PagesRead
}
