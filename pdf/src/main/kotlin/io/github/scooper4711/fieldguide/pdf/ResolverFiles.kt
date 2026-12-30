package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import java.io.IOException
import java.io.InputStream

/** The picked files as Android opens them, through the app that has them. */
class ResolverFiles(private val resolver: ContentResolver) : PickedFiles<ParcelFileDescriptor> {
    override fun facts(address: String): FileFacts =
        provided { resolver.query(Uri.parse(address), columns, null, null, null)?.use(::factsIn) }

    override fun stream(address: String): InputStream = provided { resolver.openInputStream(Uri.parse(address)) }

    override fun open(address: String): ParcelFileDescriptor =
        provided { resolver.openFileDescriptor(Uri.parse(address), "r") }

    private companion object {
        val columns = arrayOf(Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
    }
}

/** What the answer to a question for a file's size and date says, in whatever order the other app gave them. */
internal fun factsIn(answer: Cursor): FileFacts {
    if (!answer.moveToFirst()) throw IOException("asking for a picked file: it is gone")
    return factsOf(answer)
}

/** The facts in an answer's present row. A file in a listing and the same one asked for alone must give the same. */
internal fun factsOf(row: Cursor): FileFacts {
    fun number(name: String): Long {
        val column = row.getColumnIndex(name)
        return if (column < 0 || row.isNull(column)) 0 else row.getLong(column)
    }
    return FileFacts(size = number(Document.COLUMN_SIZE), modified = number(Document.COLUMN_LAST_MODIFIED))
}

/**
 * What the app that has the file gives. When it gives nothing or fails, that is an [IOException], like any other
 * reason why a file can't be opened. Only questions to that app and the reading of its answers belong in `ask`.
 */
// Android hands on what the other app threw: IllegalArgumentException for a file that is gone (Android 10's own
// storage), SecurityException without the permission, and others. None of them may end this app.
@Suppress("TooGenericExceptionCaught")
internal fun <T : Any> provided(ask: () -> T?): T = try {
    ask()
} catch (error: RuntimeException) {
    throw IOException("opening a picked file: the app that has it failed", error)
} ?: throw IOException("opening a picked file: nothing came")
