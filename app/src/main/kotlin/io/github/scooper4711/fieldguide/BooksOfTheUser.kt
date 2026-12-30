package io.github.scooper4711.fieldguide

import android.app.Application
import android.os.PowerManager
import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.books.TimeLimit
import io.github.scooper4711.fieldguide.browser.BookFolders
import io.github.scooper4711.fieldguide.browser.BookKnowledge
import io.github.scooper4711.fieldguide.browser.BookSubjects
import io.github.scooper4711.fieldguide.browser.BookTools
import io.github.scooper4711.fieldguide.browser.ReadingThread
import io.github.scooper4711.fieldguide.browser.Sourcebooks
import io.github.scooper4711.fieldguide.browser.Wakefulness
import io.github.scooper4711.fieldguide.catalog.Catalog
import io.github.scooper4711.fieldguide.pdf.BookOpener
import io.github.scooper4711.fieldguide.pdf.PickedBooks
import io.github.scooper4711.fieldguide.pdf.ResolverFiles
import io.github.scooper4711.fieldguide.pdf.ResolverFolders

private const val MINUTE = 60_000L

/** How long a book's pages may take, and then finding the lore in them. Far more than a slow phone should need. */
private const val PAGES_MILLIS = 20 * MINUTE
private const val RULES_MILLIS = 10 * MINUTE

/** How long the processor is kept going without a new book: more than one may take in all. */
private const val AWAKE_MILLIS = 35 * MINUTE

/** The list of books this build ships. */
fun Application.bookList(): SourcebookList = SourcebookList.parse(assetText("books/sourcebooks.json"))

/** Joins what reads the user's books to Android. */
fun Application.sourcebooks(lore: LoreFolder): Sourcebooks {
    val opener = BookOpener(this, PAGES_MILLIS)
    val awake = wakefulness()
    lateinit var books: Sourcebooks
    val reading = ReadingThread({ ReadingService.start(this) }) { awake.during { books.work() } }
    books = Sourcebooks(
        BookTools(
            lore, ChosenFolders(ResolverFolders(contentResolver)),
            PickedBooks(ResolverFiles(contentResolver)) { book, watch ->
                awake.renew()
                opener.read(book, watch)
            },
            TimeLimit.of(RULES_MILLIS), ::bookKnowledge,
            // Nothing is synced yet.
            turnSyncOff = {},
            startWork = { reading.start() },
        ),
    )
    return books
}

private fun Application.wakefulness(): Wakefulness {
    val power = getSystemService(PowerManager::class.java)
    val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FieldGuide:books")
    lock.setReferenceCounted(false)
    return Wakefulness({ lock.acquire(AWAKE_MILLIS) }, lock::release)
}

private fun Application.bookKnowledge(): BookKnowledge {
    val subjects = Catalog(CatalogInstaller(this).install()).use(BookSubjects::of)
    return BookKnowledge(bookList(), subjects, assetText("catalog.number").trim().toInt())
}

private fun Application.assetText(name: String) = assets.open(name).bufferedReader().use { it.readText() }

private class ChosenFolders(private val folders: ResolverFolders) : BookFolders {
    override fun name(address: String): String? = folders.name(address)
    override fun pdfs(address: String): List<BookFile> = folders.pdfs(address)
    override fun letGo(address: String) = folders.letGo(address)
}
