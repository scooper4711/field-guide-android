package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookPages
import io.github.scooper4711.fieldguide.books.PagesRead
import io.github.scooper4711.fieldguide.books.PagesWatch
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import io.github.scooper4711.fieldguide.books.Verdict as Answer

/** The files behind the addresses that Android's file picker gave. What opens them is another app's. */
interface PickedFiles<F : Closeable> {
    @Throws(IOException::class)
    fun facts(address: String): FileFacts

    @Throws(IOException::class)
    fun stream(address: String): InputStream

    /** The file, open for the reader. */
    @Throws(IOException::class)
    fun open(address: String): F
}

/**
 * What the other app says about a file.
 *
 * @property size in bytes, and 0 when it doesn't say
 * @property modified when it last changed, in milliseconds, and 0 when it doesn't say
 */
data class FileFacts(val size: Long, val modified: Long)

/** The user's PDFs for a run through many books: finds each by its address, and has `reader` read it. */
class PickedBooks<F : Closeable>(
    private val files: PickedFiles<F>, private val reader: (F, ReadingWatch) -> Reading,
) : BookPages {
    override fun now(file: BookFile): BookFile? = try {
        files.facts(file.address).let { file.copy(size = it.size, modified = it.modified) }
    } catch (_: IOException) {
        null
    }

    override fun open(file: BookFile): InputStream = files.stream(file.address)

    override fun read(file: BookFile, watch: PagesWatch): PagesRead {
        val book = try {
            files.open(file.address)
        } catch (_: IOException) {
            return PagesRead.Unreachable
        }
        return try {
            answer(reader(book, WatchOfRun(watch)))
        } finally {
            close(book)
        }
    }

    private fun close(book: F) {
        try {
            book.close()
        } catch (_: IOException) {
            // It was read already: what came of it stands.
        }
    }

    private fun answer(reading: Reading): PagesRead = when (reading.verdict) {
        Verdict.READ -> PagesRead.Pages(reading.pages, reading.modified)
        Verdict.PROTECTED -> PagesRead.Refused(Answer.IsProtected)
        Verdict.BROKEN, Verdict.TOO_LARGE -> PagesRead.Refused(Answer.CannotBeRead)
        Verdict.NOT_THIS_TIME -> PagesRead.Failed
        Verdict.NO_ROOM -> PagesRead.NoRoom(reading.needed)
    }
}

private class WatchOfRun(private val watch: PagesWatch) : ReadingWatch {
    override val isCanceled get() = watch.isCanceled

    override fun onPage(number: Int, count: Int) = watch.onPage(number, count)
}
