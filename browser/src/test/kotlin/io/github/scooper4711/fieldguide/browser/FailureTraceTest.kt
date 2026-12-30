package io.github.scooper4711.fieldguide.browser

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FailureTraceTest {
    @Test
    fun theTraceNamesEachFailureAndPlaceAndNoMessage() {
        val cause = NumberFormatException("For input string: \"A. Player\"")
        val trace = IllegalStateException("Reading A. Player's book", IOException("A. Player", cause))
            .traceWithoutMessages()
        assertFalse("Player" in trace, trace)
        assertEquals("java.lang.IllegalStateException", trace.lines().first())
        assertContains(trace, "\nCaused by: java.io.IOException\n")
        assertContains(trace, "\nCaused by: java.lang.NumberFormatException\n")
        assertContains(trace, "\tat ${javaClass.name}.theTraceNamesEachFailureAndPlaceAndNoMessage(")
    }

    @Test
    fun causesInACircleComeToAnEnd() {
        val first = IllegalStateException()
        first.initCause(IOException(first))
        assertContains(first.traceWithoutMessages(), "Caused by: java.io.IOException")
    }
}
