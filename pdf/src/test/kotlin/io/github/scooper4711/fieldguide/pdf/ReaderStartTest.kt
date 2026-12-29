package io.github.scooper4711.fieldguide.pdf

import java.io.IOException
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReaderStartTest {
    private class Host(private val answer: () -> Boolean = { true }) : ReaderHost {
        val names = mutableListOf<String>()
        var unbindings = 0
        override fun bind(name: String): Boolean {
            names += name
            return answer()
        }
        override fun unbind() {
            unbindings++
        }
    }

    private fun failure(host: Host, start: ReaderStart<String> = ReaderStart(host, limitMillis = 20)): String {
        val message = assertFailsWith<IOException> { start.await() }.message.orEmpty()
        start.close()
        assertEquals(1, host.unbindings)
        return message
    }

    @Test
    fun waitsForTheReaderAndLetsGoOfItOnce() {
        val host = Host()
        val start = ReaderStart<String>(host)
        thread { start.arrived("the way") }
        assertEquals("the way", start.await())
        repeat(2) { start.close() }
        assertEquals(1, host.unbindings)
    }

    /** Android refuses a name with any other sign in it. */
    @Test
    fun everyReaderHasANameOfLettersAndDigits() {
        val host = Host()
        repeat(2) { ReaderStart<String>(host).run { arrived("the way"); await() } }
        assertEquals(2, host.names.toSet().size)
        assertTrue(host.names.all { name -> name.all { it in 'a'..'z' || it in '0'..'9' } }, "${host.names}")
    }

    @Test
    fun saysWhyAReaderDidNotStart() {
        assertEquals("starting the reader: too slow", failure(Host()))
        assertEquals("starting the reader: refused", failure(Host { false }))
        val host = Host()
        val dead = ReaderStart<String>(host).apply { died() }
        assertEquals("starting the reader: it died", failure(host, dead))
    }

    @Test
    fun anInterruptedWaitStaysInterrupted() {
        Thread.currentThread().interrupt()
        assertEquals("starting the reader: interrupted", failure(Host()))
        assertTrue(Thread.interrupted())
    }

    @Test
    fun neverUndoesABindingThatWasNeverMade() {
        val host = Host { throw IllegalArgumentException("Illegal instanceName") }
        val start = ReaderStart<String>(host)
        assertFailsWith<IllegalArgumentException> { start.await() }
        start.close()
        assertEquals(0, host.unbindings)
    }
}
