package io.github.scooper4711.fieldguide.pdf

import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileDescriptor
import java.io.IOException
import java.io.InputStream

/** A pipe read with [Patience]: a plain read would wait forever for a reader that hangs. */
internal class PatientStream(private val pipe: FileDescriptor, private val patience: Patience) : InputStream() {
    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and BYTE
    }

    override fun read(into: ByteArray, offset: Int, count: Int): Int {
        if (count == 0) return 0
        try {
            val waiting = StructPollfd().apply {
                fd = pipe
                events = OsConstants.POLLIN.toShort()
            }
            do patience.check() while (Os.poll(arrayOf(waiting), LOOK_MILLIS) == 0)
            val got = Os.read(pipe, into, offset, count)
            return if (got == 0) -1 else got
        } catch (error: ErrnoException) {
            throw IOException("reading the reader's pages: ${error.message}", error)
        }
    }

    private companion object {
        const val LOOK_MILLIS = 250
        const val BYTE = 0xff
    }
}
