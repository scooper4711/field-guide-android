package io.github.scooper4711.fieldguide.pdf

import java.io.IOException
import java.io.OutputStream
import kotlin.concurrent.thread

/** What the app asks of a reader. Each file throws an [IOException] when it isn't there or isn't one. */
internal interface ReaderOrder {
    val limitMillis: Long
    fun openPages(): OutputStream
    fun openBook(): PlacedFile
    fun openScratch(): PlacedFile
}

/** The reader's side of reading one book: `die` ends its process. */
internal class BookTask(private val order: ReaderOrder, private val die: () -> Unit) {
    /** Reads the book in a thread of its own, and dies at the time limit, whatever the library is doing then. */
    fun start() {
        thread(name = "limit", isDaemon = true) {
            Thread.sleep(order.limitMillis)
            die()
        }
        thread(name = "book") { read() }
    }

    /** Sends the book's pages and the verdict. */
    fun read() {
        try {
            order.openPages().use { pipe ->
                val pages = PageWriter(pipe)
                val reader = BookReader(order.openBook(), order.openScratch())
                val verdict = reader.read(pages)
                pages.end(verdict, reader.modified)
            }
        } catch (_: IOException) {
            // The app doesn't listen anymore, or gave a file that is none: a stream without a verdict says so.
        }
    }
}
