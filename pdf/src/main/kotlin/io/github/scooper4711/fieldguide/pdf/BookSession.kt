package io.github.scooper4711.fieldguide.pdf

import java.io.Closeable
import java.io.IOException

/** What the app wants to know and decide while a book is being read. */
interface ReadingWatch {
    /** Page `number` of `count` has been read. */
    fun onPage(number: Int, count: Int)

    /** Asked a few times a second: true stops the reading. */
    val isCanceled: Boolean
}

/** A reader in a process of its own, and the pipe its pages come through. Closing it ends both. */
internal interface RemoteReader : BytePipe, Closeable {
    /** Starts the process and gives it its order. */
    fun start()
}

/**
 * The app's side of reading one book: whether there is room, how long to wait, and what each way of failing means. A
 * book may take `limitMillis`; then the reader stops itself, and the app stops waiting for it shortly after.
 */
internal class BookSession<F : Closeable>(private val scratch: ScratchFiles<F>, private val limitMillis: Long) {
    /** Reads a book of `bookBytes` with the reader that `reader` makes for a scratch file. */
    fun read(bookBytes: Long, watch: ReadingWatch, reader: (F) -> RemoteReader): Reading =
        try {
            val room = roomToRead(bookBytes)
            if (scratch.hasRoom(room)) {
                scratch.make(room).use { file -> reader(file).use { pages(it, watch) } }
            } else {
                Reading(Verdict.NO_ROOM, needed = room)
            }
        } catch (_: IOException) {
            Reading(Verdict.NOT_THIS_TIME)
        }

    private fun pages(reader: RemoteReader, watch: ReadingWatch): Reading {
        reader.start()
        val patience = Patience(limitMillis + GRACE_MILLIS) { watch.isCanceled }
        return PageReader(PatientStream(reader, patience)).reading(watch::onPage)
    }

    private companion object {
        /** How much longer the app waits than the reader may take. */
        const val GRACE_MILLIS = 5_000L
    }
}
