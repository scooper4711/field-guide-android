package io.github.scooper4711.fieldguide.browser

import kotlin.concurrent.thread

/**
 * Reads the books on a thread that is the reading's alone, since stopping a run interrupts it.
 *
 * `keepAlive` asks Android to let the app live while it isn't on screen, and says whether it will. A no takes nothing
 * back: the books are read as long as the app lives. If Android ends it in the middle of a book, that counts as a try
 * that failed. It hardly happens, since the user asks for a book on a screen, where Android says yes.
 */
class ReadingThread(private val keepAlive: () -> Boolean, private val work: () -> Unit) {
    /** Starts to read, unless another thread is at it: `work` returns at once then. Returns what `keepAlive` said. */
    fun start(): Boolean {
        thread(name = "books") { work() }
        return keepAlive()
    }
}
