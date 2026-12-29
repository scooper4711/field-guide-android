package io.github.scooper4711.fieldguide.books

import java.io.Closeable
import java.util.Timer
import kotlin.concurrent.schedule

/** How long the rules may take for one book. */
fun interface TimeLimit {
    /** Calls `isUp` from another thread when the time is up, unless it is closed before. */
    fun start(isUp: () -> Unit): Closeable

    companion object {
        fun of(millis: Long) = TimeLimit { isUp ->
            val timer = Timer("rules' time limit", true)
            timer.schedule(millis) { isUp() }
            Closeable(timer::cancel)
        }
    }
}
