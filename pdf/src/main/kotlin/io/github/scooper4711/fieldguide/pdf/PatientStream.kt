package io.github.scooper4711.fieldguide.pdf

import java.io.InputStream

/** A pipe's end that can be asked whether there is anything to read. */
internal interface BytePipe {
    /** Waits up to `millis` for something to read, or for the pipe's end. False when neither came. */
    fun isReadable(millis: Int): Boolean

    /** Reads up to `count` bytes and says how many; 0 at the pipe's end. */
    fun readSome(into: ByteArray, offset: Int, count: Int): Int
}

/** A pipe read with [Patience]: a plain read would wait forever for a reader that hangs. */
internal class PatientStream(private val pipe: BytePipe, private val patience: Patience) : InputStream() {
    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and BYTE
    }

    override fun read(into: ByteArray, offset: Int, count: Int): Int {
        if (count == 0) return 0
        do patience.check() while (!pipe.isReadable(LOOK_MILLIS))
        val got = pipe.readSome(into, offset, count)
        return if (got == 0) -1 else got
    }

    private companion object {
        const val LOOK_MILLIS = 250
        const val BYTE = 0xff
    }
}
