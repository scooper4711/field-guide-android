package io.github.scooper4711.fieldguide.browser

import io.github.scooper4711.fieldguide.books.BookFile
import io.github.scooper4711.fieldguide.books.BookRun

/** What the user asked to have read. */
internal sealed interface Order {
    /** What is new in the user's folder. */
    data object Folder : Order

    data class Chosen(val files: List<BookFile>) : Order
}

/** What the user asked for and wasn't done yet, and the run that is under way. Any thread may ask. */
internal class OrderQueue(private val newRun: () -> BookRun) {
    private val waiting = ArrayDeque<Order>()
    private var current: BookRun? = null
    private var isWorking = false

    /** Whether nothing waits and nothing is being done. */
    @get:Synchronized
    val isIdle get() = !isWorking && waiting.isEmpty()

    @Synchronized
    fun add(order: Order) {
        waiting += order
    }

    @Synchronized
    fun forget() = waiting.clear()

    @Synchronized
    fun cancel() {
        waiting.clear()
        current?.cancel()
    }

    /**
     * Carries out one order after another until none waits. False when another thread is at it already: that one then
     * does what was added.
     */
    fun work(carryOut: (Order, BookRun) -> Unit): Boolean {
        if (!begin()) return false
        var isDone = false
        try {
            while (!isDone) {
                val next = next()
                if (next == null) isDone = true else carryOut(next.first, next.second)
            }
        } finally {
            // After the last order another worker may have begun already.
            if (!isDone) end()
        }
        return true
    }

    @Synchronized
    private fun begin(): Boolean {
        if (isWorking) return false
        isWorking = true
        return true
    }

    /** The run is made under the lock, so that a cancel finds either the order waiting or its run. */
    @Synchronized
    private fun next(): Pair<Order, BookRun>? {
        val order = waiting.removeFirstOrNull()
        if (order == null) {
            // Under the same lock as the look: an order that is added from now on needs a new worker.
            end()
            return null
        }
        val run = newRun()
        current = run
        return order to run
    }

    @Synchronized
    private fun end() {
        current = null
        isWorking = false
    }
}
