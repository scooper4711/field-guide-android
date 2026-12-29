package io.github.scooper4711.fieldguide.books

import io.github.scooper4711.fieldguide.lore.ReadingStopped

/** Ends a run in the middle of a book. */
internal class RunEnded(val end: RunResult.End) : Exception("reading books: $end")

/**
 * The one place that stops a run. Whoever does so writes down why, and only then interrupts the thread, and only while
 * the rules run: at any other time an interruption could break the writing of a file. So a thread that is interrupted
 * without a reason here was wanted by someone else.
 */
internal class RunStop {
    /** Whose rules run right now, and on which thread. */
    private class Work(val turn: Any, val thread: Thread)

    private var work: Work? = null
    private var isTimeUp = false

    @get:Synchronized
    var isCanceled = false
        private set

    /** Whether someone else interrupted the run's thread. Only that thread asks. */
    var isInterrupted = false
        private set

    @Synchronized
    fun cancel() {
        isCanceled = true
        work?.thread?.interrupt()
    }

    /** The time for the rules of `turn` is up. Said too late, it means nothing to the next book. */
    @Synchronized
    fun timeIsUp(turn: Any) {
        val current = work?.takeIf { it.turn === turn } ?: return
        isTimeUp = true
        current.thread.interrupt()
    }

    /** What the `rules` answer in `turn`, or null when the time is up. An answer that is there is given in any case. */
    @Throws(RunEnded::class)
    fun <T : Any> during(turn: Any, rules: () -> T): T? {
        enter(turn)
        val answer = try {
            rules()
        } catch (_: ReadingStopped) {
            null
        } finally {
            leave()
        }
        if (answer != null) return answer
        endIfStopped()
        if (isTimeUp) return null
        isInterrupted = true
        throw RunEnded(RunResult.End.Interrupted)
    }

    /** Takes someone else's interruption off the thread and remembers it, so that files can be written. */
    fun takeInterruption() {
        if (Thread.interrupted()) isInterrupted = true
    }

    @Throws(RunEnded::class)
    fun endIfStopped() {
        takeInterruption()
        if (isCanceled) throw RunEnded(RunResult.End.Canceled)
        if (isInterrupted) throw RunEnded(RunResult.End.Interrupted)
    }

    @Synchronized
    private fun enter(turn: Any) {
        // Under the lock, so that a cancel comes either before this look or when there is a thread to interrupt.
        endIfStopped()
        isTimeUp = false
        work = Work(turn, Thread.currentThread())
    }

    @Synchronized
    private fun leave() {
        work = null
        if (Thread.interrupted() && !isCanceled && !isTimeUp) isInterrupted = true
    }
}
