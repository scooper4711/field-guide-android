package io.github.scooper4711.fieldguide.lore

/**
 * Reading a book's lore was stopped by interrupting its thread. Whoever did that knows why; a rule doesn't, so this
 * says nothing about the book. It isn't a `CancellationException`, which a coroutine would swallow.
 */
class ReadingStopped : Exception("reading lore: stopped") {
    companion object {
        /**
         * A rule that a PDF can be made to keep busy for long calls this each time around. `WorstBooksTest` shows
         * which rules those are. It takes the interruption off the thread, so that the next book isn't
         * stopped as well.
         */
        fun look() {
            if (Thread.interrupted()) throw ReadingStopped()
        }
    }
}
