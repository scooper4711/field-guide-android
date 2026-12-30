package io.github.scooper4711.fieldguide.browser

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame

class ReadingThreadTest {
    private val workers = LinkedBlockingQueue<Thread>()

    private fun worker(isKeptAlive: Boolean): Thread {
        val reading = ReadingThread({ isKeptAlive }) { workers.add(Thread.currentThread()) }
        assertEquals(isKeptAlive, reading.start())
        return assertNotNull(workers.poll(10, SECONDS), "Nothing was read")
    }

    @Test
    fun theBooksAreReadAlsoWhenAndroidDoesNotKeepTheAppAlive() {
        assertNotSame(Thread.currentThread(), worker(isKeptAlive = true))
        assertNotSame(Thread.currentThread(), worker(isKeptAlive = false))
    }

    /** A pool's thread would carry a stopped run's interruption into someone else's work. */
    @Test
    fun everyStartHasAThreadOfItsOwn() {
        assertNotSame(worker(isKeptAlive = true), worker(isKeptAlive = true))
    }
}
