package io.github.scooper4711.fieldguide.books

/** A PDF to read, and the book it is by its name, if that says so. */
internal class PlannedBook(val file: BookFile, val book: Sourcebook?, val asked: String)

/** Decides which of the user's PDFs to read, and in which order. */
internal class BookPlan(private val asking: Asking, lore: LoreFolder) {
    private val notes = lore.notes()
    private val held = lore.readings().keys

    /**
     * Of a folder, the largest PDF of each book whose name says that it is one, unless it was answered already. One
     * that failed once comes last, so that the others get their turn first; one that failed twice waits for the user.
     */
    fun inFolder(files: List<BookFile>): List<PlannedBook> =
        files.map(::planned).filter { it.book != null }.groupBy { it.book?.title }
            .map { (_, same) -> same.maxBy { it.file.size } }
            .filterNot(::isAnswered).filter { triesOf(it) < Tries.MOST }.sortedBy(::triesOf)

    /** The PDFs the user chose one by one: all that aren't answered, however often they failed. */
    fun chosen(files: List<BookFile>): List<PlannedBook> = files.map(::planned).filterNot(::isAnswered)

    private fun planned(file: BookFile): PlannedBook {
        val book = asking.list.named(file.name, file.folder)
        return PlannedBook(file, book, asking.asked(book))
    }

    private fun isAnswered(planned: PlannedBook): Boolean {
        val looked = notes.looked[planned.file.address] ?: return false
        val isSame = looked.isOf(planned.file) && looked.asked == planned.asked &&
            looked.readerVersion == BookAnswer.RULES_VERSION
        return planned.book != null && isSame &&
            (looked.verdict != Verdict.GaveLore || ReadingName.bookKey(planned.book.title) in held)
    }

    private fun triesOf(planned: PlannedBook): Int =
        notes.tries[planned.file.address]?.takeIf { it.isOf(planned.file, planned.asked) }?.count ?: 0
}
