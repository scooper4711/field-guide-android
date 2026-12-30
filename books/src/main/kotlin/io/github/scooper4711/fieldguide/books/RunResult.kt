package io.github.scooper4711.fieldguide.books

/** What the user sees of a [BookRun] while it lasts. */
interface RunWatch {
    /** The book `title`, or a PDF by its name while nobody knows which book it is, is number `number` of `count`. */
    fun onBook(title: String, number: Int, count: Int)

    fun onPage(number: Int, count: Int)
}

/**
 * What came of a [BookRun]: of each book it took up, in that order, and why it ended.
 *
 * @property known the PDFs the user chose that had answered before, with that answer: they weren't read again
 */
data class RunResult(val books: List<BookResult>, val end: End, val known: List<BookResult> = emptyList()) {
    enum class End {
        Done,
        Canceled,

        /** Something else in the app wanted the thread. */
        Interrupted,

        /** The device couldn't write what a book gave. */
        StorageFailed,
    }
}

data class BookResult(val file: BookFile, val outcome: Outcome)

/** What came of one book in this run. */
sealed interface Outcome {
    /** Its answer, which is remembered. */
    data class Answered(val verdict: Verdict) : Outcome

    /** It couldn't be read this time. After two times only the user's word starts it again. */
    data object Failed : Outcome

    data object Unreachable : Outcome

    /** The file changed while it was read. */
    data object Changed : Outcome

    /** @property needed how many bytes have to be free */
    data class NoRoom(val needed: Long) : Outcome

    /** Neither its name nor its last pages say that it is a book of the list. */
    data object UnknownBook : Outcome
}
