package io.github.scooper4711.fieldguide.browser

/**
 * What failed and where, for Android's log: the kinds of the failure and its causes, with the places in the code. Their
 * messages are left out, since one can quote what was being read, and a line of a book can hold its buyer's name.
 */
internal fun Throwable.traceWithoutMessages(): String =
    generateSequence(this) { it.cause }.take(MOST_CAUSES).joinToString("\nCaused by: ") { failure ->
        (listOf(failure.javaClass.name) + failure.stackTrace.map { "\tat $it" }).joinToString("\n")
    }

/** Causes can go round in a circle. */
private const val MOST_CAUSES = 10
