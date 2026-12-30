package io.github.scooper4711.fieldguide.pdf

import io.github.scooper4711.fieldguide.books.BookFile
import java.io.IOException

/** What is in a folder that the user chose, by the names the app that has it gives: its documents' IDs. */
internal interface FolderListing {
    /** What is in it, but never more than `most`: an answer without an end would take all of the app's memory. */
    @Throws(IOException::class)
    fun children(folder: String, most: Int): List<Listed>

    /** Where a file is found again. */
    fun address(id: String): String
}

/** A file or a folder in another one. */
internal data class Listed(val id: String, val name: String, val kind: Kind, val facts: FileFacts) {
    enum class Kind { FOLDER, PDF, OTHER }
}

/** How much a chosen folder may hold: far more than anyone's books, and an end when the other app has none. */
internal data class WalkLimits(val depth: Int = 20, val folders: Int = 2_000, val entries: Int = 50_000)

/** Finds the PDFs in a folder and in those below it. */
internal class FolderWalk(private val listing: FolderListing, private val limits: WalkLimits = WalkLimits()) {
    private class Folder(val id: String, val name: String, val depth: Int)

    /**
     * The PDFs from the folder `id` down. One below it that can't be listed is left out, as on the Mac; when the
     * folder itself can't be, or there is too much in it, that is an [IOException].
     */
    fun pdfs(id: String, name: String): List<BookFile> {
        val seen = mutableSetOf(id)
        val waiting = ArrayDeque(listOf(Folder(id, name, depth = 0)))
        val found = mutableListOf<BookFile>()
        var entries = 0
        while (waiting.isNotEmpty()) {
            val folder = waiting.removeFirst()
            val children = children(folder)
            entries += children.size
            val (folders, others) = children.partition { it.kind == Listed.Kind.FOLDER }
            found += others.filter { it.kind == Listed.Kind.PDF }.map { it.inFolder(folder.name) }
            // A folder seen before isn't looked at again: another app's folders could go round in a circle.
            waiting += folders.filter { seen.add(it.id) }.map { Folder(it.id, it.name, folder.depth + 1) }
            if (entries > limits.entries || seen.size > limits.folders) throw tooMuch()
        }
        return found
    }

    private fun children(folder: Folder): List<Listed> {
        if (folder.depth > limits.depth) throw tooMuch()
        return try {
            // One more than may be there, so that a list cut short ends the walk.
            listing.children(folder.id, limits.entries + 1)
        } catch (error: IOException) {
            if (folder.depth == 0) throw error
            emptyList()
        }
    }

    private fun Listed.inFolder(folder: String) =
        BookFile(listing.address(id), name, folder, facts.size, facts.modified)

    private fun tooMuch() = IOException("listing a chosen folder: more in it than $limits")
}
