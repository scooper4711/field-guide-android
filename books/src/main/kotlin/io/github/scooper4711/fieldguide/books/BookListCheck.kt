package io.github.scooper4711.fieldguide.books

import java.io.File
import java.io.IOException
import kotlin.system.exitProcess

/**
 * Whether the app can use the list of books that a build ships. With one it can't read, or with other words in it than
 * the app knows, no page would ever show a book's lore, and nothing would say why: a build checks first.
 */
object BookListCheck {
    /** What stops a build from shipping the list at `path`, in lines for whoever runs the build; none when it can. */
    fun report(path: String): List<String> = try {
        problems(SourcebookList.parse(File(path).readText()))
    } catch (failure: IOException) {
        listOf("Reading the list of books at $path failed: ${failure.message}")
    } catch (failure: IllegalArgumentException) {
        listOf("The list of books at $path isn't one the app can read: ${failure.message}")
    }

    private fun problems(list: SourcebookList): List<String> {
        val supplied = list.books.filterNot { list.isSample(it.title) }.flatMap { it.supplies }.toSet()
        val titles = list.books.groupingBy { it.title }.eachCount()
        // The app tells books apart by their titles, on the screen and in what it keeps.
        return (Sourcebook.Supply.entries - supplied).map { "No book on the list supplies $it" } +
            titles.filterValues { it > 1 }.keys.map { "More than one book on the list is called $it" }
    }
}

/** Checks the list at the path given and fails with what it found: `./gradlew :books:checkBookList` runs it. */
fun main(arguments: Array<String>) {
    val path = requireNotNull(arguments.firstOrNull()) { "Checking a list of books needs its path" }
    val report = BookListCheck.report(path)
    if (report.isEmpty()) return
    report.forEach(System.err::println)
    exitProcess(1)
}
