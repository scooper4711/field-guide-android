package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookResult
import io.github.scooper4711.fieldguide.books.Outcome
import io.github.scooper4711.fieldguide.books.RunResult
import io.github.scooper4711.fieldguide.books.Verdict

/** What the Sourcebooks screen says when a run has ended. */
sealed interface RunMessage {
    data class Processed(val count: Int) : RunMessage

    /** Books were tried, and none gave lore. Their rows say why, but nobody finds those among hundreds unasked. */
    data class WithoutLore(val count: Int) : RunMessage

    data object NothingNew : RunMessage

    /** The device couldn't write the lore. */
    data object NotSaved : RunMessage

    /** Android ended the reading: it gives an app that isn't on screen only some hours for this. */
    data object TimeUp : RunMessage

    /** The folder with the books can't be opened anymore. */
    data object FolderGone : RunMessage

    companion object {
        /** Null when there is nothing to add: the user canceled, or chose only PDFs that were read before. */
        fun of(result: RunResult): RunMessage? {
            val processed = result.books.count { it.gaveLore }
            return when {
                result.end == RunResult.End.StorageFailed -> NotSaved
                processed > 0 -> Processed(processed)
                result.end != RunResult.End.Done -> null
                result.books.isNotEmpty() -> WithoutLore(result.books.size)
                result.known.isEmpty() -> NothingNew
                else -> null
            }
        }
    }
}

/**
 * A PDF the user added by itself of which something has to be said. It can be no book of the list, so it is shown by
 * its file's name.
 */
data class AddedPdf(val file: BookFile, val state: BookState) {
    companion object {
        /** Those of a run with chosen PDFs; one that gave its lore is seen in the list. */
        fun of(result: RunResult): List<AddedPdf> =
            result.books.filterNot { it.gaveLore }.map { AddedPdf(it.file, BookState.of(it.outcome)) } +
                result.known.map {
                    AddedPdf(it.file, if (it.gaveLore) BookState.AlreadyProcessed else BookState.of(it.outcome))
                }
    }
}

private val BookResult.gaveLore get() = outcome == Outcome.Answered(Verdict.GaveLore)
