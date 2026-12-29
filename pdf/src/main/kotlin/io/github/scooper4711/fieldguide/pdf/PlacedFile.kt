package io.github.scooper4711.fieldguide.pdf

import java.io.IOException

/** How many bytes are read or written at a time. */
internal const val PAGE_BYTES = 4096

/**
 * A file read and written at places of the caller's choosing.
 *
 * PDFBox mends what it can in a damaged PDF, and takes a failing disk for damage. So [failure] keeps the first thing
 * that went wrong with the file itself: a book read with one is neither broken nor whole.
 */
internal abstract class PlacedFile {
    /** How many bytes it had when it was opened. */
    abstract val length: Long

    var failure: IOException? = null
        private set

    /** Fills `bytes` from `position` on, as far as the file goes; the rest stays as it was. */
    fun read(position: Long, bytes: ByteArray) = transfer("reading") { done ->
        if (done == bytes.size) 0 else readSome(position + done, bytes, done)
    }

    /** Writes all of `bytes` at `position`. */
    fun write(position: Long, bytes: ByteArray) {
        val written = transfer("writing") { done ->
            if (done == bytes.size) 0 else writeSome(position + done, bytes, done)
        }
        if (written < bytes.size) throw remembered(IOException("writing: only $written of ${bytes.size} bytes"))
    }

    /** Reads some of `bytes` from its index `from` on and says how many; 0 at the file's end. */
    protected abstract fun readSome(position: Long, bytes: ByteArray, from: Int): Int

    /** Writes some of `bytes` from its index `from` on and says how many. */
    protected abstract fun writeSome(position: Long, bytes: ByteArray, from: Int): Int

    private fun transfer(operation: String, some: (Int) -> Int): Int {
        var done = 0
        try {
            var count = some(done)
            while (count > 0) {
                done += count
                count = some(done)
            }
        } catch (error: IOException) {
            throw remembered(IOException("$operation: ${error.message}", error))
        }
        return done
    }

    private fun remembered(error: IOException): IOException {
        if (failure == null) failure = error
        return error
    }
}
