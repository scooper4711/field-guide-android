package io.github.scooper4711.fieldguide.books

/**
 * Reads the user's books one after another, for one run. Everything happens on the thread that calls [readFolder] or
 * [readChosen], which should be its caller's alone: whoever interrupts it ends the run. What is done stays done, and
 * README.md says what is remembered of each way a book's turn can end.
 */
class BookRun(
    private val lore: LoreFolder,
    private val asking: Asking,
    private val pages: BookPages,
    private val limit: TimeLimit,
) {
    private val stop = RunStop()

    /** Ends the run soon, from any thread. The book being read starts over in the next run. */
    fun cancel() = stop.cancel()

    /** Reads what is new among a folder's PDFs. */
    fun readFolder(files: List<BookFile>, watch: RunWatch): RunResult =
        read(BookPlan(asking, lore).inFolder(files), watch)

    /** Reads the PDFs the user chose, also those that failed before. */
    fun readChosen(files: List<BookFile>, watch: RunWatch): RunResult {
        val plan = BookPlan(asking, lore)
        return read(plan.chosen(files), watch).copy(known = plan.known(files))
    }

    private fun read(books: List<PlannedBook>, watch: RunWatch): RunResult {
        val results = mutableListOf<BookResult>()
        val end = try {
            for ((index, planned) in books.withIndex()) {
                stop.endIfStopped()
                watch.onBook(planned.book?.title ?: planned.file.name, index + 1, books.size)
                results += BookResult(planned.file, turn(planned, watch).take())
            }
            if (stop.isInterrupted) RunResult.End.Interrupted else RunResult.End.Done
        } catch (ended: RunEnded) {
            ended.end
        } finally {
            // Whoever wanted the thread must still find it interrupted.
            if (stop.isInterrupted) Thread.currentThread().interrupt()
        }
        return RunResult(results, end)
    }

    private fun turn(planned: PlannedBook, watch: RunWatch) =
        BookTurn(planned, TurnTools(LoreNotebook(lore, stop), asking, pages, limit, stop), watch)
}
