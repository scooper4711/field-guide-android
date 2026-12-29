package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.TextPage
import java.time.Instant

/** A book after the rules: which one it is, what it was asked and what it answered. Without questions, no known one. */
internal class RuledBook private constructor(
    private val title: String, val questions: BookQuestions?, val answer: BookAnswer,
) {
    fun reading(digest: String, modified: Instant?, catalog: Int) = Reading(
        BookLore(
            title = title,
            sourceDigest = digest,
            edition = modified?.let(Edition::of) ?: Edition.undated,
            readerVersion = BookAnswer.RULES_VERSION,
            importedAt = Instant.now(),
            deities = answer.deities,
            creatures = answer.creatures,
            details = answer.details,
        ),
        Asking.READER,
        checkNotNull(questions) { "A book nobody knows gives no lore" }.asked,
        catalog,
    )

    companion object {
        fun of(planned: PlannedBook, asking: Asking, pages: List<TextPage>): RuledBook {
            val book = planned.book ?: noticed(pages, asking.list)
                ?: return RuledBook("", null, BookAnswer(Verdict.HasNone))
            val questions = asking.questions(book)
            return RuledBook(book.title, questions, asking.answer(questions, pages))
        }

        /** Nobody has checked the PDF: pages that a rule fails on don't say which book it is. */
        @Suppress("TooGenericExceptionCaught")
        private fun noticed(pages: List<TextPage>, list: SourcebookList): Sourcebook? = try {
            BookNotice.book(pages, list)
        } catch (_: RuntimeException) {
            null
        } catch (_: StackOverflowError) {
            null
        }
    }
}
