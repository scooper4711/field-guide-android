package io.github.scooper4711.fieldguide.books

/** A PDF to read, and the book it is by its name, if that says so. */
internal class PlannedBook(val file: BookFile, val book: Sourcebook?, val asked: String)

/** Decides which of the user's PDFs to read, and in which order, by what is remembered of them. */
internal class BookPlan(private val asking: Asking, lore: LoreFolder) {
    private val notes = lore.notes()
    private val held = lore.readings().keys

    /**
     * Of a folder, the largest PDF of each book whose name says that it is one, unless it was answered already. One
     * that failed once comes last, so that the others get their turn first; one that failed twice waits for the user.
     */
    fun inFolder(files: List<BookFile>): List<PlannedBook> = ofEachBook(files)
        .filter { answer(it) == null && triesOf(it) < Tries.MOST }.sortedBy(::triesOf)

    /** The PDFs the user chose one by one: all that aren't answered, however often they failed. */
    fun chosen(files: List<BookFile>): List<PlannedBook> = files.map(::planned).filter { answer(it) == null }

    /** The others of those, with their answers. */
    fun known(files: List<BookFile>): List<BookResult> =
        files.mapNotNull { file -> answer(planned(file))?.let { BookResult(file, Outcome.Answered(it)) } }

    /** How each book of the list stands, in the list's order, going by a folder's `files`. */
    fun standings(files: List<BookFile>): List<BookStanding> {
        val planned = ofEachBook(files).associateBy { it.book }
        return asking.list.books.map { book -> BookStanding(book, planned[book]?.file, standing(book, planned[book])) }
    }

    private fun standing(book: Sourcebook, planned: PlannedBook?): Standing {
        if (ReadingName.bookKey(book.title) in held) return Standing.Answered(Verdict.GaveLore)
        if (planned == null) return Standing.Unread
        val answer = answer(planned)
        if (answer != null) return Standing.Answered(answer)
        return when (triesOf(planned)) {
            0 -> Standing.Unread
            in 1..<Tries.MOST -> Standing.Failed
            else -> Standing.Parked
        }
    }

    /** The largest PDF of each book that a name among `files` says it is. */
    private fun ofEachBook(files: List<BookFile>): List<PlannedBook> =
        files.map(::planned).filter { it.book != null }.groupBy { it.book?.title }
            .map { (_, same) -> same.maxBy { it.file.size } }

    private fun planned(file: BookFile): PlannedBook {
        val book = asking.list.named(file.name, file.folder)
        return PlannedBook(file, book, asking.asked(book))
    }

    /** What the PDF answered to these questions by these rules, or null when it has to be asked. */
    private fun answer(planned: PlannedBook): Verdict? {
        val looked = notes.looked[planned.file.address] ?: return null
        val isSame = looked.isOf(planned.file) && looked.asked == planned.asked &&
            looked.readerVersion == BookAnswer.RULES_VERSION
        val counts = planned.book != null && isSame &&
            (looked.verdict != Verdict.GaveLore || ReadingName.bookKey(planned.book.title) in held)
        return looked.verdict.takeIf { counts }
    }

    private fun triesOf(planned: PlannedBook): Int =
        notes.tries[planned.file.address]?.takeIf { it.isOf(planned.file, planned.asked) }?.count ?: 0
}
