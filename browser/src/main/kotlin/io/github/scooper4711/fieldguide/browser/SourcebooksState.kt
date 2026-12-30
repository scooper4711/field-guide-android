package io.github.scooper4711.fieldguide.browser

/**
 * What the Sourcebooks screen shows.
 *
 * @property rows every book of the list; empty until it was read
 * @property folder the folder with the user's books, or null without one
 * @property progress how far the reading is; null when nothing is read
 * @property added the PDFs added in the last run of which something has to be said
 * @property message what the last run came to
 * @property isListBroken whether the list of books can't be used, so that no page shows a book's lore
 */
data class SourcebooksState(
    val rows: List<SourcebookRow> = emptyList(),
    val folder: ChosenFolder? = null,
    val progress: RunProgress? = null,
    val added: List<AddedPdf> = emptyList(),
    val message: RunMessage? = null,
    val isListBroken: Boolean = false,
)

/**
 * The folder with the user's books.
 *
 * @property name null when Android doesn't tell it anymore
 * @property isThere false when it is gone, or the permission to open it
 */
data class ChosenFolder(val name: String?, val isThere: Boolean)

/**
 * How far a run is. While it looks for books, it has no title yet.
 *
 * @property title the book's, or the PDF's name while nobody knows which book it is
 * @property number of this book among the `count` to read
 */
data class RunProgress(
    val title: String = "", val number: Int = 0, val count: Int = 0, val page: Int = 0, val pages: Int = 0,
)
