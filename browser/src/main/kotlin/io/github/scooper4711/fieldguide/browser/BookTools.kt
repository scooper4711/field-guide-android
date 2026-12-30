package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.Asking
import io.github.scooper4711.fieldguide.books.BookAnswer
import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookPages
import io.github.scooper4711.fieldguide.books.BookQuestions
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.LoreStorageError
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.books.TimeLimit
import io.github.scooper4711.fieldguide.lore.TextPage
import java.io.IOException

/** The folder the user chose for their books, as Android's file picker gave it. */
interface BookFolders {
    /** The folder's name, or null when Android doesn't tell it. */
    fun name(address: String): String?

    /** Every PDF in the folder and in those below it. */
    @Throws(IOException::class)
    fun pdfs(address: String): List<BookFile>

    /** Gives back Android's permission to read it. */
    fun letGo(address: String)
}

/**
 * What the books are asked.
 *
 * @param catalog the build number of the catalog the subjects come from
 * @param answer the rules; another one only in tests
 */
class BookKnowledge(
    list: SourcebookList, subjects: BookSubjects, catalog: Int,
    answer: (BookQuestions, List<TextPage>) -> BookAnswer = BookAnswer::of,
) {
    internal val asking = Asking(list, subjects.lore, catalog, answer)
    internal val rows = SourcebookRows(list, subjects)
}

/**
 * What [Sourcebooks] is given.
 *
 * @property knowledge reads the list of books and the catalog, once, when first needed. An [IOException], an
 *   [IllegalArgumentException] or a `CatalogException` of it means that no book can be asked
 * @property turnSyncOff stops the exchange of lore with the user's other devices, and returns when nothing comes in
 *   anymore. A [LoreStorageError] of it means that it may still be on
 * @property startWork makes Android let the app read on while it isn't on screen, and calls [Sourcebooks.work]
 */
class BookTools(
    val lore: LoreFolder,
    val folders: BookFolders,
    val pages: BookPages,
    val limit: TimeLimit,
    val knowledge: () -> BookKnowledge,
    val turnSyncOff: () -> Unit,
    val startWork: () -> Unit,
)
