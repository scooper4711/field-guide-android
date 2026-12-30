package io.github.scooper4711.fieldguide.sync

import io.github.scooper4711.fieldguide.books.ReadingName
import io.github.scooper4711.tabletopkit.drive.DriveFile

/**
 * The readings in the user's Drive, chosen by their names alone. A file that was refused doesn't count as there.
 * Nothing here knows what is in a file.
 */
internal class ReadingsThere(files: List<DriveFile>, private val refused: MutableSet<String>) {
    private val ofBooks: Map<String, List<Found>> = files
        .mapNotNull { file -> ReadingName.parse(file.name)?.let { Found(it, file) } }
        .groupBy { it.name.book }
        .mapValues { it.value.sortedWith(BEST_FIRST) }

    /** The books' keys, in an order that is the same on every device. */
    val books: List<String> = ofBooks.keys.sorted()

    /** Whether a later version of the app has put lore here that this one can't know by its name. */
    val hasLaterFormat: Boolean = files.any { file ->
        LATER.find(file.name)?.let { (it.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE) > ReadingName.FORMAT } == true
    }

    /** The best reading of a book, and of two files with one name the one that every device takes. */
    fun best(book: String): Found? = ofBooks[book].orEmpty().firstOrNull { it.file.id !in refused }

    fun refuse(found: Found) {
        refused += found.file.id
    }

    data class Found(val name: ReadingName, val file: DriveFile)

    private companion object {
        val BEST_FIRST = compareByDescending<Found> { it.name }.thenBy { it.file.id }
        val LATER = Regex("^${ReadingName.FAMILY}([1-9][0-9]*)-")
    }
}
