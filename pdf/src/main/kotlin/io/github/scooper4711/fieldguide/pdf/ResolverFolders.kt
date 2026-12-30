package io.github.scooper4711.fieldguide.pdf

import android.content.ContentResolver
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import io.github.scooper4711.fieldguide.books.BookFile
import java.io.IOException

/** The folder the user chose, as Android's file picker gave it, through the app that has it. */
class ResolverFolders(private val resolver: ContentResolver) {
    /** Every PDF in the folder and in those below it. */
    @Throws(IOException::class)
    fun pdfs(address: String): List<BookFile> {
        val (tree, root) = provided { Uri.parse(address).let { it to DocumentsContract.getTreeDocumentId(it)!! } }
        return FolderWalk(Tree(tree)).pdfs(root, name(address).orEmpty())
    }

    /** The folder's name, or null when the other app doesn't tell it. */
    fun name(address: String): String? = try {
        provided {
            val tree = Uri.parse(address)
            val folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            resolver.query(folder, columns, null, null, null)?.use(::listedIn)
        }.firstOrNull()?.name
    } catch (_: IOException) {
        null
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

    private inner class Tree(private val tree: Uri) : FolderListing {
        override fun children(folder: String): List<Listed> = provided {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder)
            resolver.query(children, columns, null, null, null)?.use(::listedIn)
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

/** What the answer to a question for files and folders says. One without an ID can't be asked for, and is left out. */
internal fun listedIn(answer: Cursor): List<Listed> = buildList {
    while (answer.moveToNext()) {
        val id = answer.text(Document.COLUMN_DOCUMENT_ID) ?: continue
        val name = answer.text(Document.COLUMN_DISPLAY_NAME).orEmpty()
        add(Listed(id, name, kindOf(name, answer.text(Document.COLUMN_MIME_TYPE)), factsOf(answer)))
    }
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
