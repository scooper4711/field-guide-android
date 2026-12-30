package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import io.github.scooper4711.fieldguide.books.BookFile
import java.io.IOException

/** The folder and the PDFs the user chose, as Android's file picker gave them, through the app that has them. */
class ResolverFolders(private val resolver: ContentResolver) {
    /** Every PDF in the folder and in those below it. */
    @Throws(IOException::class)
    fun pdfs(address: String): List<BookFile> {
        val tree = provided { Uri.parse(address) }
        val folder = folderIn(root(tree))
        return FolderWalk(Tree(tree)).pdfs(folder.id, folder.name)
    }

    /** The folder's name, or null when the other app doesn't tell it. */
    fun name(address: String): String? = try {
        root(provided { Uri.parse(address) }).firstOrNull()?.name?.takeIf { it.isNotEmpty() }
    } catch (_: IOException) {
        null
    }

    /** A PDF the user picked by itself. */
    @Throws(IOException::class)
    fun file(address: String): BookFile {
        val listed = provided { resolver.query(Uri.parse(address), columns, null, null, null)?.use { listedIn(it, 1) } }
        return pickedIn(listed, address)
    }

    /** Gives back the permission to read the folder. One that is gone already is no failure. */
    fun letGo(address: String) {
        try {
            provided {
                val permission = Intent.FLAG_GRANT_READ_URI_PERMISSION
                resolver.releasePersistableUriPermission(Uri.parse(address), permission)
            }
        } catch (_: IOException) {
            // Then there is nothing to give back.
        }
    }

    /** What the other app says of the chosen folder itself. */
    private fun root(tree: Uri): List<Listed> = provided {
        val folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        resolver.query(folder, columns, null, null, null)?.use { listedIn(it, most = 1) }
    }

    private inner class Tree(private val tree: Uri) : FolderListing {
        override fun children(folder: String, most: Int): List<Listed> = provided {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder)
            resolver.query(children, columns, null, null, null)?.use { listedIn(it, most) }
        }

        override fun address(id: String): String = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString()
    }

    private companion object {
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED,
        )
    }
}

/** The PDF the user picked, in what is said of it. */
internal fun pickedIn(answer: List<Listed>, address: String): BookFile {
    val file = answer.firstOrNull() ?: throw IOException("asking for a picked PDF: it is gone")
    return BookFile(address, file.name, size = file.facts.size, modified = file.facts.modified)
}

/**
 * The chosen folder in what is said of it. One that was deleted has to be told from an empty one: Android 10's own
 * storage lists nothing for both, but says of the deleted one that it is a file.
 */
internal fun folderIn(answer: List<Listed>): Listed = answer.firstOrNull { it.kind == Listed.Kind.FOLDER }
    ?: throw IOException("listing a chosen folder: it is gone")

/** What the first `most` rows of the answer to a question for files and folders say. */
internal fun listedIn(answer: Cursor, most: Int): List<Listed> = buildList {
    while (size < most && answer.moveToNext()) add(listed(answer))
}

/** One without an ID can't be asked for, so it is neither a folder nor a PDF. It counts all the same. */
private fun listed(row: Cursor): Listed {
    val id = row.text(Document.COLUMN_DOCUMENT_ID)
    val name = row.text(Document.COLUMN_DISPLAY_NAME).orEmpty()
    val kind = if (id == null) Listed.Kind.OTHER else kindOf(name, row.text(Document.COLUMN_MIME_TYPE))
    return Listed(id.orEmpty(), name, kind, factsOf(row))
}

private fun kindOf(name: String, type: String?) = when {
    type == Document.MIME_TYPE_DIR -> Listed.Kind.FOLDER
    type == "application/pdf" || name.endsWith(".pdf", ignoreCase = true) -> Listed.Kind.PDF
    else -> Listed.Kind.OTHER
}

private fun Cursor.text(name: String): String? {
    val column = getColumnIndex(name)
    return if (column < 0) null else getString(column)
}
