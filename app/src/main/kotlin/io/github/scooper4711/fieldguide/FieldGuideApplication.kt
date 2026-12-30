package io.github.scooper4711.fieldguide

import android.app.Application
import android.util.Log
import io.github.scooper4711.fieldguide.books.LoreFolder
import io.github.scooper4711.fieldguide.books.LoreShelf
import io.github.scooper4711.fieldguide.books.SourcebookList
import io.github.scooper4711.fieldguide.browser.PageLore
import io.github.scooper4711.fieldguide.browser.ShelvedLore
import java.io.File

/** Holds what the whole app may have only one of: the folder with the lore of the user's books. */
class FieldGuideApplication : Application() {
    /** In the folder Android never backs up: what a book gave stays on the user's own devices. */
    private val lore by lazy { LoreFolder(File(noBackupFilesDir, "lore")) }

    val pageLore: PageLore = ShelvedLore(
        report = { Log.e(TAG, "A page shows without the books' lore: $it") },
        open = { LoreShelf(lore, bookList()) },
    )

    private fun bookList(): SourcebookList =
        SourcebookList.parse(assets.open(BOOK_LIST).bufferedReader().use { it.readText() })

    private companion object {
        const val TAG = "FieldGuideLore"
        const val BOOK_LIST = "books/sourcebooks.json"
    }
}
