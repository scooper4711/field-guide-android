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
        provided { resolver.query(Uri.parse(address), columns, null, null, null) }.use(::factsIn)

    override fun stream(address: String): InputStream = provided { resolver.openInputStream(Uri.parse(address)) }

    override fun open(address: String): ParcelFileDescriptor =
        provided { resolver.openFileDescriptor(Uri.parse(address), "r") }

    private companion object {
        val columns = arrayOf(Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
    }
}

/** What the answer to a question for a file's size and date says. */
internal fun factsIn(answer: Cursor): FileFacts {
    if (!answer.moveToFirst()) throw IOException("asking for a picked file: it is gone")
    fun number(column: Int) = if (answer.isNull(column)) 0 else answer.getLong(column)
    return FileFacts(size = number(0), modified = number(1))
}

/**
 * What the app that has the file gives. When it gives nothing, or the permission to ask it is gone, that is an
 * [IOException] like any other reason why a file can't be opened.
 */
internal fun <T : Any> provided(ask: () -> T?): T = try {
    ask()
} catch (error: SecurityException) {
    throw IOException("opening a picked file: not allowed anymore", error)
} ?: throw IOException("opening a picked file: nothing came")
