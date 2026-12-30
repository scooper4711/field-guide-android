package io.github.scooper4711.fieldguide.browser

/**
 * Keeps the processor going while books are read, with the screen off too. `hold` does so for a time that is longer
 * than one book may take, and starts that time anew when it is called again. So a book that never ends, whatever its
 * reader says of its pages, can't empty the battery.
 */
class Wakefulness(private val hold: () -> Unit, private val letGo: () -> Unit) {
    private var workers = 0

    /** Holds it for `work`, however that ends. A second worker, which finds nothing to do, takes it from nobody. */
    fun during(work: () -> Unit) {
        enter()
        try {
            work()
        } finally {
            leave()
        }
    }

    /** The next book begins. */
    @Synchronized
    fun renew() {
        if (workers > 0) hold()
    }

    @Synchronized
    private fun enter() {
        workers++
        hold()
    }

    @Synchronized
    private fun leave() {
        workers--
        if (workers == 0) letGo()
    }
}
