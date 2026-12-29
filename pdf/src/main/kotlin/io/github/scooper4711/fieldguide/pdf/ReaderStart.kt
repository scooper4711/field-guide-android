package io.github.scooper4711.fieldguide.pdf

import java.io.IOException
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Whoever starts processes: Android. */
internal interface ReaderHost {
    /** Asks for a new process by a name nobody had before. False is a no. */
    fun bind(name: String): Boolean

    /** Takes back what [bind] asked for. */
    fun unbind()
}

/** Starts a reader's process and waits for the way to it, an [S]. */
internal class ReaderStart<S>(private val host: ReaderHost, private val limitMillis: Long = LIMIT_MILLIS) {
    private val service = CompletableFuture<S>()
    private var isBound = false

    /** Starts the process, and waits until it [arrived]. */
    fun await(): S {
        bind()
        try {
            return service.get(limitMillis, TimeUnit.MILLISECONDS)
        } catch (error: TimeoutException) {
            throw IOException("starting the reader: too slow", error)
        } catch (error: ExecutionException) {
            throw IOException("starting the reader: it died", error)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("starting the reader: interrupted", error)
        }
    }

    fun arrived(way: S) {
        service.complete(way)
    }

    fun died() {
        service.completeExceptionally(IOException("the reader died"))
    }

    fun close() {
        if (isBound) host.unbind()
        isBound = false
    }

    private fun bind() {
        // Letters and digits are all Android takes in a name.
        val isStarting = host.bind(UUID.randomUUID().toString().replace("-", ""))
        // Android wants the binding undone also when it says no.
        isBound = true
        if (!isStarting) throw IOException("starting the reader: refused")
    }

    private companion object {
        const val LIMIT_MILLIS = 20_000L
    }
}
