package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.TextPage

/**
 * What this app asks books, and how.
 *
 * @property catalog the build number of the catalog that `subjects` come from
 * @property answer the rules; another one only in tests
 */
class Asking(
    val list: SourcebookList,
    private val subjects: LoreSubjects,
    val catalog: Int,
    val answer: (BookQuestions, List<TextPage>) -> BookAnswer = BookAnswer::of,
) {
    fun questions(book: Sourcebook) = BookQuestions.of(book, list, subjects)

    /** The digest of what `book` is asked; empty for a book nobody knows yet. */
    fun asked(book: Sourcebook?): String = book?.let { questions(it).asked }.orEmpty()

    companion object {
        /** This app's name in the readings it makes. */
        const val READER = "android"
    }
}
