package io.github.scooper4711.fieldguide.pdf

import java.io.IOException

/** How long to wait: until the time is up, or `isCanceled` says so. */
internal class Patience(
    millis: Long, private val now: () -> Long = { System.nanoTime() / NANOS }, private val isCanceled: () -> Boolean,
) {
    private val end = now() + millis

    /** Throws when the waiting is over. */
    fun check() {
        if (isCanceled()) throw IOException("canceled")
        if (now() >= end) throw IOException("the time is up")
    }

    private companion object {
        const val NANOS = 1_000_000L
    }
}
