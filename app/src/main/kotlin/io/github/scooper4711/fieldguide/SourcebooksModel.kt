package io.github.scooper4711.fieldguide

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.browser.SourcebooksState
import io.github.scooper4711.fieldguide.browser.Sourcebooks
import io.github.scooper4711.fieldguide.pdf.ResolverFolders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException

/** What the user does on the Sourcebooks screen, off the main thread: nearly all of it reads or writes files. */
class SourcebooksModel(
    private val books: Sourcebooks, private val resolver: ContentResolver, private val scope: CoroutineScope,
) {
    val state: StateFlow<SourcebooksState> = books.state

    fun refresh() = later(books::refresh)

    fun chooseFolder(folder: Uri) = later {
        try {
            // Or the permission would end with the next restart of the device.
            resolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // The app that has the folder doesn't offer that. It is read now, and has to be chosen again later.
        }
        books.chooseFolder(folder.toString())
    }

    fun stopReadingFolder() = later(books::stopReadingFolder)

    fun checkAgain() = later(books::checkAgain)

    fun add(files: List<Uri>) = later { books.add(files.map(::picked)) }

    fun tryAgain(file: BookFile) = later { books.add(listOf(file)) }

    fun removeLore() = later(books::removeLore)

    fun cancel() = books.cancel()

    /** One that is gone already is asked for all the same, so that the screen says so. */
    private fun picked(address: Uri): BookFile = try {
        ResolverFolders(resolver).file(address.toString())
    } catch (_: IOException) {
        BookFile(address.toString(), address.lastPathSegment.orEmpty(), size = 0, modified = 0)
    }

    private fun later(action: () -> Unit) {
        scope.launch(Dispatchers.IO) { action() }
    }
}
