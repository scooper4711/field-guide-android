package io.github.scooper4711.fieldguide.pdf

import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.IOException

// Only calls into Android, which no test on the JDK can make. Each keeps the ParcelFileDescriptor itself, which closes
// the file when nobody holds it anymore.

/** An open file, which must be one with places in it: a pipe has none. */
internal class DescriptorFile(private val file: ParcelFileDescriptor) : PlacedFile() {
    override val length: Long = calling { Os.fstat(file.fileDescriptor).st_size }

    override fun readSome(position: Long, bytes: ByteArray, from: Int): Int =
        calling { Os.pread(file.fileDescriptor, bytes, from, bytes.size - from, position) }

    override fun writeSome(position: Long, bytes: ByteArray, from: Int): Int =
        calling { Os.pwrite(file.fileDescriptor, bytes, from, bytes.size - from, position) }
}

/** The end of a pipe that is read from. */
internal class DescriptorPipe(private val pipe: ParcelFileDescriptor) : BytePipe {
    override fun isReadable(millis: Int): Boolean {
        val waiting = StructPollfd().apply {
            fd = pipe.fileDescriptor
            events = OsConstants.POLLIN.toShort()
        }
        return calling { Os.poll(arrayOf(waiting), millis) } > 0
    }

    override fun readSome(into: ByteArray, offset: Int, count: Int): Int =
        calling { Os.read(pipe.fileDescriptor, into, offset, count) }
}

private fun <T> calling(system: () -> T): T =
    try {
        system()
    } catch (error: ErrnoException) {
        throw IOException(error.message, error)
    }
